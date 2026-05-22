<script setup lang="ts">
import { ref, reactive } from 'vue'
import HifyTable, {
  type HifyTableColumn,
} from '@/components/HifyTable.vue'
import HifyFormDialog from '@/components/HifyFormDialog.vue'
import { useConfirm } from '@/composables/useConfirm'
import { notifySuccess, notifyError } from '@/utils/notify'
import { ElMessage } from 'element-plus'
import type { FormRules } from 'element-plus'
import {
  createProvider,
  deleteProvider,
  getProviderDetail,
  getProviderList,
  testConnection,
  updateProvider,
  type AuthTypeCode,
  type HealthStatus,
  type ModelConfig,
  type Provider,
  type ProviderTypeCode,
  type ProviderUpsertReq,
} from '@/api/provider'

/* ──────────────────────────────────────────────
 *  类型与常量
 * ────────────────────────────────────────────── */

const TYPE_LABELS: Record<ProviderTypeCode, string> = {
  openai: 'OpenAI',
  openai_compatible: 'OpenAI 兼容',
  anthropic: 'Anthropic',
  gemini: 'Gemini',
  ollama: 'Ollama',
}

const TYPE_OPTIONS: { value: ProviderTypeCode; label: string }[] = [
  { value: 'openai', label: 'OpenAI' },
  { value: 'openai_compatible', label: 'OpenAI 兼容（DeepSeek/Qwen 等）' },
  { value: 'anthropic', label: 'Anthropic Claude' },
  { value: 'gemini', label: 'Google Gemini' },
  { value: 'ollama', label: 'Ollama 本地' },
]

/** 表单视图，单字段 apiKey 提交时映射到 authConfig；authType 由 providerType 推导 */
interface ProviderFormState {
  id: number
  code: string
  name: string
  providerType: ProviderTypeCode
  baseUrl: string
  apiKey: string
  remark: string
  enabled: boolean
}

/** providerType → authType 的默认映射（与后端 ProviderTypeRegistry 思路一致） */
function defaultAuthType(t: ProviderTypeCode): AuthTypeCode {
  switch (t) {
    case 'ollama':
      return 'NONE'
    case 'anthropic':
      return 'API_KEY_HEADER'
    case 'gemini':
      return 'QUERY_PARAM'
    default:
      return 'BEARER_TOKEN'
  }
}

/** 表单 → 后端入参 */
function toUpsertReq(f: ProviderFormState): ProviderUpsertReq {
  const authType = defaultAuthType(f.providerType)
  return {
    code: f.code,
    name: f.name,
    providerType: f.providerType,
    baseUrl: f.baseUrl,
    authType,
    authConfig: authType === 'NONE' ? {} : { apiKey: f.apiKey },
    extraConfig: f.providerType === 'anthropic' ? { 'anthropic-version': '2023-06-01' } : {},
    enabled: f.enabled ? 1 : 0,
    sortOrder: 0,
    remark: f.remark,
  }
}

/* ──────────────────────────────────────────────
 *  健康状态展示映射
 * ────────────────────────────────────────────── */

const HEALTH_LABELS: Record<HealthStatus, string> = {
  UP: 'UP',
  DOWN: 'DOWN',
  DEGRADED: 'DEGRADED',
  UNKNOWN: 'UNKNOWN',
}

function healthTagType(status: HealthStatus): 'success' | 'danger' | 'warning' | 'info' {
  switch (status) {
    case 'UP':
      return 'success'
    case 'DOWN':
      return 'danger'
    case 'DEGRADED':
      return 'warning'
    case 'UNKNOWN':
    default:
      return 'info'
  }
}

/* ──────────────────────────────────────────────
 *  表格 + 弹窗状态
 * ────────────────────────────────────────────── */

const tableRef = ref<InstanceType<typeof HifyTable>>()
const dialogRef = ref<InstanceType<typeof HifyFormDialog>>()
const dialogVisible = ref(false)
const testing = ref<Record<number, boolean>>({})

const form = reactive<ProviderFormState>({
  id: 0,
  code: '',
  name: '',
  providerType: 'openai_compatible',
  baseUrl: '',
  apiKey: '',
  remark: '',
  enabled: true,
})

const rules: FormRules = {
  code: [
    { required: true, message: '请输入编码（slug）', trigger: 'blur' },
    { max: 64, message: '编码不超过 64 字符', trigger: 'blur' },
  ],
  name: [
    { required: true, message: '请输入名称', trigger: 'blur' },
    { max: 128, message: '名称不超过 128 字符', trigger: 'blur' },
  ],
  providerType: [{ required: true, message: '请选择类型', trigger: 'change' }],
  baseUrl: [
    { required: true, message: '请输入 Base URL', trigger: 'blur' },
    { type: 'url', message: 'URL 格式错误', trigger: 'blur' },
  ],
  remark: [{ max: 512, message: '备注不超过 512 字符', trigger: 'blur' }],
}

const columns: HifyTableColumn[] = [
  { label: '名称', prop: 'name', minWidth: 180 },
  { label: '编码', prop: 'code', width: 160 },
  { label: '类型', slot: 'type', width: 160 },
  { label: '健康状态', slot: 'health', width: 160 },
  { label: '模型数', slot: 'modelCount', width: 110, align: 'center' },
  { label: 'Base URL', prop: 'baseUrl', minWidth: 220 },
  { label: '状态', slot: 'enabled', width: 90 },
  { label: '操作', slot: 'actions', width: 220, align: 'right' },
]

/* ──────────────────────────────────────────────
 *  模型列表懒加载缓存（用于"模型数"列的 popover）
 * ────────────────────────────────────────────── */

const modelsCache = ref<Record<number, ModelConfig[]>>({})
const modelsLoading = ref<Record<number, boolean>>({})

async function ensureModelsLoaded(providerId: number): Promise<void> {
  if (modelsCache.value[providerId] || modelsLoading.value[providerId]) return
  modelsLoading.value[providerId] = true
  try {
    const detail = await getProviderDetail(providerId)
    modelsCache.value[providerId] = detail.models.filter((m) => m.enabled === 1)
  } catch {
    /* 错误已被 request 拦截器弹窗，缓存保持 undefined 下次可重试 */
  } finally {
    modelsLoading.value[providerId] = false
  }
}

/* ──────────────────────────────────────────────
 *  事件处理
 * ────────────────────────────────────────────── */

function getTypeLabel(row: Record<string, any>): string {
  return TYPE_LABELS[row.providerType as ProviderTypeCode] ?? row.providerType
}

function onCreate(): void {
  dialogRef.value?.open()
}

/**
 * 编辑：列表行没有 authConfig，先拉详情才能回填 apiKey；
 * 详情接口已被 Spring Cache 兜住，30 分钟内重复点不额外查库。
 */
async function onEdit(row: Record<string, any>): Promise<void> {
  const provider = row as Provider
  try {
    const detail = await getProviderDetail(provider.id)
    const apiKey = (detail.authConfig?.['apiKey'] as string) ?? ''
    dialogRef.value?.open({
      id: detail.id,
      code: detail.code,
      name: detail.name,
      providerType: detail.providerType,
      baseUrl: detail.baseUrl,
      apiKey,
      remark: detail.remark,
      enabled: detail.enabled === 1,
    })
  } catch {
    /* 已弹窗 */
  }
}

const { confirmDelete } = useConfirm()

function onDelete(row: Record<string, any>): void {
  const provider = row as Provider
  void confirmDelete(provider.name, async () => {
    await deleteProvider(provider.id)
    notifySuccess('删除成功')
    await tableRef.value?.refresh()
  })
}

async function onTestConnection(row: Record<string, any>): Promise<void> {
  const provider = row as Provider
  testing.value[provider.id] = true
  try {
    const result = await testConnection(provider.id)
    if (result.success) {
      ElMessage.success(
        `✓ 连接成功：${result.modelCount} 个模型，${result.latencyMs}ms`,
      )
    } else {
      notifyError(`✗ 连接失败：${result.errorMessage}`)
    }
    // 刷新列表把最新的 healthStatus / latency 拉回来
    await tableRef.value?.refresh()
  } catch {
    /* 已弹窗 */
  } finally {
    testing.value[provider.id] = false
  }
}

async function handleSubmit(
  formData: Record<string, any>,
  mode: 'create' | 'edit',
): Promise<void> {
  const f = formData as ProviderFormState
  const req = toUpsertReq(f)
  try {
    if (mode === 'create') {
      await createProvider(req)
      notifySuccess('创建成功')
    } else {
      await updateProvider(f.id, req)
      notifySuccess('更新成功')
    }
    dialogVisible.value = false
    // 提交后失效旧的模型清单缓存（可能改了模型 / 启用状态）
    if (mode === 'edit') delete modelsCache.value[f.id]
    await tableRef.value?.refresh()
  } catch {
    /* 错误已弹窗，保持弹窗开启便于修改 */
  }
}
</script>

<template>
  <div class="page">
    <!-- 标题区 -->
    <div class="page-header">
      <div>
        <h2 class="page-title">模型提供商管理</h2>
        <p class="page-desc">
          管理 LLM 供应商的接入配置，所有 Agent / Chatbot 通过这里配置的供应商调用模型
        </p>
      </div>
      <el-button type="primary" @click="onCreate">+ 新增提供商</el-button>
    </div>

    <!-- 列表 -->
    <HifyTable ref="tableRef" :columns="columns" :api="getProviderList">
      <template #type="{ row }">
        <el-tag size="small">{{ getTypeLabel(row) }}</el-tag>
      </template>

      <template #health="{ row }">
        <div class="health-cell">
          <el-tag
            :type="healthTagType(row.healthStatus)"
            size="small"
            effect="light"
          >
            {{ HEALTH_LABELS[row.healthStatus as HealthStatus] }}
          </el-tag>
          <span
            v-if="row.healthStatus !== 'UNKNOWN' && row.healthLatencyMs > 0"
            class="health-latency"
          >
            {{ row.healthLatencyMs }}ms
          </span>
        </div>
      </template>

      <template #modelCount="{ row }">
        <el-popover
          placement="bottom"
          :width="320"
          trigger="click"
          @before-enter="ensureModelsLoaded(row.id)"
        >
          <template #reference>
            <el-button text type="primary" size="small" class="model-count-btn">
              {{ row.modelCount }}
            </el-button>
          </template>
          <div v-if="modelsLoading[row.id]" class="model-popover-state">
            加载中…
          </div>
          <div
            v-else-if="!modelsCache[row.id] || modelsCache[row.id].length === 0"
            class="model-popover-state"
          >
            暂无启用中的模型
          </div>
          <div v-else class="model-popover-list">
            <div
              v-for="m in modelsCache[row.id]"
              :key="m.id"
              class="model-popover-item"
            >
              <span class="model-popover-name">{{ m.name }}</span>
              <span class="model-popover-code">{{ m.code }}</span>
            </div>
          </div>
        </el-popover>
      </template>

      <template #enabled="{ row }">
        <el-tag
          :type="row.enabled === 1 ? 'success' : 'info'"
          size="small"
          effect="light"
        >
          {{ row.enabled === 1 ? '启用' : '禁用' }}
        </el-tag>
      </template>

      <template #actions="{ row }">
        <el-button
          text
          type="primary"
          size="small"
          :loading="testing[row.id]"
          @click="onTestConnection(row)"
        >
          测试
        </el-button>
        <el-button text type="primary" size="small" @click="onEdit(row)">
          编辑
        </el-button>
        <el-button text type="danger" size="small" @click="onDelete(row)">
          删除
        </el-button>
      </template>
    </HifyTable>

    <!-- 表单弹窗 -->
    <HifyFormDialog
      ref="dialogRef"
      v-model="dialogVisible"
      create-title="新增提供商"
      edit-title="编辑提供商"
      :model="form"
      :rules="rules"
      :width="560"
      @submit="handleSubmit"
    >
      <el-form-item label="名称" prop="name">
        <el-input v-model="form.name" placeholder="如：DeepSeek 生产" />
      </el-form-item>
      <el-form-item label="编码" prop="code">
        <el-input v-model="form.code" placeholder="slug，如 deepseek-prod" />
      </el-form-item>
      <el-form-item label="类型" prop="providerType">
        <el-select v-model="form.providerType" placeholder="请选择" style="width: 100%">
          <el-option
            v-for="opt in TYPE_OPTIONS"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="Base URL" prop="baseUrl">
        <el-input v-model="form.baseUrl" placeholder="https://api.deepseek.com" />
      </el-form-item>
      <el-form-item
        v-if="form.providerType !== 'ollama'"
        label="API Key"
        prop="apiKey"
      >
        <el-input v-model="form.apiKey" placeholder="sk-..." show-password />
      </el-form-item>
      <el-form-item label="备注" prop="remark">
        <el-input
          v-model="form.remark"
          type="textarea"
          :rows="2"
          placeholder="可选，用途说明"
        />
      </el-form-item>
      <el-form-item label="启用">
        <el-switch v-model="form.enabled" />
      </el-form-item>
    </HifyFormDialog>
  </div>
</template>

<style scoped>
.page {
  padding: 32px;
  max-width: 1400px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  margin-bottom: 20px;
}

.page-title {
  font-size: 24px;
  font-weight: 700;
  color: var(--color-text-primary);
  letter-spacing: -0.02em;
}

.page-desc {
  margin-top: 4px;
  font-size: 13.5px;
  color: var(--color-text-secondary);
  max-width: 720px;
}

.health-cell {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.health-latency {
  font-size: 12px;
  color: var(--color-text-secondary);
  font-variant-numeric: tabular-nums;
}

.model-count-btn {
  font-variant-numeric: tabular-nums;
  font-weight: 600;
}

.model-popover-state {
  padding: 8px 4px;
  font-size: 13px;
  color: var(--color-text-secondary);
  text-align: center;
}

.model-popover-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-height: 280px;
  overflow-y: auto;
}

.model-popover-item {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  padding: 6px 8px;
  border-radius: var(--radius-sm);
  font-size: 13px;
}

.model-popover-item:hover {
  background: var(--color-bg-hover);
}

.model-popover-name {
  font-weight: 500;
}

.model-popover-code {
  font-size: 12px;
  color: var(--color-text-secondary);
  font-family: var(--font-mono, monospace);
}
</style>
