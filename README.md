# 回声台 Echo Desk

电商售后工单 Agent。客服可以创建工单、查看订单、发起 AI 分析、要求补件、通过或驳回申请。分析结果与人工决定写入 MySQL，工单可以通过 Vue 工作台或 REST API 操作。

## 项目结构

| 目录 | 技术 | 职责 |
| --- | --- | --- |
| [frontend](frontend) | Vue 3、Vite、Element Plus、Axios | 登录、工单队列、详情与审核、向量入库、日志 |
| [backend](backend) | Java 17、Spring Boot 3、MyBatis-Plus、MySQL 8、Sa-Token | JWT 权限校验、工单状态机、审计事务、请求 FastAPI |
| [agent](agent) | Python 3.13、FastAPI、LangChain、LangGraph、BGE、Milvus、OpenAI 兼容接口 | 意图识别、业务工具调用、政策语义召回、回复草稿和多轮政策问答 |

前端使用 Motion for Vue 为登录和运营总览添加短转场，使用 Element Plus 的骨架屏在加载时保留布局，并遵循系统的减少动态效果设置。[Motion for Vue](https://motion.dev/docs/vue) · [Element Plus Skeleton](https://element-plus.org/en-US/component/skeleton.html)

```mermaid
flowchart LR
    Vue["Vue 3 + Axios"] -->|"REST · Bearer JWT"| Java["Spring Boot + Sa-Token"]
    Java -->|"MyBatis-Plus"| MySQL[("MySQL 8")]
    Java -->|"内部 REST · 服务凭证"| Python["FastAPI + LangChain"]
    Python -->|"工具调用"| Model["DeepSeek / OpenAI 兼容模型"]
    Python -->|"BGE 编码和余弦 Top-K"| Milvus[("Milvus")]
    Python -->|"意图、草稿、引用、调用记录"| Java
```

Java 向 Agent 提供当前工单、脱敏订单事实、同订单已办结工单摘要和政策语料。LangChain 将这些数据包装为三种只读工具，DeepSeek 决定查询词并发起工具调用。Python 无需直连 MySQL。客服审核在 Java 执行，条件更新校验版本号和来源状态，审计事件与工单一起提交。人工决定不会调用 Python。

政策入库使用 `BAAI/bge-small-zh-v1.5` 生成 512 维向量。语料和编码模型指纹标识集合，重复同步执行幂等 upsert。Agent 接到首次分析也会确认当前集合已入库。语义召回返回编号、原文与余弦分数。默认使用官方 Milvus Lite 文件存储，配置远程 URI 可切换到独立 Milvus。知识库页面同时保留 Java 的 BM25 关键词搜索。

Java 对 Agent 请求设置超时、并发上限与短暂冷却。连接失败、模型异常、向量检索异常或分析缺失时，Java 用本地规则与 BM25 生成草稿，工单照常进入人工审核。

工单详情中的「售后政策助手」支持按工单追问。FastAPI 用 LangGraph 依次检索 Milvus、生成答复、校验模型选出的政策编号。Java 从业务政策表取回引用原文，按工单把问题、答复和引用快照写入 MySQL 的 `ticket_policy_turn`。问答可以在服务重启后继续，每次检索使用最近四轮问题作为有限上下文。模型不可用或引用校验失败时，Java 回传 BM25 命中的原文。问答不会触发工单状态流转或写入人工审核记录。[LangGraph Graph API](https://docs.langchain.com/oss/python/langgraph/overview)

### Java 后端三层架构

| 层 | 代码目录 | 职责 |
| --- | --- | --- |
| Controller | [controller](backend/src/main/java/dev/echodesk/controller) | 注册 REST 路由，检查接口权限，将业务错误映射成 HTTP 响应 |
| Service | [service](backend/src/main/java/dev/echodesk/service) | 登录、工单流转、分析编排、业务校验及事务 |
| Mapper | [mapper](backend/src/main/java/dev/echodesk/mapper) | 按工单、事件、订单、政策和账号划分数据库操作 |

工单分析由 `TicketController` 调用 `TicketService`。服务通过 `TicketAnalysisService` 请求 FastAPI，再交给 `TicketWorkflow` 在同一事务中更新工单和写事件。审核由 `TicketMapper` 按工单 ID、来源状态和版本号执行条件更新。FastAPI 客户端位于 `integration`，由业务服务调用。

## 本机打开与调试

当前本机使用监听 **3306** 的 MySQL 8 服务，项目数据库及业务账号均为 `echodesk`。连接配置保存在被 Git 忽略的 `.runtime/backend-local.properties`。原先 `33316` 上的隔离库保留在 `.runtime/mysql8`，用于回退和检查历史数据。

### 这台电脑的启动顺序

1. 确认 Windows 上的 MySQL 服务已监听 `3306`。在 IntelliJ IDEA 打开 `backend/`，运行「Echo Spring Boot」。控制台应显示 Tomcat 监听 `8080`。
2. PyCharm 打开 `agent/`，使用项目解释器 `D:\agent-xiangmu\.runtime\agent-venv\Scripts\python.exe`，运行「Echo FastAPI」。[健康检查](http://127.0.0.1:8000/health) 应返回 `up`。
3. 在 Trae CN 中打开 `D:\agent-xiangmu\frontend`，在该目录的终端执行 `npm.cmd run dev -- --strictPort`，然后打开 [Vue 工作台](http://127.0.0.1:5173/)。已有依赖时直接运行。若缺少 `node_modules`，先执行 `npm.cmd ci`。

### IntelliJ IDEA · Java 后端

打开 `backend/pom.xml` 并导入 Maven。Project SDK 选择 JDK 17 或更高版本，源码以 Java 17 编译。使用共享运行配置「Echo Spring Boot」。连接 `3306` 时，前置 Maven 任务会跳过隔离库启动。使用命令行时，在项目根目录执行 `.\start.ps1`，需要重新构建源码时执行 `.\start.ps1 -Build`。

若要从 IDEA 查看表和工单，可在 **Database → New → Data Source → MySQL** 中填写主机 `127.0.0.1`、端口 `3306`、数据库及账号 `echodesk`。密码取自本机 `.runtime/backend-local.properties` 中的 `ECHO_DB_PASSWORD`。

新环境先创建 UTF-8 的 `echodesk` 库和专用账号，再设置 `ECHO_DB_URL`、`ECHO_DB_USER`、`ECHO_DB_PASSWORD`、私有的 `ECHO_JWT_SECRET`（至少 32 字符）、`ECHO_ADMIN_PASSWORD` 和与 Python 一致的 `ECHO_AGENT_TOKEN`。可通过 `ECHO_VIEWER_PASSWORD` 创建只读账号。密码首次启动时以 BCrypt 散列入库，已有账号保留原密码。默认 Java 地址为 `127.0.0.1:8080`。已经初始化过隔离库的 Windows 工作区仍可使用 `33316`。当 `ECHO_DB_URL` 指向该隔离库时，IDEA 的前置 Maven 任务会启动或复用它。

### PyCharm · Agent 服务

打开 `agent/`，将解释器设为工作区 `.runtime/agent-venv/Scripts/python.exe`，运行共享配置「Echo FastAPI」，或从根目录执行：

```powershell
python -m venv .runtime/agent-venv
.\.runtime\agent-venv\Scripts\python.exe -m pip install -r agent/requirements.txt
$env:ECHO_DEEPSEEK_KEY_FILE='D:\deepseek apikey.txt'
.\.runtime\agent-venv\Scripts\python.exe agent/run.py
```

这台电脑的 PyCharm 联调环境保存在工作区。如果从桌面图标打开 PyCharm 后看不到配置好的解释器，可在项目根目录的 PowerShell 中用同一配置重新打开，然后点击「Echo FastAPI」的运行按钮：

```powershell
$env:PYCHARM_PROPERTIES = (Resolve-Path '.runtime\pycharm-demo.properties').Path
Start-Process 'D:\PyCharm 2026.2.3\bin\pycharm64.exe' -ArgumentList 'D:\agent-xiangmu\agent'
```

API Key 文件只在进程启动时读取。通用兼容模式用 `ECHO_MODEL_URL`（base URL）、`ECHO_MODEL`、`ECHO_MODEL_KEY`，并设置 `ECHO_AGENT_TOKEN`。配置 `ECHO_MILVUS_URI` 与可选 `ECHO_MILVUS_TOKEN` 可连接远程库。首次需要下载中文 ONNX 模型，模型缓存可通过 `ECHO_EMBED_CACHE` 设置。默认地址为 `127.0.0.1:8000`，[FastAPI 文档](http://127.0.0.1:8000/docs)。

### Vue · 前端

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev
```

[登录工作台](http://127.0.0.1:5173/)。本机隔离演示库中的账号为 `admin` 和只读账号 `viewer`，联调用的本机配置保存在被忽略的 `.runtime/`。Vite 开发代理将 `/api` 发送给 Java。跨域部署可用 `VITE_API_BASE_URL` 设置 API 基址，并在 Java 端用 `ECHO_CORS_ORIGINS` 配置前端来源。

### 接口与权限

| 接口 | 用途 |
| --- | --- |
| POST /api/auth/login、GET /api/auth/me | 登录签发 JWT、获取当前账号 |
| GET /api/workspace、GET /api/tickets/{id} | 工单总览、详情及审计 |
| POST /api/tickets、POST /api/tickets/{id}/{action} | 创建及状态迁移，写操作需要客服权限 |
| GET /api/tickets/{id}/policy-chat、POST /api/tickets/{id}/policy-chat | 查询最近 30 轮政策问答，发送问题需要客服权限 |
| GET /api/policies、GET /api/policies/search | 浏览政策、按关键词查询 |
| POST /api/policies/index | 管理员触发语料向量化入库 |
| POST /v1/analyze、POST /v1/policy-chat、POST /v1/knowledge/index | Java 到 FastAPI 的内部调用，需要 X-Agent-Token |

Sa-Token 使用无状态 JWT，默认有效期 2 小时。每次受限操作从 MySQL 读取角色权限。前端退出清除当前标签页的令牌，已签发的 JWT 自然过期。错误响应统一为 `code` 与 `message`。常用状态码为 401、403、409 和 503。

## 验收与部署

```powershell
mvn -f backend/pom.xml test
npm.cmd --prefix frontend run build
.\scripts\verify-deepseek.ps1 -Port 5173 -VerifyPolicyChat
# 关闭 FastAPI 后运行降级验收
.\scripts\verify-deepseek.ps1 -Port 5173 -ExpectFallback -VerifyPolicyChat
```

验收脚本用合成订单登录、建单、确认三种工具实调并通过人工审核，再读取已保存的终态与审计记录。`-VerifyPolicyChat` 还会发送两轮政策提问，验证引用与历史记录。`-Port 5173` 走 Vue 开发代理，省略时直连 Java `8080`。

Java 单测使用 H2 的 MySQL 兼容模式，真实验收使用本机 MySQL 8。

可用 Docker Compose 调度 MySQL、Java、FastAPI 与 Nginx 前端。在项目根目录提供数据库密码、管理员密码、JWT 密钥、Agent 服务令牌和可选的模型密钥后执行 `docker compose up --build`。Compose 前端绑定本机 5173，其他服务仅在容器网络内。本次在 Windows 本机运行，Compose 未实测。

项目适合在简历演示跨语言调用、Milvus 向量索引、无状态 JWT 权限、失败降级和并发工单版本控制。演示订单与售后政策为合成数据，审核结果记录业务决定，真实退款与物流系统对接属于扩展范围。
