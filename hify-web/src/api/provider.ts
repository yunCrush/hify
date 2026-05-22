import { del, get, post, put } from '@/utils/request'
import type { PageData, PageQuery } from '@/components/HifyTable.vue'

/* ─────────────────────────────────────────────────────────────
 * 类型定义（与后端 com.hify.provider.dto 对齐）
 * ─────────────────────────────────────────────────────────── */

export type ProviderTypeCode =
  | 'openai'
  | 'openai_compatible'
  | 'anthropic'
  | 'gemini'
  | 'ollama'

export type AuthTypeCode =
  | 'BEARER_TOKEN'
  | 'API_KEY_HEADER'
  | 'QUERY_PARAM'
  | 'CUSTOM_HEADERS'
  | 'NONE'

export type HealthStatus = 'UNKNOWN' | 'UP' | 'DOWN' | 'DEGRADED'

/** 列表/详情共用的基础视图，对应后端 ProviderResp */
export interface Provider {
  id: number
  code: string
  name: string
  providerType: ProviderTypeCode
  baseUrl: string
  authType: AuthTypeCode
  enabled: number
  sortOrder: number
  remark: string
  createdAt: string
  updatedAt: string

  // 关联汇总字段（后端批量填充）
  modelCount: number
  healthStatus: HealthStatus
  healthLatencyMs: number
}

/** 详情视图中的模型条目，对应后端 ModelConfigResp */
export interface ModelConfig {
  id: number
  providerId: number
  code: string
  name: string
  modelType: number
  contextLength: number
  maxTokens: number
  supportsStream: number
  supportsTools: number
  supportsVision: number
  supportsJson: number
  enabled: number
  sortOrder: number
}

/** 详情视图中的健康状态，对应后端 ProviderHealthResp */
export interface ProviderHealth {
  status: HealthStatus
  lastCheckAt: string | null
  lastSuccessAt: string | null
  latencyMs: number
  lastErrorCode: string
  lastErrorMessage: string
  failCount: number
}

/** 详情接口返回，对应后端 ProviderDetailResp */
export interface ProviderDetail extends Provider {
  authConfig: Record<string, unknown>
  extraConfig: Record<string, unknown>
  models: ModelConfig[]
  health: ProviderHealth | null
}

/** 创建/更新入参，对应后端 ProviderCreateReq / ProviderUpdateReq */
export interface ProviderUpsertReq {
  code: string
  name: string
  providerType: ProviderTypeCode
  baseUrl: string
  authType: AuthTypeCode
  authConfig: Record<string, unknown>
  extraConfig?: Record<string, unknown>
  enabled?: number
  sortOrder?: number
  remark?: string
}

/** 连通性测试结果，对应后端 ConnectionTestResult */
export interface ConnectionTestResult {
  success: boolean
  latencyMs: number
  modelCount: number
  errorMessage: string
}

/* ─────────────────────────────────────────────────────────────
 * API 方法
 * ─────────────────────────────────────────────────────────── */

/** 分页列表，HifyTable 直接消费返回的 PageData 形状 */
export function getProviderList(query: PageQuery): Promise<PageData<Provider>> {
  return get<PageData<Provider>>('/v1/providers', { params: query })
}

/** 详情：含模型清单与健康状态 */
export function getProviderDetail(id: number): Promise<ProviderDetail> {
  return get<ProviderDetail>(`/v1/providers/${id}`)
}

export function createProvider(req: ProviderUpsertReq): Promise<Provider> {
  return post<Provider>('/v1/providers', req)
}

export function updateProvider(id: number, req: ProviderUpsertReq): Promise<Provider> {
  return put<Provider>(`/v1/providers/${id}`, req)
}

export function deleteProvider(id: number): Promise<void> {
  return del<void>(`/v1/providers/${id}`)
}

/** 触发一次同步连通性测试，结果 200 内携带 success/latency/modelCount/error */
export function testConnection(id: number): Promise<ConnectionTestResult> {
  return post<ConnectionTestResult>(`/v1/providers/${id}/test-connection`)
}
