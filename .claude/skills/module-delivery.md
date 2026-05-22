---
name: module-delivery
description: Hify 业务模块从设计到上线的标准交付流程（如 provider / agent / chat / knowledge 等）。包含分阶段产出物、验证方式、关键决策点（需用户确认）和踩坑速查。
---

# Hify 业务模块交付流程

## 适用场景

为 Hify 新增或重构一个业务模块——从需求咨询、数据建模、后端分层落地，到前端 API 对接、完整验收。

模块归属判断：模型接入 → `hify-provider`；Agent 配置 → `hify-agent`；对话链路 → `hify-chat`；RAG → `hify-knowledge`；工具集成 → `hify-mcp`；工作流 → `hify-workflow`；跨模块公共能力 → `hify-common`。**不要随意新建包**，需新包先询问。

---

## 阶段 1 · 设计咨询（Discovery）

**入口动作**：进入咨询模式。先穷举主流方案 / 横向对比，再收敛。不自行决定关键架构（CLAUDE.md §7.3）。

**产出物**
- 模块边界文档：做什么 / 不做什么（参考 CLAUDE.md §1.2 / §1.3 的列举形式）
- 数据模型草案：表名、字段类型、关系、索引
- 协议/抽象层设计（如 provider_type / auth_type 拆分）

**验证方式**
- 拿草案的边界与 CLAUDE.md §1.3「不做什么」对照，不应越界
- 数据模型字段数控制在「能用就好」，不为假想需求加列

**等待用户确认 ⏸**
- [ ] 模块功能列表
- [ ] 表结构与字段拆分粒度（如多个相关字段是否合并）
- [ ] 列表视图 vs 详情视图的字段差异（**敏感字段如 apiKey / password 只暴露在详情**）
- [ ] 缓存策略（命中点、TTL、失效边界）
- [ ] 列表排序规则（按 sortOrder + id 升序 / 创建时间倒序 / 其他）

> 用户未拍板前不要进入下一阶段。

---

## 阶段 2 · 数据模型与 DDL

**产出物**
- `hify-app/src/main/resources/db/schema.sql` 中的 `CREATE TABLE`
- 如果是改既有表，**必须**在该表 `CREATE TABLE` 紧下方追加对应 `ALTER TABLE` 迁移段（CLAUDE.md §4.4）

**必做项**
- 通用字段：`id BIGINT AUTO_INCREMENT`、`created_at/updated_at DATETIME(3)`、`deleted TINYINT(1) DEFAULT 0`
- 字符集 `utf8mb4 + utf8mb4_unicode_ci`
- 所有字段 `NOT NULL`，文本默认 `''`，数字默认 `0`
- 复合索引带上 `deleted` 字段；命名 `idx_{表}_{列}` / `uk_{表}_{列}`
- TEXT/BLOB 不建索引
- 1:1 关联表用 `UNIQUE(parent_id, deleted)` 而非简单 UK

**验证方式**
- 应用启动加载 schema.sql 无 SQL 异常
- 直接 `mysql -e "SHOW CREATE TABLE xxx"` 比对预期

**等待用户确认 ⏸**
- [ ] DDL 草案
- [ ] 已建库环境的 ALTER 迁移段是否完整

**踩坑**
- ⚠️ **修改已有表必须双写**：CREATE TABLE 原地更新（代表最新全量 schema）+ 同表下方追加 ALTER（已部署环境直接复制升级）。每条 ALTER 上方写注释 `-- alter @ YYYY-MM-DD：原因`。漏掉 ALTER 段，老环境无法升级；漏掉原地更新，新环境建表落后。

---

## 阶段 3 · 后端分层实现

按顺序逐层完成，**每层编译/curl 验证通过再进下一层**。

### 3.1 Entity + Mapper

**产出物**：`com.hify.{module}.entity.{Xxx}` + `com.hify.{module}.mapper.{Xxx}Mapper`

**必做项**
- 加 `@TableName("xxx")`；通用字段继承 `BaseEntity`（无法继承时显式声明 deleted / 时间字段）
- 字段类型与 DDL 严格对齐
- **字段名含数字时显式 `@TableField("...")`**（MP 默认 camelCase→snake_case **不会**在字母-数字间加下划线）
- 进 Redis 缓存的实体 `implements Serializable`
- Mapper 继承 `BaseMapper<Xxx>`

**验证**：启动无 BeanCreation 异常；`mapper.selectById()` 能正确读出字段。

**踩坑**
- ⚠️ `inputPricePer1k` → MP 默认映射成 `input_price_per1k`（**没有**字母-数字下划线），但 DDL 列名一般写 `input_price_per_1k`。修复：
  ```java
  @TableField("input_price_per_1k")
  private BigDecimal inputPricePer1k;
  ```

### 3.2 DTO（req / resp）

**产出物**
- `dto/req/{Xxx}CreateReq.java` / `{Xxx}UpdateReq.java`
- `dto/resp/{Xxx}Resp.java`（列表视图） / `{Xxx}DetailResp.java`（详情视图）

**必做项**
- 请求 DTO 加 JSR303：`@NotBlank @NotNull @Size @Pattern @Email` 等
- 响应 DTO `implements Serializable`（Spring Cache + Redis 需要）
- **敏感字段只暴露在详情**：authConfig / apiKey / 密码不进列表 Resp
- Entity → DTO 用 `BeanUtils.copyProperties` 或 MapStruct

**验证**：编译通过；序列化往返不丢字段。

### 3.3 Service（接口 + Impl）

**产出物**：`service/{Xxx}Service` 接口 + `service/impl/{Xxx}ServiceImpl`

**必做项**
- 写操作：`@Transactional(rollbackFor = Exception.class)` + `@CacheEvict(cacheNames = ..., allEntries = true)`，**create / update / delete 都要挂**
- 读操作：`@Cacheable(cacheNames = ..., key = "...")`
- **SpEL 表达式用位置参数 `#p0` / `#p1`，不用 `#参数名`**（CLAUDE.md §6.7）
- 可为 null 的参数用 Elvis 兜底：`(#p0 ?: '')`
- 列表查询批量预填关联字段，避免 N+1（一次查回所有 id 的关联数据，Java 侧 group）
- 查询统一 `LambdaQueryWrapper`，禁止硬编码字段名字符串（CLAUDE.md §7.1）
- 名称/编码唯一性在 Service 层主动校验作为兜底（DB 唯一索引由 `GlobalExceptionHandler` 兜住）

**验证**
- curl 走完 CRUD
- 验证缓存：相同入参第二次调用应无 SQL 日志（dev profile NoOpCacheManager 例外）
- 验证缓存失效：create/update/delete 后立刻 list，应取到最新数据

**等待用户确认 ⏸**
- [ ] 列表预填哪些汇总字段（如 modelCount / healthStatus）
- [ ] 缓存粒度：按 id 精准失效 vs `allEntries = true`

**踩坑**
- ⚠️ `@Cacheable(key = "'detail:' + #id")` 在缺 `-parameters` 编译标志时 **静默解析为 null**，所有 id 共享同一 key——不同入参返回同一数据，bug 极隐蔽。Spring MVC 会抛异常，Spring Cache 不会。统一用 `#p0`。
- ⚠️ `key = "'list:' + #p0 + ':' + #p1"` 当 `#p0`/`#p1` 是 null（"不过滤"语义）时拼成字面量 `null`。建议 `(#p0 ?: '')` 折成空串，key 更干净。
- ⚠️ **create 容易漏挂 `@CacheEvict`**——只挂 update/delete 而不挂 create 是过度保守的设计，会导致页面新增后列表 30 分钟内不刷新。
- ⚠️ multi-catch 父子异常类不能并列：`catch (SocketTimeoutException | InterruptedIOException)` 编译失败，前者是后者子类。

### 3.4 Controller

**产出物**：`controller/{Xxx}Controller.java`

**必做项**
- 路径 `/api/v1/{资源复数}`，非 CRUD 用动词短语：`/api/v1/providers/{id}/test-connection`
- **`@PathVariable("id") Long id` 显式声明 name**，每个参数都写（CLAUDE.md §6.6）
- `@RequestParam(value = "...", required = false)` 同上
- 请求体加 `@Valid`
- 返回 `Result<T>` / `PageResult<T>`，**禁止直接返回 Entity**
- 每个接口 Javadoc：参数含义 + 可能的业务错误码

**验证**：curl 覆盖所有接口；校验失败返回 `code=1001`；资源不存在返回模块错误码（如 2001）。

**踩坑**
- ⚠️ `@PathVariable Long id` 不写名字编译能过，但首次请求抛 `IllegalArgumentException: Name for argument... not available via reflection`，因为参数名信息默认不进字节码。

### 3.5 配套基础设施

**产出物**
- `ErrorCode` 枚举新增本模块错误码（按段：2xxx provider / 3xxx agent / ...，CLAUDE.md §6.5）
- `GlobalExceptionHandler` 新增唯一索引冲突映射：`uk_{table}_{col}` → `{XXX}_DUPLICATE`
- 用到异步/定时任务的模块，确认 `AsyncConfig` 命名线程池已启用

**验证**：故意触发各类异常，返回的是 `Result.fail(...)` 而非 5xx 堆栈。

---

## 阶段 4 · 外部调用 / 后台任务（如有）

**产出物**
- HTTP 调用封装（如 `LlmHttpClient.get(url, headers, timeoutSeconds)`，必须带超时）
- `@Scheduled` 定时任务类

**必做项**
- 所有外部调用必须超时（CLAUDE.md §2.3：流式 120s，非流式 60s）
- 异常隔离：单条失败不能阻塞批量（safeCheck 模式 try/catch 所有异常）
- 接入 Resilience4j 熔断
- **dev 期 `@Scheduled` 先注释**，调通后再启用，避免日志噪声

**等待用户确认 ⏸**
- [ ] cron 表达式 / 频率
- [ ] 状态字段的语义收敛（如三态 UP/DOWN/UNKNOWN vs 四态加 DEGRADED）

---

## 阶段 5 · 前端 API 对接

**产出物**
- `hify-web/src/api/{module}.ts`：类型定义 + 调用函数
- `hify-web/src/views/{module}/{Xxx}List.vue` 替换 mock 为真实 API

**必做项**
- TS 类型与后端 DTO 1:1 对齐，含枚举字面量类型（`'openai' | 'anthropic' | ...`）
- API 函数显式声明返回泛型：`getXxxList(query): Promise<PageData<Xxx>>`
- `request.ts` 拦截器把后端 `PageResult { code, data:[], total, page, size }` 重塑为 HifyTable 期望的 `PageData<T> { list, total, page, size }`
- 编辑场景判断：列表 DTO 不含的敏感字段（如 apiKey）→ 编辑时调详情接口回填，或留空显示"留空保持原值"
- 错误已由 request 拦截器统一弹窗，业务层 `catch` 块只写注释 `/* 已弹窗 */`，**不要重复 toast**

**验证方式**
- 浏览器走完整流程：列表 → 新增 → 编辑 → 删除 → 业务动作（如测试连接）→ 详情查看
- Network 面板比对 payload 与后端是否一致

**踩坑**
- ⚠️ 后端 `PageResult` / `Result` immutable + 私有构造时，Jackson 从 Redis 反序列化报 `no Creators`。修复：给构造加 `@JsonCreator + @JsonProperty("...")`，每个字段都标。
- ⚠️ Vue/TS request 拦截器返回类型与 axios `AxiosResponse` 默认签名冲突，callback 上标 `: any`，由 helpers 的 `as unknown as Promise<T>` 接力承担最终类型。

---

## 阶段 6 · 完整验收

**Checklist**
- [ ] 编译通过：`mvn clean install` / `pnpm build`
- [ ] curl 走完所有后端接口，含失败路径（校验、不存在、权限）
- [ ] 浏览器走完 UI 主流程
- [ ] schema.sql 双写完整（CREATE 已更新 + ALTER 已追加）
- [ ] 配置项已外化到 `application.yml`，无硬编码
- [ ] CLAUDE.md 中无新的违反项
- [ ] Redis 临时不可用时（NoOpCacheManager / 切 dev profile）能正常跑

---

## 全局踩坑速查（按踩中频次）

| # | 现象 | 根因 | 修法 |
|---|---|---|---|
| 1 | 首次请求 `IllegalArgumentException: Name for argument...` | `@PathVariable` 没写显式 name，参数名信息不在字节码里 | `@PathVariable("id") Long id` |
| 2 | 缓存"串数据"，不同 id 返回同一记录 | `@Cacheable(key = "#id")` SpEL 拿不到参数名，静默解析为 null | 改 `#p0` / `#p1` |
| 3 | `Unknown column 'xxx_per1k' in 'field list'` | MP camelCase→snake 在字母-数字间不加下划线 | 显式 `@TableField("xxx_per_1k")` |
| 4 | `no Creators` 反序列化失败（Redis 缓存复杂对象） | immutable + 私有构造，Jackson 找不到反序列化入口 | 构造加 `@JsonCreator + @JsonProperty` |
| 5 | 页面新增后列表 30 分钟不刷新 | `create()` 漏挂 `@CacheEvict` | create/update/delete 都挂 |
| 6 | multi-catch 编译报错 | 父子异常并列：`SocketTimeoutException extends InterruptedIOException` | 只 catch 父类 |
| 7 | 控制台中文 `��` 乱码 | MyBatis `StdOutImpl` 绕过 logback + Windows cp936 | yml 改 `log-impl: org.apache.ibatis.logging.slf4j.Slf4jImpl`；PowerShell `chcp 65001` |
| 8 | 老环境部署后表结构落后 | 改 schema.sql 只更新 CREATE，没追加 ALTER | 双写（CLAUDE.md §4.4） |
| 9 | 列表接口泄露 apiKey | DTO 直接复用详情 Resp | 列表 Resp 与详情 Resp 拆开 |
| 10 | 注释里"按需求约束"找不到来源 | 自己给自己绑了不存在的约束 | 注释中"按需求/规范/约束"等措辞必须可追溯到 issue / CLAUDE.md 章节 / 对话明示 |

---

## 流程心法

- **每个阶段产出确认后再进下一步**，不要并行展开多个阶段
- **架构选择给 2-3 方案，由用户拍板**（CLAUDE.md §7.3），不自行决定
- 「等待用户确认 ⏸」清单（设计 / DDL / 缓存策略 / 字段拆分）一律不跳过
- 改既有代码时先理解既有意图（CLAUDE.md §7.2），不破坏接口契约
- 注释里写 "按需求/规范/约束" 等措辞必须有可追溯来源；否则就是制造伪权威
- dev profile 缓存禁用（NoOpCacheManager）是开发期默认状态；prod 才走真缓存
- 任何外部调用必须带超时；任何写多步必须 `@Transactional`；任何缓存 SpEL 必须 `#p0`
