/**
 * 统一通知封装。
 *
 * <p>底层用 ElMessage，全站统一 duration / position / 视觉风格，
 * 业务代码避免直接拿原生 ElMessage（防止参数风格各异）。
 */
import { ElMessage } from 'element-plus'

const DURATION_DEFAULT = 2500
const DURATION_ERROR = 3500

/** 成功提示（绿色），2.5s */
export function notifySuccess(message: string): void {
  ElMessage({ type: 'success', message, duration: DURATION_DEFAULT, showClose: false })
}

/** 错误提示（红色），3.5s（错误信息一般需要更长阅读时间） */
export function notifyError(message: string): void {
  ElMessage({ type: 'error', message, duration: DURATION_ERROR, showClose: true })
}

/** 警告提示（橙色），2.5s */
export function notifyWarning(message: string): void {
  ElMessage({ type: 'warning', message, duration: DURATION_DEFAULT, showClose: false })
}
