package com.item.platform.multiagent.agent;

import com.item.platform.multiagent.entity.AgentCardRecord;
import com.item.platform.multiagent.exception.AgentExecutionException;
import com.openai.models.responses.ResponseFunctionToolCall;
import com.openai.models.responses.ResponseInputItem;
import com.openai.models.responses.ResponseOutputItem;
import com.openai.models.responses.ResponseOutputMessage;
import com.openai.models.responses.ResponseOutputText;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 演示模式下的客服模型实现。
 * <p>
 * 离线响应会复用真实模式中的转接校验与上下文拼装逻辑。
 */
public class DemoSupportAgent implements LLMAgent {
    private static final Pattern BILLING = Pattern.compile("退款|退货|扣款|账单|发票|收费|refund|billing",
            Pattern.CASE_INSENSITIVE);

    /**
     * 根据当前智能体返回固定的演示数据。
     *
     * @param agent 当前执行的智能体
     * @param input 输入消息
     * @return 模型输出
     */
    @Override
    public List<ResponseOutputItem> invoke(AgentCardRecord agent, List<ResponseInputItem> input) {
        if (agent.name().equals("triage")) {
            return List.of(ResponseOutputItem.ofFunctionCall(buildTransferCall(input)));
        }
        return List.of(ResponseOutputItem.ofMessage(ResponseOutputMessage.builder()
                .id("msg_demo").status(ResponseOutputMessage.Status.COMPLETED)
                .addContent(ResponseOutputText.builder()
                        .annotations(List.of())
                        .text(buildReply(agent))
                        .build())
                .build()));
    }

    /**
     * 根据用户输入生成转接工具调用。
     */
    private ResponseFunctionToolCall buildTransferCall(List<ResponseInputItem> input) {
        String message = input.getFirst().asMessage().contentOrThrow().getFirst().asInputText().textOrThrow();
        String toolName = BILLING.matcher(message).find() ? "transfer_to_billing" : "transfer_to_technical";
        return ResponseFunctionToolCall.builder()
                .callId("demo-transfer")
                .name(toolName)
                .arguments("{}")
                .build();
    }

    /**
     * 根据专家角色构造演示回复。
     */
    private String buildReply(AgentCardRecord agent) {
        return switch (agent.name()) {
            case "billing" -> "请先核对订单的扣款记录。如有重复扣款，请在订单详情中提交申诉，并附上脱敏后的交易时间与金额。";
            case "technical" -> "请先检查网络连接并重新登录。如仍失败，请提供客户端版本、出错步骤和脱敏后的错误提示。";
            default -> throw new AgentExecutionException("Unknown demo agent");
        };
    }
}
