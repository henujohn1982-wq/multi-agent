# multi-agent

用一个 Spring Boot 应用比较三种多 Agent 协作方式。其中两个场景可以独立切换在线模式。

| 业务问题 | 协作规则 | 入口 |
| --- | --- | --- |
| 客户咨询该由谁处理？ | Java 执行器根据 OpenAI 模型选择的工具将会话转交一位专家，专家直接答复 | `POST /api/openai/support` |
| 新需求上线前要确认什么？ | Google ADK 让产品与技术并行评审，等两份结果都就绪后再汇总 | `POST /api/google/review` |
| 帮我查询订单 10086，如果还没有发货就取消订单，并申请退款。 | AgentScope 风格的协调员先查单，再按状态决定取消、退款或转售后 | `POST /api/agentscope/order` |

## 启动

需要 JDK 21、Maven 3.9+。所有命令均从含有 pom.xml 的工程目录执行。第一次安装需要联网。

```bash
mvn clean verify
OPENAI_LIVE=false GOOGLE_LIVE=false java -jar target/multi-agent-1.0.0.jar
```

打开 [本地演示页](http://127.0.0.1:8080/)，可分别运行“分诊”“评审”和“订单处理”三个示例。若端口已占用，可用 `PORT=8090 java -jar target/multi-agent-1.0.0.jar`。在运行服务的终端按 Ctrl+C 停止。

- Maven 全局镜像无法获取依赖时，可以运行 `mvn -gs .mvn/central-settings.xml clean verify`，仅对本次构建使用默认中央仓库设置。
- 应用使用 Spring Boot 3.5.7、OpenAI Java SDK 5.10.0 和 Google ADK Java 2.0.1。两个场景都在 JVM 内执行，前端和所有依赖打包进一个 JAR，无需 Node.js。
- 上述启动命令显式开启离线演示，无需密钥。两条流程仍执行编排，但模型回复由本地规则生成。直接启动 JAR 时 OpenAI 默认为在线模式，详见下方配置。

## 示例一 · OpenAI 客服转接

```text
客户问题 → triage 分诊 ─┬→ billing 账单专家 → 答复
                       └→ technical 技术支持 → 答复
```

[Spring 服务](src/main/java/com/item/platform/multiagent/OpenAiSupport.java) 按配置选择在线或离线模型。在线模式复用一个 OpenAI 客户端，每次模型调用的超时上限为 45 秒，关闭自动重试。

1. [SupportConfig](src/main/java/com/item/platform/multiagent/SupportConfig.java) 注册三个 Spring Bean，为分诊员声明允许转接的两位专家。
2. [OpenAiModel](src/main/java/com/item/platform/multiagent/OpenAiModel.java) 用官方 Java SDK 调用 Responses API，将两位专家声明成工具 `transfer_to_billing` 和 `transfer_to_technical`，要求选择工具并禁用并行调用。
3. [AgentRunner](src/main/java/com/item/platform/multiagent/AgentRunner.java) 验证只收到一次合法转接。它向专家传递原始消息、模型返回的推理项、函数调用和同一 `call_id` 对应的执行结果。每次请求独立维护会话，两轮请求均设置 `store=false`。
4. 第二轮使用专家的指令，不再提供转接工具。执行器取出最终文本，并返回实际参与的两个 Agent。示例没有连接订单系统，无法执行退款。

[离线模型](src/main/java/com/item/platform/multiagent/DemoSupportModel.java) 根据退款、扣款、发票等关键词选择账单分支，其他问题交给技术支持。它和在线模型共用同一个 Java 执行器。

```bash
curl -sS http://127.0.0.1:8080/api/openai/support \
  -H 'Content-Type: application/json' \
  -d '{"message":"同一个订单被重复扣款了，怎么申请退款？"}'
```

```json
{
  "mode": "demo",
  "agents": ["triage", "billing"],
  "answer": "请先核对订单的扣款记录。如有重复扣款，请在订单详情中提交申诉，并附上脱敏后的交易时间与金额。"
}
```

将问题改为“升级后无法登录”，观察参与者变为 `triage → technical`。

## 示例二 · Google ADK 需求评审

```text
SequentialAgent
  1. ParallelAgent ─┬─ product     → acceptance
                    └─ engineering → risks
  2. editor 读取两项会话状态 → 评审结论
```

[Java 编排代码](src/main/java/com/item/platform/multiagent/GoogleReview.java) 为每次请求创建独立的 InMemoryRunner 和会话。两个评审 Agent 写入不同的 `outputKey`，汇总员通过指令中的 `{acceptance}` 和 `{risks}` 获取结果。并行分支完成顺序可能互换，代码按作者名取出 editor 的最终答复。

```bash
curl -sS http://127.0.0.1:8080/api/google/review \
  -H 'Content-Type: application/json' \
  -d '{"message":"支持商家按日期筛选订单，并导出 CSV 文件。"}'
```

```json
{
  "mode": "demo",
  "agents": ["product", "engineering", "editor"],
  "answer": "产品意见：导出结果与筛选条件一致，无数据时提示用户。\n技术意见：按用户校验下载权限，测试跨账号访问是否被拒绝。\n上线前确认：单次导出上限和文件有效期。"
}
```

[离线模型](src/main/java/com/item/platform/multiagent/DemoReviewModel.java) 对含“导出”的需求给出导出示例，对其他需求给出通用提交示例。汇总员读取 ADK 实际注入的两份意见。

## 示例三 · AgentScope 订单处理

```text
coordinator → order_query ─┬→ order_cancel → refund
                           └→ after_sales
```

这个示例位于 [agentscope 包](src/main/java/com/item/platform/multiagent/agentscope) 下，使用内存订单仓储模拟 AgentScope 风格的多角色协作。当前预置两笔示例订单：

- `10086`：待发货，可取消并申请退款。
- `10010`：已发货，转售后处理。

[AgentScopeOrderService](src/main/java/com/item/platform/multiagent/agentscope/service/AgentScopeOrderService.java) 会先从用户消息中提取订单号和操作意图，再按顺序执行协调、查单、取消、退款或售后建议。

```bash
curl -sS http://127.0.0.1:8080/api/agentscope/order \
  -H 'Content-Type: application/json' \
  -d '{"message":"帮我查询订单 10086，如果还没有发货就取消订单，并申请退款。"}'
```

```json
{
  "mode": "demo",
  "agents": ["coordinator", "order_query", "order_cancel", "refund"],
  "answer": "已查询订单 10086：商品为蓝牙耳机，当前状态原本为待发货。已为你取消订单，并提交退款申请。退款金额 299.00 元，预计 1-3 个工作日原路退回。"
}
```

## 启用真实模型

从工程根目录启动时，Spring Boot 会读取本地文件 `config/secrets.properties`。在该文件中单独一行填写 `OPENAI_API_KEY=你的密钥`，修改后重启应用。也可以直接设置同名环境变量，环境变量优先。该文件不打入 JAR，已加入 .gitignore。

OpenAI 默认启用在线模式，Google 默认离线。Google 在线模式单独使用 `GOOGLE_API_KEY`。在线请求会发送输入并可能产生费用，请使用脱敏数据。

| 提供商 | 启用开关 | 密钥环境变量 | 可覆盖的模型变量 | 默认模型 |
| --- | --- | --- | --- | --- |
| OpenAI | OPENAI_LIVE=true | OPENAI_API_KEY | OPENAI_MODEL | gpt-5.4-mini |
| Google | GOOGLE_LIVE=true | GOOGLE_API_KEY | GOOGLE_MODEL | gemini-3.1-flash-lite |

例如，已通过环境变量设置 OPENAI_API_KEY 时，只开启客服在线模式可运行以下命令。

```bash
OPENAI_LIVE=true java -jar target/multi-agent-1.0.0.jar
```

`GET /api/modes` 返回各接口是否启用了在线模式。页面也会显示当前配置。请求体只需提供非空字符串 message，长度上限为 2000 个 Java UTF-16 代码单元。参数错误返回 400，在线模式缺密钥返回 503，执行失败返回 502，超时返回 504。在线失败不会回退到模拟回复。`/api/agentscope/order` 为本地演示流程，不依赖外部模型。

## 验证及适用范围

- `mvn clean verify` 覆盖两条客服路由、输入校验、缺少密钥、ADK 状态隔离和评审汇总。测试使用本地回环 HTTP 服务，无需真实凭据。
- [OpenAiAdapterTest](src/test/java/com/example/multiagent/OpenAiAdapterTest.java) 通过官方 Java 客户端向模拟 Responses API 发出请求，检查工具选择、上下文传递和非法转接拦截。GeminiAdapterTest 验证 Gemini 客户端的三次请求和汇总输入。
- 此工程面向单机教学，默认仅监听 127.0.0.1，不保存跨请求对话。高并发部署前应增加身份验证、限流和预算控制。

## 官方参考

- [OpenAI Java SDK](https://github.com/openai/openai-java) 与 [Responses API 工具调用示例](https://github.com/openai/openai-java/blob/main/openai-java-example/src/main/java/com/openai/example/ResponsesFunctionCallingExample.java)
- [Google ADK Java](https://github.com/google/adk-java) 与 [ParallelAgent](https://google.github.io/adk-docs/agents/workflow-agents/parallel-agents/)
