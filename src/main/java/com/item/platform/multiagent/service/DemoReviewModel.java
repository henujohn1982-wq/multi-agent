package com.item.platform.multiagent.service;

import com.google.adk.models.BaseLlm;
import com.google.adk.models.BaseLlmConnection;
import com.google.adk.models.LlmRequest;
import com.google.adk.models.LlmResponse;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import io.reactivex.rxjava3.core.Flowable;
import java.util.stream.Collectors;

/**
 * 演示模式下的评审模型。
 * <p>
 * 该模型返回确定性结果，便于验证 ADK 编排逻辑。
 */
public final class DemoReviewModel extends BaseLlm {

    /**
     * 初始化演示模型标识。
     */
    public DemoReviewModel() {
        super("demo-review");
    }

    /**
     * 根据系统指令和输入内容生成固定评审结果。
     *
     * @param request 模型请求
     * @param stream  是否流式返回
     * @return 模型输出流
     */
    @Override
    public Flowable<LlmResponse> generateContent(LlmRequest request, boolean stream) {
        String instruction = request.config().orElseThrow().systemInstruction().orElseThrow().text();
        boolean export = request.contents().stream().anyMatch(c -> c.text().contains("导出"));
        String answer;
        if (instruction.contains("汇总评审")) {
            String reviews = instruction.lines()
                    .filter(line -> line.startsWith("产品意见：") || line.startsWith("技术意见："))
                    .collect(Collectors.joining("\n"));
            answer = reviews + "\n上线前确认：" + (export ? "单次导出上限和文件有效期。" : "灰度范围和回滚条件。");
        } else if (instruction.contains("产品评审")) {
            answer = export ? "导出结果与筛选条件一致，无数据时提示用户。" : "正常提交后展示结果，输入无效时给出具体提示。";
        } else {
            answer = export ? "按用户校验下载权限，测试跨账号访问是否被拒绝。" : "增加幂等校验，测试重复提交只生效一次。";
        }
        var content = Content.builder().role("model").parts(Part.fromText(answer)).build();
        return Flowable.just(LlmResponse.builder().content(content).build());
    }

    /**
     * 演示模式下不支持流式连接。
     *
     * @param request 模型请求
     * @return 不返回连接对象
     */
    @Override
    public BaseLlmConnection connect(LlmRequest request) {
        throw new UnsupportedOperationException("Live streaming is disabled for the demo");
    }
}
