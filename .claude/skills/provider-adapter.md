---
name: provider-adapter
description: Hify 接入新 LLM 供应商（如 Gemini / Azure OpenAI / AWS Bedrock 等）的标准流程：分析 API → 实现策略类 → 注册到 Service → 验证。基于现有 ProviderConnectivityStrategy 体系。
---

# 接入新 LLM 供应商

## 适用场景

为 Hify 新增一个 LLM 供应商接入。当前已有：openai / openai_compatible / anthropic / ollama。

> **术语澄清**：技术上是 **Strategy 模式**（`ProviderConnectivityStrategy` 接口 + 多个 `@Component` 实现），Service 启动时由 Spring 自动收集 `List<Strategy>` 打平成 `Map<type, strategy>`。本 Skill 标题用「Adapter」是从"每个类适配一个供应商协议"的视角，与代码命名不冲突。

整个接入过程的核心约束：**「新供应商接入」复杂度必须保持 O(1)**——只动一个策略类 + 前端两个枚举。如果发现还要改 Service / Controller / DTO，停下来想想是不是抽象层级有问题。

---

## 流程

### 1 · 分析 API

**产出物**：接入备忘录（一段说明 + 一张事实表）

需要明确的事实：

| 维度 | 内容 |
|---|---|
| 协议归属 | OpenAI 兼容 / Anthropic 兼容 / 完全自定义 |
| list-models 端点 | URL path（用于连通性测试） |
| 鉴权方式 | Bearer / x-api-key / 查询参数 / Sigv4 等 |
| 必需额外 header | 如 Anthropic 的 `anthropic-version` |
| 响应中模型列表字段名 | `data` / `models` / 其他 |
| baseUrl 形态 | 是否带 region / path prefix（Azure 等） |
| providerType 标识符 | 小写下划线，如 `gemini` / `azure_openai` |

**踩坑**
- ⚠️ **文档不一致时以真实抓包为准**：先 curl 一次验证 list-models 响应结构，再写策略
- ⚠️ **"OpenAI 兼容" ≠ 100% 协议兼容**：有些兼容服务（vLLM、部分本地推理框架）只兼容 `/v1/chat/completions`，不实现 `/v1/models`——必须独立判断
- ⚠️ **providerType 命名一旦上线就是契约**：会写入 DB、前端枚举、未来 API 文档；起名要稳，不要事后改

**等待用户确认 ⏸**
- [ ] providerType 标识符的命名
- [ ] 是否归并到现有策略（如 azure 是否走 OpenAiCompatible）还是新建策略

---

### 2 · 实现 Adapter（策略类）

**产出物**：`hify-provider/src/main/java/com/hify/provider/service/connectivity/{Xxx}ConnectivityStrategy.java`

**模板**：
```java
@Component
public class XxxConnectivityStrategy extends AbstractProviderConnectivityStrategy {

    @Override
    public Set<String> supports() {
        return Set.of("xxx");   // 可同时返回多个 type 共用此策略
    }

    @Override
    public ProbeRequest buildProbe(Provider provider) {
        String url = trimTrailingSlash(provider.getBaseUrl()) + "/v1/models";
        Map<String, String> headers = Map.of(
                "Authorization", "Bearer " + readApiKey(provider)
        );
        return new ProbeRequest(url, headers, "data");
    }
}
```

**必做项**
- 继承 `AbstractProviderConnectivityStrategy`，复用 `readApiKey` / `readExtraString` / `trimTrailingSlash`
- 标 `@Component`（Spring 自动收集到 Service 策略表）
- `supports()` 返回不可变 `Set<String>`（`Set.of(...)`）
- `buildProbe()` **只描述"如何探测"**：URL / headers / 响应字段名；不做 HTTP / 计时 / 错误翻译（公共逻辑在 Service）

**「用现有策略 vs 新建策略」决策表**

| 与现有协议的差异 | 处理方式 |
|---|---|
| 100% 一致（URL / headers / 响应结构） | 加进现有策略的 `supports()`，不新建类 |
| 90% 一致，仅响应字段名 / 多个 header 不同 | 新建策略类 |
| 鉴权机制完全独立（Sigv4 / OAuth 等） | 新建策略类，可能需扩展 `ProbeRequest` 接口 |

---

### 3 · 注册到 Service

**实际上没有显式 Factory**——`ProviderConnectivityServiceImpl` 构造时通过 `List<ProviderConnectivityStrategy>` 自动收集所有 `@Component`，`buildStrategyMap()` 打平成 `Map<type, strategy>`。

**"注册"动作 = 类标 `@Component` + `supports()` 返回新 type**，仅此而已。

**启动期保障**
- 同一 type 被多个策略 `supports()` 覆盖 → 立刻抛 `IllegalStateException`（防止静默走错策略）
- 启动无异常 = 注册成功

**前端配套**（同步改 2 处）：
- [hify-web/src/api/provider.ts](hify-web/src/api/provider.ts) `ProviderTypeCode` 枚举加新值
- [hify-web/src/views/provider/ProviderList.vue](hify-web/src/views/provider/ProviderList.vue) `TYPE_LABELS` 与 `TYPE_OPTIONS` 加新条目；若鉴权方式不同，更新 `defaultAuthType()`

---

### 4 · 验证

**最小验证（连通性）**
1. 数据库 INSERT 一条测试数据：`providerType=新值`, `baseUrl=真实地址`, `authConfig={"apiKey":"有效 key"}`
2. 前端点「测试」按钮 → 期望 `success=true, modelCount>0, latencyMs<10000`
3. 故意错配 apiKey（改成 `sk-invalid`）→ 期望 `success=false, errorMessage="认证失败（HTTP 401）..."`
4. 故意错配 baseUrl（改成 `http://localhost:9999`）→ 期望 `success=false`，errorMessage 含「超时」或「解析失败」

**回归验证**
- 其他 provider type 的「测试」按钮仍然正常——核心改动只在新策略类内，不应影响其他

**Checklist**
- [ ] 启动日志无 `IllegalStateException`（无重复 `supports`）
- [ ] 测试连接成功，modelCount 与供应商控制台数字一致
- [ ] 错误路径（错 key / 错 URL）错误码翻译正确
- [ ] 前端 TYPE_LABELS / TYPE_OPTIONS 显示新供应商
- [ ] 既有 provider type 无回归

---

## 全局踩坑速查

| # | 现象 | 根因 | 修法 |
|---|---|---|---|
| 1 | 「暂不支持的协议类型」错误，但策略已实现 | DB 写入的 providerType 字符串与 `supports()` 返回值不一致（如 DB 是 `Azure_OpenAI`，策略 supports `azure_openai`） | 三处统一：DB / 策略 supports / 前端枚举 |
| 2 | 启动 `IllegalStateException: providerType=xxx 被多个连通性策略覆盖` | 两个 `@Component` 策略的 `supports()` 都包含同一 type | 删除其中一个，或合并实现 |
| 3 | `Authorization` header 拼出 `Bearer null` | `authConfig.apiKey` 没传，`readApiKey` 返回空串 + 拼接后变 `Bearer ` | 提交前在 `authConfig` 校验 apiKey 必填 |
| 4 | 测试连接超时但供应商 API 健康 | 漏带必需 header（如 Anthropic 的 `anthropic-version`），服务端拒绝 → 不返回 → 客户端等到 timeout | 抓包验证 headers，必要时在 `extraConfig` 增加新字段 |
| 5 | OpenAI 兼容供应商返回 404 | 该供应商没实现 `/v1/models`（只兼容 `/v1/chat/completions`） | 新建策略，探测路径换成发送最小 chat 请求 |
| 6 | 接入后发现 Service 里要加 if-else | 抽象层级失败——type-specific 逻辑没装进策略 | 把分支提到策略类的新方法，必要时扩展 `ProviderConnectivityStrategy` 接口 |

---

## 流程心法

- **「新供应商接入」的复杂度必须保持 O(1)**：只动一个策略类 + 前端 2 处枚举。一旦发现还要改 Service / Controller / DTO，停下来重新审视抽象。
- **共享逻辑提到 `AbstractProviderConnectivityStrategy` 或 Service**，**不要在策略类之间复制**。策略类应当"窄而高"——每个文件只做一种供应商的差异部分。
- **测试用真实账号，不要 mock**。LLM 供应商的协议细节经常没文档化，mock 出来的不可靠；mock 通过 + 真账号失败是常态。
- **不要给"将来可能用到"的 type 写预留策略**——YAGNI。下一个供应商真要接时再写。
- **Skill / CLAUDE.md 是流程模板，不是变更记录**——接入一个新 provider 不应触发 Skill 更新；只有发现新一类陷阱时才回头补踩坑速查。
