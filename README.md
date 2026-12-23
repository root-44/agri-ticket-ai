# 农机售后服务 AI 工单系统

基于 Java 17、Spring Boot、Spring AI 和 React 的全栈个人项目。系统将农户的自然语言报修转换为可流转的售后工单，覆盖订单核实、保修查询、工单草稿创建、确认分配、维修处理和完成归档。

## 核心功能

- **AI 报修助手**：通过 DashScope OpenAI 兼容协议接入通义千问 qwen-plus。
- **Function Calling**：封装订单查询、保修查询、工单草稿创建 3 个工具，用户身份由服务端绑定，不接受模型指定用户 ID。
- **流式对话**：使用 SSE 逐段推送模型响应，MySQL 持久化完整消息。
- **多轮上下文**：Redis List 保存最近 20 条消息并设置 30 分钟 TTL。
- **认证与权限**：BCrypt 密码散列、JWT 认证、拦截器统一校验、ThreadLocal 传递登录用户，并在业务层校验数据归属和角色权限。
- **工单状态机**：草稿、已分配、处理中、已完成、已取消 5 种状态；通过状态校验、原状态条件更新和事务事件留痕拦截非法及并发重复流转。
- **全栈页面**：React 实现注册登录、会话与流式消息、工单筛选、详情时间线和状态操作。

## 技术栈

| 分层 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3.4、MyBatis-Plus 3.5 |
| 数据 | MySQL 8、Redis |
| AI | Spring AI 1.0、qwen-plus、Function Calling |
| 通信与认证 | RESTful API、SSE、JWT、BCrypt |
| 前端 | React 18、Vite、Fetch、EventSource |

## 调用链

```mermaid
flowchart LR
    U[React 前端] -->|REST + JWT| B[Spring Boot 后端]
    U -->|SSE| A[AI 对话模块]
    B --> M[(MySQL)]
    A --> R[(Redis 上下文)]
    A --> Q[通义千问 qwen-plus]
    Q -->|工具调用指令| T[订单 / 保修 / 工单工具]
    T --> B
    B --> E[工单状态机与事件留痕]
    E --> M
```

## 项目结构

```text
agri-ticket-ai/
├── agri-ticket/                 # Spring Boot 后端
│   ├── src/main/java/           # Controller、Service、Mapper、AI、认证
│   ├── src/main/resources/      # 应用配置
│   ├── src/test/java/           # JWT 与工单状态机测试
│   └── schema.sql               # 8 张表及演示数据
└── agri-ticket-frontend/        # React 前端
    └── src/
        ├── components/          # 登录、聊天、工单页面
        └── api.js               # 请求封装与 SSE 地址构造
```

## 本地启动

### 1. 环境要求

- JDK 17、Maven 3.9+
- MySQL 8、Redis
- Node.js 22.12+（推荐当前 LTS）
- DashScope API Key（仅 AI 对话需要）

### 2. 初始化数据库

使用 MySQL 客户端执行：

```bash
mysql -u root -p < agri-ticket/schema.sql
```

脚本会重建 `agri_ticket` 数据库，请勿直接用于已有数据的环境。

### 3. 配置环境变量

| 变量 | 是否必填 | 说明 |
| --- | --- | --- |
| `MYSQL_URL` | 否 | 默认连接本机 `agri_ticket` 数据库 |
| `MYSQL_USERNAME` | 否 | 默认 `root` |
| `MYSQL_PASSWORD` | 是 | MySQL 密码 |
| `REDIS_HOST` | 否 | 默认 `localhost` |
| `REDIS_PORT` | 否 | 默认 `6379` |
| `REDIS_PASSWORD` | 否 | Redis 密码，未启用认证时留空 |
| `JWT_SECRET` | 是 | 至少 32 字节的随机密钥 |
| `DASHSCOPE_API_KEY` | 是 | 调用通义千问所需密钥 |
| `DASHSCOPE_MODEL` | 否 | 默认 `qwen-plus` |

PowerShell 临时设置示例：

```powershell
$env:MYSQL_PASSWORD = '你的数据库密码'
$env:JWT_SECRET = '替换为至少32字节的随机密钥'
$env:DASHSCOPE_API_KEY = '你的DashScope密钥'
```

不要把真实密钥写入源码或提交到 Git。

### 4. 启动后端

```bash
cd agri-ticket
mvn spring-boot:run
```

后端地址：`http://localhost:8081`，健康检查：`GET /api/health`。

### 5. 启动前端

另开终端：

```bash
cd agri-ticket-frontend
npm ci
npm run dev
```

访问 `http://localhost:5173`。

## 演示账号

数据库脚本提供两个本地演示账号，密码均为 `123456`：

| 角色 | 用户名 |
| --- | --- |
| 农户 | `farmer` |
| 维修师傅 | `technician` |

也可以使用注册页面创建新的农户账号。演示密码仅用于本地体验。

## 验证命令

```bash
cd agri-ticket
mvn test
```

```bash
cd agri-ticket-frontend
npm run build
```

当前版本已完成核心业务流程和本地端到端联调，尚未包含生产环境部署、压力测试和监控告警。
