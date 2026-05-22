<script setup lang="ts">
/**
 * 通用列表页表格组件。
 *
 * 职责：
 *   - 内部管理 loading / 分页 / 数据请求；
 *   - 列定义通过 columns 数组传入，自定义渲染走具名插槽；
 *   - api 必须返回 PageData 结构（含 list/total/page/size），即使非分页也用此结构；
 *   - 暴露 refresh() / reload() 方法，外部（搜索、删除后等场景）调用即可重新拉取。
 *
 * 类型策略：
 *   - 组件本身不持有泛型 T —— 实际类型由父组件传入的 `api: (q) => Promise<PageData<MyRow>>` 携带；
 *   - slot 中 row 类型为 `Record<string, any>`，父组件用 `as MyRow` 显式断言（运行时无开销）。
 *   - 这样既保留了类型清晰度，又规避了 vue-tsc 在 generic SFC 中对 T 可见性的反复 bug。
 *
 * @example
 * ```vue
 * <HifyTable :columns="columns" :api="getProviders" :params="{ keyword }">
 *   <template #status="{ row }">
 *     <el-tag>{{ (row as Provider).enabled ? '启用' : '停用' }}</el-tag>
 *   </template>
 * </HifyTable>
 * ```
 */
import { ref, shallowRef, watch, onMounted } from 'vue'

/** 表格列配置 */
export interface HifyTableColumn {
  /** 表头标签 */
  label: string
  /** 数据字段名（用 slot 时可省略） */
  prop?: string
  /** 列宽，定值列 */
  width?: number | string
  /** 列宽，弹性列 */
  minWidth?: number | string
  /** 对齐 */
  align?: 'left' | 'center' | 'right'
  /** 固定列 */
  fixed?: boolean | 'left' | 'right'
  /** 自定义渲染插槽名；插槽参数为 { row, index } */
  slot?: string
}

/** 与后端 PageResult 对齐的分页数据结构 */
export interface PageData<R> {
  list: R[]
  total: number
  page: number
  size: number
}

/** API 入参，HifyTable 自动注入 page/pageSize，业务通过 params 追加查询条件 */
export interface PageQuery {
  page: number
  pageSize: number
  [key: string]: unknown
}

type Row = Record<string, any>

interface Props {
  /** 列配置 */
  columns: HifyTableColumn[]
  /** 数据接口（必须返回 PageData 结构） */
  api: (query: PageQuery) => Promise<PageData<Row>>
  /** 是否启用分页（默认启用） */
  pageable?: boolean
  /** 默认页大小（默认 20） */
  defaultPageSize?: number
  /** 业务额外查询参数；该对象变化时自动重置 page=1 并刷新 */
  params?: Record<string, unknown>
  /** 表格行斑马纹 */
  stripe?: boolean
}

const props = withDefaults(defineProps<Props>(), {
  pageable: true,
  defaultPageSize: 20,
  stripe: true,
  params: () => ({}),
})

const tableData = shallowRef<Row[]>([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(props.defaultPageSize)
const loading = ref(false)

async function fetchData() {
  loading.value = true
  try {
    const query: PageQuery = {
      page: currentPage.value,
      pageSize: pageSize.value,
      ...props.params,
    }
    const result = await props.api(query)
    tableData.value = result.list ?? []
    total.value = result.total ?? 0
  } finally {
    loading.value = false
  }
}

/** 刷新当前页 */
function refresh(): Promise<void> {
  return fetchData()
}

/** 重置到第一页并刷新 */
function reload(): Promise<void> {
  currentPage.value = 1
  return fetchData()
}

/* 分页变化时拉取 */
watch([currentPage, pageSize], fetchData)

/* 业务参数变化时重置到第一页 */
watch(
  () => props.params,
  () => {
    if (currentPage.value === 1) {
      void fetchData()
    } else {
      currentPage.value = 1 // 触发上方 watch
    }
  },
  { deep: true },
)

onMounted(fetchData)

function onPageChange(v: number) {
  currentPage.value = v
}
function onSizeChange(v: number) {
  pageSize.value = v
}

defineExpose({ refresh, reload })
</script>

<template>
  <div class="hify-table">
    <!-- 工具栏插槽：搜索框 / 操作按钮 -->
    <div v-if="$slots.toolbar" class="hify-table-toolbar">
      <slot name="toolbar" />
    </div>

    <el-table
      v-loading="loading"
      :data="tableData"
      :stripe="stripe"
      class="hify-table-body"
    >
      <el-table-column
        v-for="col in columns"
        :key="col.prop || col.label"
        :prop="col.prop"
        :label="col.label"
        :width="col.width"
        :min-width="col.minWidth"
        :align="col.align"
        :fixed="col.fixed"
      >
        <template v-if="col.slot" #default="scope">
          <slot :name="col.slot" :row="scope.row" :index="scope.$index" />
        </template>
      </el-table-column>

      <template #empty>
        <el-empty description="暂无数据" :image-size="80" />
      </template>
    </el-table>

    <div v-if="pageable && total > 0" class="hify-table-pagination">
      <el-pagination
        :current-page="currentPage"
        :page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        background
        @update:current-page="onPageChange"
        @update:page-size="onSizeChange"
      />
    </div>
  </div>
</template>

<style scoped>
.hify-table {
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-default);
  border-radius: var(--radius-lg);
  overflow: hidden;
  box-shadow: var(--shadow-xs);
}

.hify-table-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--color-border-subtle);
}

.hify-table-pagination {
  display: flex;
  justify-content: flex-end;
  padding: 14px 20px;
  border-top: 1px solid var(--color-border-subtle);
}

:deep(.el-table) {
  --el-table-row-hover-bg-color: var(--color-bg-hover);
  font-size: 13.5px;
}

:deep(.el-table th.el-table__cell) {
  font-size: 12px;
  text-transform: uppercase;
  letter-spacing: 0.04em;
}
</style>
