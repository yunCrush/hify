import { ref, type Ref } from 'vue'

/**
 * useRequest 选项。
 */
export interface UseRequestOptions<T> {
  /** 是否在 setup 阶段立即执行一次（默认 false） */
  immediate?: boolean
  /** data 的初始值，立即执行前显示这个值 */
  initialData?: T
  /** 成功回调 */
  onSuccess?: (data: T) => void
  /** 失败回调（response 拦截器已弹错误提示，这里通常用于回滚 UI） */
  onError?: (error: unknown) => void
}

/**
 * useRequest 返回值。
 */
export interface UseRequestReturn<T, P extends unknown[]> {
  /** 接口返回数据 */
  data: Ref<T | undefined>
  /** 请求中标志，可绑到 v-loading */
  loading: Ref<boolean>
  /** 错误对象，请求成功时为 null */
  error: Ref<unknown>
  /** 触发请求；返回 Promise，成功时 resolve 数据，失败时 resolve undefined（错误已记录到 error） */
  execute: (...args: P) => Promise<T | undefined>
}

/**
 * 请求状态管理。
 *
 * <p>消除 try-catch-finally 样板代码，统一管理 loading / data / error 三态。
 *
 * @example
 * ```ts
 * const { data: providers, loading, execute } = useRequest(getProviders, { immediate: true })
 * ```
 */
export function useRequest<T, P extends unknown[] = []>(
  api: (...args: P) => Promise<T>,
  options: UseRequestOptions<T> = {},
): UseRequestReturn<T, P> {
  const data = ref<T | undefined>(options.initialData) as Ref<T | undefined>
  const loading = ref(false)
  const error = ref<unknown>(null)

  async function execute(...args: P): Promise<T | undefined> {
    loading.value = true
    error.value = null
    try {
      const result = await api(...args)
      data.value = result
      options.onSuccess?.(result)
      return result
    } catch (e) {
      error.value = e
      options.onError?.(e)
      return undefined
    } finally {
      loading.value = false
    }
  }

  if (options.immediate) {
    // 立即执行场景必须是无参 api，否则 TS 阻止
    void execute(...([] as unknown as P))
  }

  return { data, loading, error, execute }
}
