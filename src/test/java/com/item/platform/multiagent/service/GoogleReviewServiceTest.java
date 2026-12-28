package com.item.platform.multiagent.service;

import com.google.adk.models.Gemini;
import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GoogleReviewServiceTest {
    @Test
    void geminiAdapterMakesThreeCallsAndCombinesBothReviews() throws Exception {
        var calls = new ConcurrentLinkedQueue<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                calls.add(body);
                String text = body.contains("汇总评审") ? "汇总完成" :
                        body.contains("产品评审") ? "验收意见A" : "风险意见B";
                var response = """
                        {"candidates":[{"content":{"role":"model","parts":[{"text":"%s"}]},"finishReason":"STOP"}]}
                        """.formatted(text).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        try (var client = Client.builder().apiKey("test").vertexAI(false)
                .httpOptions(HttpOptions.builder().baseUrl(url).build()).build()) {
            var review = new GoogleReviewService(true, "gemini-3.1-flash-lite", "test");
            var result = review.execute("导出订单", new Gemini("gemini-3.1-flash-lite", client));
            assertThat(result.answer()).isEqualTo("汇总完成");
            assertThat(calls).hasSize(3);
            assertThat(calls).last().asString().contains("汇总评审", "验收意见A", "风险意见B");
        } finally {
            server.stop(0);
        }
    }
}
