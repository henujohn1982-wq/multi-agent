package com.item.platform.multiagent.service;

import com.item.platform.multiagent.agent.OpenAiLLMAgent;
import com.item.platform.multiagent.config.AgentConfiguration;
import com.item.platform.multiagent.exception.AgentExecutionException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiSupportModelTest {
    private static final String CALL = """
            {"type":"function_call","id":"fc_1","call_id":"call_1","name":"transfer_to_billing",
             "arguments":"{}","status":"completed"}
            """;
    private static final String ANSWER = """
            {"type":"message","id":"msg_2","role":"assistant","status":"completed",
             "content":[{"type":"output_text","text":"请核对扣款记录。","annotations":[]}]}
            """;
    private final ObjectMapper json = new ObjectMapper();
    private final List<JsonNode> requests = new CopyOnWriteArrayList<>();
    private HttpServer server;
    private OpenAIClient client;
    private AgentWorkflowRunner workflowRunner;
    private volatile String decision = CALL;

    @BeforeEach
    void startLocalApi() throws Exception {
        var config = new AgentConfiguration();
        var billing = config.billing();
        var technical = config.technical();
        var triage = config.triage(billing, technical);
        var agentFactory = config.supportAgentFactory(List.of(billing, technical, triage));
        workflowRunner = new AgentWorkflowRunner(agentFactory);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/responses", exchange -> {
            try (exchange) {
                requests.add(json.readTree(exchange.getRequestBody()));
                var response = """
                        {"id":"resp_%d","object":"response","status":"completed","output":[%s]}
                        """.formatted(requests.size(), requests.size() == 1 ? decision : ANSWER)
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();
        client = OpenAIOkHttpClient.builder().apiKey("local-test").maxRetries(0)
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1").build();
    }

    @AfterEach
    void stopLocalApi() {
        if (client != null) {
            client.close();
        }
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void forwardsUserMessageAndMatchedCallToBillingWithoutOfferingFurtherTools() {
        String message = "订单 ORD001 被扣了两次 5999 元，如何申请退款？";
        decision = """
                {"type":"reasoning","id":"rs_1","summary":[],"encrypted_content":"opaque"},
                """ + CALL;
        var result = workflowRunner.executeWorkflow(message, new OpenAiLLMAgent(client, "gpt-5.4-mini"), true);

        assertThat(result.agents()).containsExactly("triage", "billing");
        assertThat(result.answer()).isEqualTo("请核对扣款记录。");
        assertThat(requests).hasSize(2);
        var first = requests.getFirst();
        assertThat(first.path("model").asText()).isEqualTo("gpt-5.4-mini");
        assertThat(first.path("tool_choice").asText()).isEqualTo("required");
        assertThat(first.path("parallel_tool_calls").asBoolean(true)).isFalse();
        assertThat(first.path("store").asBoolean(true)).isFalse();
        assertThat(first.path("tools").findValuesAsText("name"))
                .containsExactlyInAnyOrder("transfer_to_billing", "transfer_to_technical");

        var second = requests.getLast();
        assertThat(second.path("instructions").asText()).contains("账单核对");
        assertThat(second.path("tools").size()).isZero();
        assertThat(second.at("/input/0/content/0/text").asText()).isEqualTo(message);
        assertThat(second.at("/input/1/encrypted_content").asText()).isEqualTo("opaque");
        assertThat(second.at("/input/2/name").asText()).isEqualTo("transfer_to_billing");
        assertThat(second.at("/input/3/type").asText()).isEqualTo("function_call_output");
        assertThat(second.at("/input/3/call_id").asText()).isEqualTo("call_1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown", "multiple", "missing"})
    void rejectsInvalidHandoffBeforeCallingSpecialist(String kind) {
        decision = switch (kind) {
            case "unknown" -> CALL.replace("transfer_to_billing", "refund_order");
            case "multiple" -> CALL + "," + CALL;
            default -> ANSWER;
        };
        assertThatThrownBy(() -> workflowRunner.executeWorkflow("退款", new OpenAiLLMAgent(client, "gpt-5.4-mini"), true))
                .isInstanceOf(AgentExecutionException.class);
        assertThat(requests).hasSize(1);
    }
}
