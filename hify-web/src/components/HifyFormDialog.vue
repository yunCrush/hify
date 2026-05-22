<script setup lang="ts">
/**
 * 通用表单弹窗组件。
 *
 * 设计：
 *   - 父组件维护 form (reactive)，通过 :model 传入；
 *   - 父组件用 ref 调 open(data?)：传 data 进入编辑模式，不传为新建；
 *   - 关闭时（取消、关闭图标、ESC）自动恢复 form 到 mount 时的初值快照；
 *   - 提交时先做 el-form 校验，通过后 emit('submit', form, mode)，
 *     父组件在 submit 处理函数里调 API（成功后请关闭：v-model = false）。
 *
 * 类型策略与 HifyTable 一致：
 *   - 组件本身不持泛型，model 类型为 Record<string, any>；
 *   - 父组件维护具体类型（如 Provider）的 reactive 对象，传入时 TS 自动接受（结构兼容）；
 *   - submit 回调中父组件按需 cast：`handleSubmit(form: Record<string, any>) { const provider = form as Provider }`。
 *
 * @example
 * ```vue
 * <HifyFormDialog
 *   ref="dialogRef" v-model="visible"
 *   create-title="新建供应商" edit-title="编辑供应商"
 *   :model="form" :rules="rules"
 *   @submit="handleSubmit"
 * >
 *   <el-form-item label="名称" prop="name">
 *     <el-input v-model="form.name" />
 *   </el-form-item>
 * </HifyFormDialog>
 * ```
 */
import { ref, computed, onMounted } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'

type FormModel = Record<string, any>
type Mode = 'create' | 'edit'

interface Props {
  /** v-model 控制显示隐藏 */
  modelValue: boolean
  /** 新建模式标题（不传则用 title） */
  createTitle?: string
  /** 编辑模式标题（不传则用 title） */
  editTitle?: string
  /** 通用标题（无明确新建/编辑区分时） */
  title?: string
  /** 弹窗宽度 */
  width?: number | string
  /** 表单标签宽度 */
  labelWidth?: number | string
  /** 表单数据对象（reactive） */
  model: FormModel
  /** 表单校验规则 */
  rules?: FormRules
  /** 提交按钮文字 */
  submitText?: string
}

const props = withDefaults(defineProps<Props>(), {
  width: 480,
  labelWidth: '100px',
  submitText: '确定',
  createTitle: '',
  editTitle: '',
  title: '',
  rules: () => ({}),
})

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  /**
   * 提交事件。父组件在处理函数中调 API，成功后请把 v-model 置为 false 关闭弹窗。
   * 校验失败时不会触发此事件。
   */
  submit: [form: FormModel, mode: Mode]
}>()

const formRef = ref<FormInstance>()
const submitting = ref(false)
const mode = ref<Mode>('create')

/** 父组件 form 对象的初始快照，用于关闭时还原 */
let initialSnapshot: FormModel = {}

const dialogTitle = computed(() => {
  if (mode.value === 'edit') return props.editTitle || props.title || '编辑'
  return props.createTitle || props.title || '新建'
})

onMounted(() => {
  // 缓存父组件 form 的初始结构，避免编辑后 resetFields 把初值变成编辑态数据
  initialSnapshot = JSON.parse(JSON.stringify(props.model))
})

/**
 * 打开弹窗。
 * @param data 传入则进入编辑模式，并把 data 浅拷贝合并到 model；不传则进入新建模式
 */
function open(data?: Partial<FormModel>): void {
  // 先恢复到初始快照，再写入编辑数据，避免上一次编辑残留
  Object.assign(props.model, initialSnapshot)
  if (data) {
    mode.value = 'edit'
    Object.assign(props.model, data)
  } else {
    mode.value = 'create'
  }
  formRef.value?.clearValidate()
  emit('update:modelValue', true)
}

function close(): void {
  emit('update:modelValue', false)
}

/** 关闭后清理：恢复 form 初值 + 清校验状态 */
function handleClosed(): void {
  Object.assign(props.model, initialSnapshot)
  formRef.value?.clearValidate()
  submitting.value = false
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    emit('submit', props.model, mode.value)
  } finally {
    /* 关闭由父组件 v-model 控制；submitting 在 closed 钩子里清零 */
  }
}

function handleVisibleUpdate(value: boolean): void {
  emit('update:modelValue', value)
}

defineExpose({ open, close })
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="dialogTitle"
    :width="width"
    :close-on-click-modal="false"
    destroy-on-close
    @update:model-value="handleVisibleUpdate"
    @closed="handleClosed"
  >
    <el-form
      ref="formRef"
      :model="model"
      :rules="rules"
      :label-width="labelWidth"
      @submit.prevent="handleSubmit"
    >
      <slot />
    </el-form>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="handleSubmit">
        {{ submitText }}
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
:deep(.el-dialog) {
  border-radius: var(--radius-lg);
  overflow: hidden;
  box-shadow: var(--shadow-xl);
}

:deep(.el-dialog__header) {
  padding: 18px 20px;
  margin-right: 0;
  border-bottom: 1px solid var(--color-border-subtle);
}

:deep(.el-dialog__title) {
  font-size: 16px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

:deep(.el-dialog__body) {
  padding: 24px 20px;
}

:deep(.el-dialog__footer) {
  padding: 14px 20px;
  border-top: 1px solid var(--color-border-subtle);
}
</style>
