package com.item.platform.multiagent.config;

import com.item.platform.multiagent.agent.AgentFactory;
import com.item.platform.multiagent.entity.AgentCardRecord;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 客服智能体配置。
 */
@Configuration(proxyBeanMethods = false)
public class AgentConfiguration {
    private static final String COMMON =
            "用中文简短答复。没有后台操作权限，不声称已操作或查到记录。不索取密码、验证码或完整支付信息。";

    /**
     * 账单客服智能体定义。
     */
    @Bean
    public AgentCardRecord billing() {
        return new AgentCardRecord("billing", "退款、重复扣款、发票等账单问题",
                COMMON + "说明账单核对和申请流程，必要时请用户提供脱敏订单信息。", List.of());
    }

    /**
     * 技术支持智能体定义。
     */
    @Bean
    public AgentCardRecord technical() {
        return new AgentCardRecord("technical", "登录、同步失败和其他产品使用问题",
                COMMON + "给出低风险排查步骤，询问复现条件和脱敏的错误信息。", List.of());
    }

    /**
     * 分诊智能体定义，仅负责根据问题类型做转接。
     */
    @Bean
    public AgentCardRecord triage(@Qualifier("billing") AgentCardRecord billing,
                                  @Qualifier("technical") AgentCardRecord technical) {
        return new AgentCardRecord("triage", "客服分诊",
                "只负责分诊。账单问题交给 billing，其他问题交给 technical。必须调用一次转接工具，不直接回答。",
                List.of(billing, technical));
    }

    /**
     * 注册客服相关智能体，并提供统一发现入口。
     */
    @Bean
    public AgentFactory supportAgentFactory(List<AgentCardRecord> agentCards) {
        AgentFactory agentFactory = new AgentFactory();
        for (AgentCardRecord agentCard : agentCards) {
            agentFactory.register(agentCard);
        }
        return agentFactory;
    }
}
