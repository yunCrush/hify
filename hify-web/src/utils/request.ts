import axios, { type AxiosInstance, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'

/**
 * 统一响应体（与后端 com.hify.common.result.Result 对齐）
 */
export interface ApiResult<T = unknown> {
  code: number
  message: string
  data: T
}

/**
 * 分页响应（与后端 com.hify.common.result.PageResult 对齐）
 */
export interface ApiPageResult<T = unknown> extends ApiResult<T[]> {
  total: number
  page: number
  size: number
}

const request: AxiosInstance = axios.create({
  baseURL: '/api',
  timeout: 130_000, // 略大于后端 SSE 超时 120s
  headers: {
    'Content-Type': 'application/json',
  },
})

// 请求拦截器：自动注入 JWT
request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('hify_token')
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error),
)

/**
 * 响应拦截器：
 *   - code === 200 且响应体携带分页元数据（total/page/size）：
 *       重组为 { list, total, page, size } 形状返回，匹配 HifyTable 的 PageData 契约
 *   - code === 200 普通响应：直接返回 result.data
 *   - code !== 200：用 ElMessage.error 弹出 message，并 reject 让调用方走 catch
 *   - HTTP 错误（401/5xx 等）：按状态码弹友好提示，再 reject 原始 error
 *
 * 后端 PageResult 继承 Result<List<T>>，序列化后 data 是数组、total/page/size 在顶层；
 * 前端 HifyTable 要求 { list, total, page, size }，本拦截器负责这次形状转换。
 */
request.interceptors.response.use(
  // 拦截器有意"重塑"响应体（Result → data 或 PageData），axios 默认签名要求
  // 返回 AxiosResponse，会与本意冲突。显式标 any 让外层 helpers 的
  // `as unknown as Promise<T>` 接力承担最终类型。
  (response): any => {
    const result = response.data as ApiResult & {
      total?: number
      page?: number
      size?: number
    }
    if (result.code === 200) {
      if (
        Array.isArray(result.data) &&
        typeof result.total === 'number' &&
        typeof result.page === 'number' &&
        typeof result.size === 'number'
      ) {
        return {
          list: result.data,
          total: result.total,
          page: result.page,
          size: result.size,
        }
      }
      return result.data
    }
    ElMessage.error(result.message || '请求失败')
    return Promise.reject(new Error(result.message))
  },
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      ElMessage.error('登录已过期，请重新登录')
      localStorage.removeItem('hify_token')
      // TODO: 跳转登录页
    } else if (status >= 500) {
      ElMessage.error('服务器异常，请稍后重试')
    } else {
      ElMessage.error(error.message || '网络异常')
    }
    return Promise.reject(error)
  },
)

// 拦截器已把响应体解包为 data，
// helpers 通过类型断言把 axios 的默认 AxiosResponse<T> 修正为 Promise<T>，
// 调用方可以直接 const list = await get<Agent[]>('/v1/agents')

export function get<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T> {
  return request.get(url, config) as unknown as Promise<T>
}

export function post<T = unknown>(
  url: string,
  data?: unknown,
  config?: AxiosRequestConfig,
): Promise<T> {
  return request.post(url, data, config) as unknown as Promise<T>
}

export function put<T = unknown>(
  url: string,
  data?: unknown,
  config?: AxiosRequestConfig,
): Promise<T> {
  return request.put(url, data, config) as unknown as Promise<T>
}

export function del<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T> {
  return request.delete(url, config) as unknown as Promise<T>
}

export default request
