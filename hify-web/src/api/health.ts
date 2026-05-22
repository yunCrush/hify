import { get } from '@/utils/request'

/**
 * 业务健康检查响应（与后端 /api/v1/health 返回的 Result.data 对齐）
 *
 * 字段保持宽松，后端扩展时只在此追加可选属性即可。
 */
export interface HealthInfo {
  status: string
  timestamp?: string
}

/**
 * 调用业务健康检查接口。
 *
 * 注意：与 Spring Boot Actuator 的 /actuator/health 不同，
 * 此处走业务路由，会经过统一鉴权和 Result 包装。
 */
export function getHealth(): Promise<HealthInfo> {
  return get<HealthInfo>('/v1/health')
}
