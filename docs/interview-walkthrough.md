# 电商售后工单 Agent · 面试演示

## 现场操作

1. 在 IDEA 运行 `Echo Spring Boot`，在 PyCharm 运行 `Echo FastAPI`。确认 Java 的 8080 端口和 Python 的 8000 端口已启动，然后打开 [Vue 工作台](http://127.0.0.1:5173/)。
2. 用演示账号登录，新建一张关联订单 `EC-82001` 的质量换货工单。可填写「耳机充电两小时，指示灯亮，仍无法开机，希望换货」。建单后的状态是「待分析」。
3. 点击「运行 Agent」，等状态变成「待审核」。展开「模型工具调用」，展示订单查询、Milvus 政策检索和同订单历史工单。打开 `KB-002` 的政策原文，说明为什么草稿建议先补充故障凭证。
4. 在「人工审核」中选择通过，写明复核结果并提交。页面状态变为「已解决」，时间线显示创建、生成建议和审核通过。演示中的审核确认的是处理方案。

## 一分钟讲法

> 这是一个给电商客服用的售后工单工作台。我把工单和 AI 分成两个服务。Vue 登录后通过 Axios 携带 Sa-Token 签发的 JWT。Spring Boot 校验角色权限，用 MyBatis-Plus 把订单和工单写入 MySQL。客服触发分析时，Java 通过内部 REST 把本单所需的订单事实、政策和历史摘要交给 FastAPI。
>
> Python 的 LangChain Agent 让 DeepSeek 调用三个只读工具。订单查询确认商品和签收状态，政策工具用 BGE 把模型生成的关键词编码成向量，再从 Milvus 召回政策原文，历史工具只看同订单已办结记录。AI 返回意图、回复草稿和可查的工具证据，Java 将工单推进到待审核。客服确认后，Java 在同一个事务里更新工单和写入审计事件。
>
> 我另外验证了两个容易出错的地方。AI 服务离线时，Java 用本地规则和 BM25 提供备选草稿，人工流程继续可用。重复审核时，SQL 按状态和版本条件更新，避免同一版本被办结两次。

## 常见追问

| 问题 | 可以怎么答 |
| --- | --- |
| 为什么用 Java 和 Python 两个服务？ | Java 持有业务状态、权限和事务。Python 使用 LangChain、BGE 和 Milvus。两边通过内部 REST 传递所需数据，Python 无需直连 MySQL。 |
| 如何验证模型确实用了工具？ | 展开工单里的三个实际调用编号、召回条款和历史工单编号，再打开引用原文。自动验收检查工具轨迹以及 `KB-002`。 |
| 如何避免慢模型占用数据库事务？ | Java 先完成业务查询，再发起模型请求。模型调用在写事务外，分析结果写回时重新检查工单版本。 |
| 两个客服同时审核会怎样？ | 更新语句带工单 ID、来源状态和版本号。只有一次更新成功，另一方收到 HTTP 409 并刷新。 |
| AI 宕机怎么办？ | 客服仍能登录、建单和审核。分析远程调用有超时和短暂冷却，失败时用本地规则、BM25 和模板草稿。 |

代码定位：[工单 REST 入口与权限](../backend/src/main/java/dev/echodesk/controller/TicketController.java) · [业务编排](../backend/src/main/java/dev/echodesk/service/TicketService.java) · [Java 到 Python 的调用](../backend/src/main/java/dev/echodesk/integration/AgentClient.java) · [LangChain 工具](../agent/main.py) · [Milvus 召回](../agent/knowledge.py) · [审核事务](../backend/src/main/java/dev/echodesk/service/TicketWorkflow.java)
