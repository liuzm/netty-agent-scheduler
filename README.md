# Netty 分布式Agent调度与客户端管理系统

## 项目概述

基于 Netty 4.x 的高性能分布式Agent调度系统，包含自定义二进制通信协议、Elasticsearch 持久化存储和 Ant Design Pro 管理后台。

## 技术架构

```
┌──────────────────────┐       ┌──────────────────────┐
│   Ant Design Pro     │ HTTP  │   Netty HTTP Server  │
│   (React / TS)       │◄─────►│   (RESTful API)      │
│                      │       │                      │
│   Dashboard          │       │   /api/clients/*     │
│   Client Mgmt        │       │   /api/tasks/*       │
│   Task Mgmt          │       │   /api/stats         │
│   Task Logs          │       │                      │
└──────────────────────┘       └────────┬─────────────┘
                                        │
                              ┌────────▼─────────────┐
                              │  Netty TCP Server    │
                              │  (Custom Protocol)   │
                              │                      │
                              │  ClientManager       │
                              │  TaskManager         │
                              └────────┬─────────────┘
                                       │
                    ┌──────────────────┼──────────────────┐
                    │                  │                  │
              ┌─────▼─────┐     ┌─────▼─────┐     ┌─────▼─────┐
              │  Client A │     │  Client B │     │  Client C │
              │ (Netty)   │     │ (Netty)   │     │ (Netty)   │
              │           │     │           │     │           │
              │ Agent   │     │ Agent   │     │ Agent   │
              │ Simulator │     │ Simulator │     │ Simulator │
              └───────────┘     └───────────┘     └───────────┘
                                       │
                              ┌────────▼─────────────┐
                              │   Elasticsearch 8.x  │
                              │                      │
                              │  tasks               │
                              │  task_executions     │
                              │  client_heartbeats   │
                              └──────────────────────┘
```

## 项目结构

```
netty-agent-scheduler/
├── pom.xml                     # 父 POM，Maven 多模块
├── common/                     # 共享模块 - 协议定义
│   ├── pom.xml
│   └── src/main/java/.../
│       ├── protocol/
│       │   ├── Message.java            # 消息实体
│       │   ├── MessageType.java        # 消息类型常量
│       │   ├── MessageEncoder.java     # 编码器 (@Sharable)
│       │   ├── MessageDecoder.java     # 解码器
│       │   ├── BodyClassResolver.java  # body 类映射
│       │   └── body/                   # 各消息类型 POJO
│       │       ├── RegisterReqBody.java
│       │       ├── RegisterRespBody.java
│       │       ├── HeartbeatBody.java
│       │       ├── TaskDispatchBody.java
│       │       ├── TaskResultBody.java
│       │       ├── TaskStopBody.java
│       │       └── StatusChangeBody.java
│       └── util/
│           ├── JsonUtil.java           # Jackson 封装
│           └── SequenceGenerator.java  # 序列号生成器
├── server/                     # 服务端模块
│   ├── pom.xml
│   └── src/
│       ├── main/java/.../
│       │   ├── ServerMain.java        # 主入口
│       │   ├── config/
│       │   │   └── ServerConfig.java  # 配置加载
│       │   ├── model/
│       │   │   ├── ClientInfo.java
│       │   │   ├── ClientStatus.java  # ONLINE/OFFLINE/BUSY
│       │   │   ├── Task.java
│       │   │   ├── TaskStatus.java    # PENDING/RUNNING/SUCCESS/...
│       │   │   ├── TaskExecution.java
│       │   │   └── Priority.java      # LOW(0)/NORMAL(5)/HIGH(10)
│       │   ├── manager/
│       │   │   ├── ClientManager.java # 客户端管理
│       │   │   └── TaskManager.java   # 任务调度
│       │   ├── es/
│       │   │   ├── EsClientFactory.java
│       │   │   ├── TaskRepository.java
│       │   │   ├── TaskExecutionRepository.java
│       │   │   └── HeartbeatRepository.java
│       │   └── net/
│       │       ├── AgentServer.java
│       │       ├── AgentServerInitializer.java
│       │       ├── handler/
│       │       │   └── ServerMessageHandler.java
│       │       └── http/
│       │           ├── ApiResponse.java
│       │           ├── HttpRouter.java
│       │           ├── HttpServer.java
│       │           └── handler/
│       │               ├── ClientApiHandler.java
│       │               └── TaskApiHandler.java
│       └── main/resources/
│           ├── logback.xml
│           └── server.properties
├── agent-client/             # 客户端模块
│   ├── pom.xml
│   └── src/main/java/.../
│       ├── ClientMain.java
│       ├── config/
│       │   └── ClientConfig.java
│       └── net/
│           ├── AgentClient.java
│           ├── AgentClientInitializer.java
│           └── ClientMessageHandler.java
│       └── main/resources/
│           ├── logback.xml
│           └── client.properties
└── frontend/                   # Ant Design Pro 前端
    ├── package.json
    ├── tsconfig.json
    ├── .umirc.ts               # Umi 配置 (含 API 代理)
    └── src/
        ├── global.less
        ├── layouts/
        │   └── BasicLayout.tsx
        ├── pages/
        │   ├── Dashboard/index.tsx   # 仪表盘
        │   ├── Clients/index.tsx     # 客户端管理
        │   ├── Tasks/index.tsx       # 任务管理
        │   └── TaskLogs/index.tsx    # 任务日志
        └── services/
            └── api.ts                # Axios API 层
```

## 协议设计

### 消息格式 (Big-Endian)

```
┌──────────┬──────────┬──────────┬────────────┬────────────┬─────────────┬──────────────┐
│ magic 4B │ ver  1B  │ type 1B  │ seqId  4B  │ bodyLen 4B │ timestamp 8B│ body N bytes │
└──────────┴──────────┴──────────┴────────────┴────────────┴─────────────┴──────────────┘
│<──────────────────────────── HEADER (22 bytes) ──────────────────────────────────────>│
```

- **magic**: `0xCAFEBABE` (协商标识)
- **version**: `0x01` (协议版本)
- **type**: 消息类型 (见下表)
- **sequenceId**: 4 字节序列号，用于请求/响应配对
- **bodyLength**: 消息体长度 (仅 body, JSON 字节数)
- **timestamp**: 8 字节 Unix 毫秒时间戳
- **body**: JSON 序列化的消息体 (UTF-8)

### 消息类型

| Type | 名称 | 方向 | Body Class | 说明 |
|------|------|------|-----------|------|
| 0x01 | REGISTER_REQ | C→S | RegisterReqBody | 客户端注册 {host, port, hostname} |
| 0x02 | REGISTER_RESP | S→C | RegisterRespBody | 注册回执 {clientId, code, message} |
| 0x03 | HEARTBEAT_REQ | C→S | HeartbeatBody | 心跳请求 {clientId, timestamp, cpu, memory} |
| 0x04 | HEARTBEAT_RESP | S→C | HeartbeatBody | 心跳响应 |
| 0x05 | TASK_DISPATCH | S→C | TaskDispatchBody | 任务下发 {taskId, executionId, name, config, targetUrl, cron, priority} |
| 0x06 | TASK_RESULT | C→S | TaskResultBody | 结果上报 {taskId, executionId, clientId, status, result, errorMsg, startTime, endTime} |
| 0x07 | TASK_STOP | S→C | TaskStopBody | 停止任务 {taskId, executionId, reason} |
| 0x08 | STATUS_CHANGE | S→C | StatusChangeBody | 状态变更 {action: PAUSE/RESUME} |

### 粘包/拆包处理

使用 `LengthFieldBasedFrameDecoder`:
- `lengthFieldOffset = 10` (bodyLength 字段在第 10 字节)
- `lengthFieldLength = 4` (bodyLength 是 4 字节 int)
- `lengthAdjustment = 8` (timestamp 8 字节在 bodyLength 之后)
- `initialBytesToStrip = 0` (保留完整帧)
- `maxFrameLength = 1MB`

### 协议扩展

- version 字段支持协议升级：服务器可根据 version 选择不同的 codec
- 新增消息类型只需添加 type 常量 + body POJO，无需修改现有逻辑

## RESTful API

### 客户端管理

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/clients | 获取所有客户端列表 (含状态) |
| GET | /api/clients/{clientId} | 获取单个客户端详情 |
| POST | /api/clients/{clientId}/stop | 停止指定客户端 |

### 任务管理

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/tasks | 分页查询任务列表 (?status= &page= &size=) |
| POST | /api/tasks | 创建新任务 (JSON body) |
| POST | /api/tasks/{taskId}/start | 立即执行任务 |
| POST | /api/tasks/{taskId}/stop | 停止正在执行的任务 |
| GET | /api/tasks/{taskId}/logs | 获取任务执行日志 |

### 统计

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/stats | 仪表盘统计数据 |

### 响应格式

```json
{ "code": 0, "message": "success", "data": {...} }
```

---

## 插件式任务执行器 (Executor Plugins)

客户端采用**插件化执行器架构**，通过修改任务 Config JSON 的 `"executor"` 字段即可切换执行引擎，无需改动客户端代码。

### 内置执行器

| type | 执行器 | 说明 |
|------|--------|------|
| `simulated` | SimulatedAgentExecutor | 模拟爬取 (dev/test 默认) |
| `http` | HttpAgentExecutor | 基于 HttpURLConnection 的真实 HTTP 爬取 |
| `shell` | ShellScriptExecutor | 调用外部脚本/命令 (Python, wget, curl …) |
| `jsoup` | JsoupAgentExecutor | 使用 CSS Selector 提取结构化数据 |

### 用法示例

下发任务时，在 `config` 字段中指定 executor：

```json
// 模拟执行
{ "executor": "simulated" }

// HTTP 爬取
{ "executor": "http", "method": "GET", "connectTimeout": 5000 }

// 调用外部 Python 脚本
{ "executor": "shell", "command": "python3 /scripts/spider.py --url {targetUrl}", "timeoutSeconds": 60 }

// Jsoup 数据提取
{
  "executor": "jsoup",
  "selectors": {
    "title": "h1",
    "content": ".article-body p",
    "links": "a[href]"
  },
  "maxResults": 10
}
```

### 扩展自定义执行器

**方式一：代码注册**
```java
executorRegistry.register(new TaskExecutor() {
    @Override public String type() { return "my-agent"; }
    @Override public String name() { return "My Custom Agent"; }
    @Override public TaskResult execute(TaskContext ctx) {
        // 你的爬取逻辑...
        if (ctx.isCancelled()) return TaskResult.cancelled(...);
        return TaskResult.success(...);
    }
});
```

**方式二：Java SPI (无需改代码)**
1. 实现 `com.agent.client.executor.TaskExecutor` 接口
2. 在 `META-INF/services/com.agent.client.executor.TaskExecutor` 中声明全限定类名
3. 将该 jar 放入 classpath → 自动发现

### 执行器生命周期

```
Server 下发 TASK_DISPATCH
    → ClientMessageHandler 解析 config.executor
    → TaskExecutorRegistry.get(type)
    → 创建 TaskContext (含 cancellation hook)
    → 提交到线程池执行
    → Executor 定期检查 ctx.isCancelled()
    → 返回 TaskResult → 转换为 TASK_RESULT 协议消息上报
```

```java
// TaskExecutor 接口
public interface TaskExecutor {
    String type();                    // 唯一标识, 对应 config.executor
    String name();                    // 人类可读名称
    TaskResult execute(TaskContext ctx) throws Exception;
}

// TaskContext 功能
ctx.taskId() / ctx.targetUrl()       // 任务元数据
ctx.config()                          // 原始 JSON 配置
ctx.isCancelled()                     // 轮询检查是否被服务端取消
ctx.sendProgress("...")               // 可选: 上报执行进度
ctx.setAttribute(key, val)            // 扩展属性传递
```

---

## 部署指南

### 前置依赖

- **JDK 11+**
- **Maven 3.6+**
- **Elasticsearch 8.x** (推荐 8.11)
- **Node.js 18+** (仅前端)

### 1. 构建后端

```bash
cd netty-agent-scheduler

# 编译全部模块
mvn clean package -DskipTests

# 产出:
#   server/target/server-1.0.0-SNAPSHOT-fat.jar   (服务端)
#   agent-client/target/agent-client-1.0.0-SNAPSHOT-fat.jar  (客户端)
```

### 2. 启动 Elasticsearch

```bash
# 单节点开发模式 (ES 8.x 默认启用安全认证，此处关闭)
docker run -d --name es8 \
  -p 9200:9200 -p 9300:9300 \
  -e "discovery.type=single-node" \
  -e "xpack.security.enabled=false" \
  docker.elastic.co/elasticsearch/elasticsearch:8.11.0
```

### 3. 启动服务端

```bash
# 编辑 server.properties (配置 ES 地址、端口等)
vim server/src/main/resources/server.properties

# 或通过环境变量覆盖
java -Dserver.tcp.port=9000 -Des.host=192.168.1.100 \
     -jar server/target/server-1.0.0-SNAPSHOT-fat.jar
```

服务端启动后会:
- 监听 TCP 9000 端口 (客户端连接)
- 监听 HTTP 8080 端口 (REST API & CORS)
- 自动创建 ES 索引: tasks, task_executions, client_heartbeats

### 4. 启动客户端

```bash
# 配置服务端地址
vim agent-client/src/main/resources/client.properties

# 启动
java -jar agent-client/target/agent-client-1.0.0-SNAPSHOT-fat.jar

# 可启动多个客户端模拟分布式场景
```

### 5. 启动前端

```bash
cd frontend
npm install
npm run dev
# 开发服务器: http://localhost:8000
# API 代理到 http://localhost:8080
```

### 6. 生产构建前端

```bash
cd frontend
npm run build
# 产出: frontend/dist/ → 可部署到 Nginx / CDN
```

## 配置参数

### server.properties

```properties
tcp.port=9000        # TCP 服务端口 (客户端连接)
http.port=8080       # HTTP API 端口
es.host=127.0.0.1    # Elasticsearch 地址
es.port=9200         # Elasticsearch 端口
heartbeat.timeout=30 # 心跳超时秒数 (客户端无心跳自动下线)
```

### client.properties

```properties
server.host=127.0.0.1  # 服务端地址
server.port=9000       # 服务端 TCP 端口
heartbeat.interval=15  # 心跳间隔秒数
```

## 使用示例

### API 调用

```bash
# 创建任务
curl -X POST http://localhost:8080/api/tasks \
  -H 'Content-Type: application/json' \
  -d '{"name":"test","targetUrl":"https://example.com","config":"{}","priority":5}'

# 查看任务列表
curl http://localhost:8080/api/tasks?status=PENDING

# 执行任务
curl -X POST http://localhost:8080/api/tasks/<taskId>/start

# 查看日志
curl http://localhost:8080/api/tasks/<taskId>/logs

# 仪表盘
curl http://localhost:8080/api/stats
```

### 前端操作流程

1. 打开 http://localhost:8000
2. **仪表盘** → 查看系统总体状态
3. **客户端管理** → 查看在线客户端，点击"详情"查看细节，"停止"踢出客户端
4. **任务管理** → 点击"创建任务"填写表单 → 创建后在列表点击"执行"下发任务
5. **任务日志** → 点击任务列表的"日志"按钮，查看该任务所有执行记录 (支持表格/时间线视图)

## 技术要点

### 线程安全

- 所有客户端/任务数据使用 `ConcurrentHashMap` 存储
- 消息序列号使用 `AtomicInteger` 生成
- Netty Channel 操作都在 EventLoop 内执行

### 扩展性

- 协议 version 字段支持多版本共存
- 新增消息类型无需改 codec
- HTTP 路由通过注册模式扩展，支持路径变量匹配
- 前端 API 层使用 Axios 拦截器统一错误处理

### ES 索引设计

```json
// tasks 索引
{
  "taskId": "uuid", "name": "任务名",
  "config": "{}", "targetUrl": "https://...",
  "cron": null, "priority": 5,
  "status": "PENDING", "assignedClientId": null,
  "createTime": 1234567890, "updateTime": 1234567890
}

// task_executions 索引
{
  "executionId": "uuid", "taskId": "uuid",
  "clientId": "uuid", "status": "RUNNING",
  "result": null, "errorMsg": null,
  "startTime": 123, "endTime": 0
}

// client_heartbeats 索引 (时序数据)
{
  "clientId": "uuid", "timestamp": 123,
  "cpu": 45.2, "memory": 62.1
}
```
