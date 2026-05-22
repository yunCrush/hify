# Hify 项目文档

## 1. 项目概述

### 1.1 产品定位

Hify 是一个**简版 AI Agent 开发平台**，供团队内部使用，本地私有化部署。
目标用户规模：20-50 人同时在线；开发模式：单人开发，长期自维护。

对标参考：Dify 的核心功能子集，去掉所有 SaaS 运营类和生态类功能。

---

### 1.2 做什么（Scope）

| 功能 | 说明 |
|---|---|
| **多模型管理** | 统一接入 OpenAI、Claude、Gemini、Ollama，支持切换和配置 |
| **Chatbot** | 多轮对话应用，支持系统提示词、上下文管理、SSE 流式输出 |
| **Agent** | 绑定工具的自主智能体，支持 ReAct / Function Calling |
| **简版工作流** | 基于 JSON 配置的线性/分支逻辑执行，不做可视化拖拽 |
| **知识库（RAG）** | TXT 文档分块、向量化、语义检索，挂载至 Agent/Chatbot |
| **工具链** | 内置 HTTP 请求、代码执行两类工具；MCP 协议支持列为 P1 |
| **控制台** | 管理后台（模型/Agent/知识库配置）+ 响应式对话界面 |
| **基础权限** | 登录认证 + 管理员/普通用户两级角色 |

---

### 1.3 不做什么（Out of Scope）

- 插件市场 / Marketplace
- 多工作空间 / 多租户隔离
- OpenAPI Schema 自动导入工具
- WebApp 独立链接 / Embed 嵌入
- Universal MCP Server 发布
- 接入 LangSmith / Langfuse 等外部可观测平台
- 应用配置版本管理与回滚
- 多文档格式（PDF、Notion 等，一期只做 TXT）

---

### 1.4 技术栈

| 层 | 选型 |
|---|---|
| 后端 | Java 21 + Spring Boot 3.x + MyBatis-Plus |
| 前端 | Vue 3 + TypeScript + Vite + Element Plus |
| 数据库 | MySQL 8.x（业务数据）+ PostgreSQL + pgvector（向量检索） |
| 缓存 | Redis 7.x |
| 容器化 | Docker + Docker Compose |

LLM 调用直接使用各供应商 HTTP API，不强依赖 Spring AI 框架抽象层。

---

### 1.5 部署与运维预期

- **部署方式**：Docker Compose 一键启动，目标 5 分钟内完成本地部署
- **JVM 限制**：容器内 `-Xmx512m -Xms512m`，控制内存占用
- **Nginx**：反向代理需设置 `proxy_buffering off`，保证 SSE 流式输出正常
- **运维复杂度**：单人可维护，不引入 K8s、服务网格等重运维组件
- **日志**：记录对话输入/输出、Token 消耗，查库即可，不接入外部监控

---

## 2. 架构设计规约

### 2.1 模块化单体（Modular Monolith）

项目采用 Maven 多模块结构，严禁循环依赖：

- `hify-app`：Spring Boot 启动入口、全局配置、跨模块基础设施，**不包含业务 Controller**
- `hify-provider`：模型接入与协议转换
- `hify-agent`：Agent 核心配置与生命周期
- `hify-chat`：对话链路与 SSE 流式处理
- `hify-mcp`：MCP 工具集成
- `hify-workflow`：JSON 工作流引擎
- `hify-knowledge`：文本处理与 RAG 检索
- `hify-common`：工具类、基础配置、通用 DTO/异常

每个业务模块统一采用如下包结构：

```
com.hify.{module}/
├── controller/      # REST 接口（模块自治，业务 Controller 仅在此）
├── service/
│   └── impl/
├── mapper/
├── entity/
├── dto/
│   ├── req/
│   └── resp/
└── config/          # 模块内 @Bean 装配，命名 {Module}ModuleConfig
```

### 2.2 分层规则

- **Controller 层**：每个业务模块在自身 `controller/` 包下暴露 REST 接口（含跨模块编排接口，如对话/工作流入口）。仅负责参数校验（JSR303）和调用 Service，禁止包含业务逻辑。
- **hify-app 职责边界**：仅承载启动类、全局 `@Configuration`、健康检查、静态资源托管、`application.yml`，**禁止放置业务 Controller**；通过 `@SpringBootApplication(scanBasePackages = "com.hify")` 扫描全部模块的组件。
- **Service 层**：承载核心业务逻辑。跨模块调用必须走 Service 接口。
- **Mapper 层**：MyBatis-Plus 接口，负责持久化，禁止写复杂业务逻辑。
- **模型转换**：Controller 与前端交互必须使用 DTO；禁止将 Entity 直接返回给前端。

### 2.3 外部调用（Resilience）

- **隔离**：LLM 接口调用必须使用独立线程池。
- **稳定性**：集成 Resilience4j，每个模型供应商需配置独立的熔断器。
- **重试**：网络抖动执行指数退避重试；认证失败、用户欠费等业务异常禁止重试。
- **超时**：SSE 流式调用超时设为 120s，非流式 60s。

---

## 3. 编码规范（基于阿里巴巴 Java 开发手册）

### 3.1 命名规约

- 代码命名：全部采用驼峰形式。类名首字母大写，方法/变量首字母小写。
- 常量命名：全部大写，单词间加下划线。
- 抽象类：以 `Abstract` 或 `Base` 开头；异常类以 `Exception` 结尾；测试类以 `Test` 结尾。
- 接口实现：接口不加 `I` 前缀，实现类必须加 `Impl` 后缀。

### 3.2 集合处理

- 返回集合类方法禁止返回 `null`，必须返回空集合 `Collections.emptyList()`。
- 在 foreach 循环里进行元素的 remove/add 操作必须使用 Iterator。

### 3.3 并发处理

- 严禁通过 `Executors` 直接创建线程池，必须通过 `ThreadPoolExecutor` 手动指定核心参数。
- `ThreadLocal` 使用完毕必须调用 `remove()` 方法，防止内存泄漏。

### 3.4 异常处理

- 不捕获 `RuntimeException` 等通用异常，应捕获具体异常或自定义业务异常。
- 捕获异常后必须处理或向上抛出，严禁仅 `e.printStackTrace()` 或打印日志后吞掉。
- 在 Service 中手动抛出自定义业务异常以触发 `@Transactional` 回滚。

---

## 4. 数据库与持久化规约

### 4.1 通用字段

- **主键**：BIGINT 自增。
- **时间**：`created_at`、`updated_at` 类型为 `DATETIME(3)`。
- **逻辑删除**：`deleted` 类型为 `TINYINT(1)`，默认值 `0`。
- **空值**：字段强制设为 `NOT NULL`，默认值设为空字符串 `''` 或 `0`。

### 4.2 索引与查询

- 命名：`idx_{表名}_{字段名}`；唯一索引：`uk_{表名}_{字段名}`。
- 逻辑删除字段必须包含在组合索引中。禁止在 TEXT/BLOB 字段上建立索引。
- 大表（如 message）优先使用游标分页（`WHERE id < lastId`）；OFFSET 深度翻页限制最大 10000 条。

### 4.3 向量数据库（pgvector）

- 维度：固定 1536（适配主流 Embedding 模型）。
- 必须建立 HNSW 索引以保证检索性能。
- SQL 查询必须强制带 LIMIT，严禁全量排序。

### 4.4 DDL 变更迁移

修改 `schema.sql` 中已有表（增/改/删字段、调索引、改注释等）时必须**双写**：

- **原地更新 `CREATE TABLE`**：保持其代表最新全量 schema，供新环境一次性初始化。
- **同时**在该表 `CREATE TABLE ... ENGINE = ...;` 语句正下方追加对应的 `ALTER TABLE` / `CREATE INDEX` / `DROP INDEX` 等迁移 SQL，每条上方加注释 `-- alter @ YYYY-MM-DD：原因`。已建库的环境直接复制该段升级，无需 diff 反推。
- 例外：纯新增表（`CREATE TABLE` 之前不存在）只需写 CREATE，不必追加 ALTER。

---

## 5. 运维与部署规约

### 5.1 容器配置

- JVM：Docker 容器需限制内存上限 `-Xmx512m -Xms512m`。
- Nginx：API 反向代理必须设置 `proxy_buffering off` 以支持 SSE 流式输出。

### 5.2 缓存策略（Redis）

- **配置信息**：Cache-Aside 模式，TTL 设为 30 分钟。
- **会话上下文**：TTL 2 小时，随对话更新自动续期。
- **对话记录**：直接查库，不进缓存。

---

## 6. 接口规范

### 6.1 路径设计

RESTful 风格，统一前缀 `/api/v1/`，资源名用复数：

```
GET    /api/v1/providers              # 列表（分页）
POST   /api/v1/providers              # 创建
GET    /api/v1/providers/{id}         # 详情
PUT    /api/v1/providers/{id}         # 全量更新
DELETE /api/v1/providers/{id}         # 删除

# 非 CRUD 操作：在资源 id 后接动词短语
POST   /api/v1/providers/{id}/test-connection
POST   /api/v1/agents/{id}/publish
POST   /api/v1/chat/completions       # 无 id 的动作型接口直接用动词
```

### 6.2 统一响应体

所有接口（含错误）统一返回 `Result<T>`：

```json
{ "code": 200, "message": "success", "data": { } }
{ "code": 2001, "message": "provider not found", "data": null }
```

```java
// hify-common 定义
public class Result<T> {
    private int code;
    private String message;
    private T data;

    public static <T> Result<T> ok(T data) { ... }
    public static <T> Result<T> fail(ErrorCode errorCode) { ... }
}
```

### 6.3 分页

请求参数（Query String）：

| 参数 | 类型 | 默认值 | 上限 |
|---|---|---|---|
| `page` | int | 1 | — |
| `pageSize` | int | 20 | 100 |

响应固定为 `Result<PageResult<T>>`：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "list": [...],
    "total": 100,
    "page": 1,
    "pageSize": 20
  }
}
```

```java
// hify-common 定义
public class PageResult<T> {
    private List<T> list;
    private long total;
    private int page;
    private int pageSize;
}
```

### 6.4 空值约定

```
列表字段为空  →  返回 []，禁止返回 null
字符串字段为空 →  返回 ""，禁止返回 null
对象不存在    →  data 返回 null，code 返回对应错误码
```

### 6.5 错误码

四位数字，按模块分段，同一模块内部自增：

| 段 | 模块 | 示例 |
|---|---|---|
| 1000–1999 | 通用（参数校验、权限、系统错误） | 1001 参数缺失，1002 未登录 |
| 2000–2999 | Provider（模型供应商） | 2001 供应商不存在，2002 连接失败 |
| 3000–3999 | Agent | 3001 Agent 不存在 |
| 4000–4999 | Chat（对话） | 4001 会话不存在，4002 流式超时 |
| 5000–5999 | MCP（工具） | 5001 工具执行失败 |
| 6000–6999 | Workflow | 6001 工作流配置非法 |
| 7000–7999 | Knowledge（知识库） | 7001 知识库不存在，7002 文档解析失败 |

```java
// hify-common 定义
public enum ErrorCode {
    // 通用
    PARAM_INVALID(1001, "参数校验失败"),
    UNAUTHORIZED(1002, "未登录或登录已过期"),
    FORBIDDEN(1003, "无操作权限"),
    SYSTEM_ERROR(1999, "系统内部错误"),
    // Provider
    PROVIDER_NOT_FOUND(2001, "供应商不存在"),
    PROVIDER_CONNECT_FAIL(2002, "供应商连接失败"),
    // 其余模块按段扩展...
    ;

    private final int code;
    private final String message;
}
```

### 6.6 Controller 参数绑定

`@PathVariable`、`@RequestParam`、`@RequestHeader` 必须**显式声明绑定名**（即便与变量名相同也要写），不依赖编译器的 `-parameters` 标志：

```java
// ✗ 编译产物缺少 -parameters 时，首次请求抛
//   IllegalArgumentException: Name for argument of type [...] not specified,
//   and parameter name information not available via reflection
@PathVariable Long id
@RequestParam Integer page

// ✓ 显式声明 value，与编译标志无关
@PathVariable("id") Long id
@RequestParam("page") Integer page
@RequestParam(value = "providerType", required = false) String providerType
```

原因：Java 默认编译不把方法参数名写入字节码（需 `-parameters` 才保留），Spring 拿不到形参名就回退到失败而不是猜测。生产环境构建链未必都开 `-parameters`，显式声明是更稳的工程做法。

### 6.7 Spring Cache SpEL 表达式

`@Cacheable` / `@CacheEvict` / `@CachePut` 的 `key` / `condition` / `unless` 表达式**禁止用 `#参数名`，统一改 `#p0` / `#p1` / ... 按位置引用**：

```java
// ✗ 缺 -parameters 时 #id 解析为 null，所有调用共享同一 key
//   首次缓存后所有 id 都返回同一份数据 —— 与编译产物强耦合
@Cacheable(cacheNames = "provider", key = "'detail:' + #id")
public ProviderDetailResp getDetail(Long id) { ... }

// ✓ #p0 按形参位置取值，与编译标志无关
@Cacheable(cacheNames = "provider", key = "'detail:' + #p0")
public ProviderDetailResp getDetail(Long id) { ... }

@Cacheable(
    cacheNames = "provider",
    key = "'list:' + #p0 + ':' + #p1 + ':' + #p2 + ':' + #p3"
)
public PageResult<ProviderResp> list(String type, Integer enabled, Integer page, Integer pageSize) { ... }
```

根因同 §6.6：参数名信息默认不进字节码。区别在于 Spring MVC 拿不到名字会直接抛异常，而 Spring Cache 会**静默把 SpEL 解析为 null**，导致缓存按"幽灵 key"运作——所有调用命中同一条记录，bug 极难定位。位置引用 `#p0` 由 SpEL 直接从 `EvaluationContext.args[0]` 取，跟参数名信息无关，是真正"编译标志无关"的写法。

---

## 7. behavior 指令（AI 执行指南）

### 7.1 写代码时

- 每个功能用最简单直接的方式实现，不引入不必要的设计模式，除非明确要求
- 不做过度抽象；不引入技术栈以外的依赖，需要时先询问
- 所有外部调用必须有超时设置
- 配置项外化到 `application.yml`，不硬编码
- 新功能需判断模块归属，例如模型接入代码必须放在 `hify-provider`
- 严格使用既有包结构，禁止自行创建新包；如需新包必须先询问确认
- Controller 入参必须包含 `@Validated` 或 `@Valid`；返回值必须转换为 DTO，禁止直接返回 Entity
- 创建新表时确保 `deleted` 字段包含在复合索引中
- 查询一律使用 `LambdaQueryWrapper`，禁止硬编码字段名字符串
- 所有 API 接口和复杂 Service 方法必须包含 Javadoc，注明参数含义及异常情况

### 7.2 改代码时

- 先理解相关模块的设计意图，再动手
- 不为新功能破坏已有接口契约
- 涉及对话逻辑时，确认 `SseEmitter` 的并发处理安全且使用了指定线程池
- 改完确保已有测试通过

### 7.3 不确定时

- 架构选择给出 2-3 个方案对比，由我拍板，不自行决定
- 规范未覆盖的情况先询问，不自己编规矩
