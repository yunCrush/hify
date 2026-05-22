import { ElMessageBox } from 'element-plus'
import { notifySuccess } from '@/utils/notify'

/** 通用确认参数 */
export interface ConfirmOptions {
  /** 弹窗标题，默认"提示" */
  title?: string
  /** 弹窗主体文案 */
  message: string
  /** 确认按钮文字，默认"确定" */
  confirmText?: string
  /** 取消按钮文字，默认"取消" */
  cancelText?: string
  /** 视觉类型，默认 warning */
  type?: 'warning' | 'info' | 'success' | 'error'
  /** 操作成功后的提示文案；不传则不弹提示 */
  successText?: string
}

/**
 * 确认弹窗 + 异步动作组合工具。
 *
 * <p>把"弹确认 → 调接口 → 弹成功提示"三步收敛为一行调用。
 *
 * @example 删除场景：
 * ```ts
 * const { confirmDelete } = useConfirm()
 * confirmDelete('OpenAI Production', () => deleteProvider(row.id))
 * ```
 */
export function useConfirm() {
  /**
   * 通用确认动作。用户取消时静默返回，确认后执行 action 并按需提示成功。
   */
  async function confirm(
    options: ConfirmOptions,
    action: () => Promise<unknown>,
  ): Promise<void> {
    try {
      await ElMessageBox.confirm(options.message, options.title ?? '提示', {
        confirmButtonText: options.confirmText ?? '确定',
        cancelButtonText: options.cancelText ?? '取消',
        type: options.type ?? 'warning',
      })
    } catch {
      // 用户点取消 / 关闭：直接返回，不算错误
      return
    }

    await action()

    if (options.successText) {
      notifySuccess(options.successText)
    }
  }

  /**
   * 删除场景的便捷封装。
   *
   * @param name   被删对象的名称（用于消息中显示）
   * @param action 调用删除接口的函数
   */
  async function confirmDelete(
    name: string,
    action: () => Promise<unknown>,
  ): Promise<void> {
    return confirm(
      {
        title: '确认删除',
        message: `确定删除「${name}」吗？此操作不可恢复。`,
        confirmText: '删除',
        type: 'warning',
        successText: '删除成功',
      },
      action,
    )
  }

  return { confirm, confirmDelete }
}
