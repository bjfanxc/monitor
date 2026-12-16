<script setup lang="ts">
import { nextTick, onActivated, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { FormInstance, TableInstance } from 'element-plus'
import { vLoading } from 'element-plus'
import { Copy, Download, Eye, Pencil, Plus, RefreshCw, Search, Trash2, Upload } from 'lucide-vue-next'
import hljs from 'highlight.js/lib/core'
import java from 'highlight.js/lib/languages/java'
import xml from 'highlight.js/lib/languages/xml'
import javascript from 'highlight.js/lib/languages/javascript'
import typescript from 'highlight.js/lib/languages/typescript'
import sql from 'highlight.js/lib/languages/sql'
import 'highlight.js/styles/github.css'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import ImportTable from './importTable.vue'
import CreateTable from './createTable.vue'
import {
  delTable,
  genCode,
  listTable,
  previewTable,
  synchDb,
  type GenTable,
  type GenTableQuery,
} from '@/api/tool/gen'
import { addDateRange, resetForm } from '@/utils/ruoyi'
import download from '@/utils/download'
import modal from '@/utils/modal'
import tab from '@/utils/tab'

defineOptions({ name: 'Gen' })

hljs.registerLanguage('java', java)
hljs.registerLanguage('xml', xml)
hljs.registerLanguage('html', xml)
hljs.registerLanguage('vue', xml)
hljs.registerLanguage('javascript', javascript)
hljs.registerLanguage('typescript', typescript)
hljs.registerLanguage('sql', sql)

interface GenQuery extends GenTableQuery {
  pageNum: number
  pageSize: number
}

interface SortChangePayload {
  prop: string | null
  order: string | null
}

interface PreviewState {
  open: boolean
  title: string
  activeName: string
  data: Record<string, string>
}

const defaultSort = { prop: 'createTime', order: 'descending' } as const

const route = useRoute()

const loading = ref(true)
const uniqueId = ref('')
const ids = ref<number[]>([])
const tableNames = ref<string[]>([])
const single = ref(true)
const multiple = ref(true)
const showSearch = ref(true)
const total = ref(0)
const tableList = ref<GenTable[]>([])
const dateRange = ref<string[]>([])

const queryFormRef = ref<FormInstance>()
const tableRef = ref<TableInstance>()
const importRef = ref<InstanceType<typeof ImportTable>>()
const createRef = ref<InstanceType<typeof CreateTable>>()

const queryParams = reactive<GenQuery>({
  pageNum: 1,
  pageSize: 10,
  tableName: undefined,
  tableComment: undefined,
  orderByColumn: defaultSort.prop,
  isAsc: defaultSort.order,
})

const preview = reactive<PreviewState>({
  open: false,
  title: '代码预览',
  activeName: 'domain.java',
  data: {},
})

function getList(): void {
  loading.value = true
  listTable(addDateRange(queryParams, dateRange.value))
    .then((response) => {
      tableList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[tool/gen] 查询生成表数据失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery(): void {
  queryParams.pageNum = 1
  getList()
}

function handleGenTable(row?: GenTable): void {
  const names: string | string[] = row?.tableName || tableNames.value
  if (names === '' || (Array.isArray(names) && names.length === 0)) {
    modal.msgError('请选择要生成的数据')
    return
  }
  if (row?.genType === '1' && row.tableName) {
    genCode(row.tableName)
      .then(() => {
        modal.msgSuccess('成功生成到自定义路径：' + row.genPath)
      })
      .catch((error) => {
        console.warn('[tool/gen] 生成代码失败', error)
      })
  } else {
    const zipName = Array.isArray(names) ? 'ruoyi.zip' : names + '.zip'
    void download.zip('/tool/gen/batchGenCode?tables=' + names, zipName)
  }
}

function handleSynchDb(row: GenTable): void {
  const tableName = row.tableName ?? ''
  modal
    .confirm('确认要强制同步"' + tableName + '"表结构吗？')
    .then(() => synchDb(tableName))
    .then(() => {
      modal.msgSuccess('同步成功')
    })
    .catch(() => {
      // 取消同步或接口异常（接口异常已由请求拦截器提示）
    })
}

function openImportTable(): void {
  importRef.value?.show()
}

function openCreateTable(): void {
  createRef.value?.show()
}

function handleSortChange({ prop, order }: SortChangePayload): void {
  if ((queryParams.orderByColumn ?? null) === prop && queryParams.isAsc === (order ?? undefined)) {
    return
  }
  queryParams.orderByColumn = prop ?? undefined
  queryParams.isAsc = order ?? undefined
  getList()
}

function resetQuery(): void {
  dateRange.value = []
  resetForm(queryFormRef.value)
  queryParams.params = undefined
  queryParams.pageNum = 1
  queryParams.orderByColumn = defaultSort.prop
  queryParams.isAsc = defaultSort.order
  tableRef.value?.sort(defaultSort.prop, defaultSort.order)
  getList()
}

function handlePreview(row: GenTable): void {
  if (row.tableId === undefined) {
    return
  }
  previewTable(row.tableId)
    .then((response) => {
      preview.data = response.data ?? {}
      preview.open = true
      preview.activeName = 'domain.java'
    })
    .catch((error) => {
      console.warn('[tool/gen] 预览生成代码失败', error)
    })
}

function getTabName(key: string): string {
  const start = key.lastIndexOf('/') + 1
  const end = key.indexOf('.vm')
  return end > start ? key.substring(start, end) : key.substring(start)
}

function escapeHtml(value: string): string {
  return value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function highlightedCode(code: string, key: string): string {
  const vmName = getTabName(key)
  const dotIndex = vmName.indexOf('.')
  const rawLanguage = dotIndex >= 0 ? vmName.substring(dotIndex + 1) : ''
  const language = rawLanguage === 'js' ? 'javascript' : rawLanguage === 'ts' ? 'typescript' : rawLanguage
  if (language && hljs.getLanguage(language)) {
    try {
      // highlight.js v11 API：旧版 highlight(language, code, ignoreIllegals) 已变更
      const result = hljs.highlight(code || '', { language, ignoreIllegals: true })
      return result.value || '&nbsp;'
    } catch (error) {
      console.warn('[tool/gen] 代码高亮失败', error)
    }
  }
  return escapeHtml(code || '') || '&nbsp;'
}

function fallbackCopyText(value: string): boolean {
  const textarea = document.createElement('textarea')
  textarea.value = value
  textarea.setAttribute('readonly', '')
  textarea.style.position = 'fixed'
  textarea.style.top = '0'
  textarea.style.left = '-9999px'
  textarea.style.opacity = '0'
  document.body.appendChild(textarea)
  textarea.select()
  let copied = false
  try {
    copied = document.execCommand('copy')
  } catch (error) {
    console.warn('[tool/gen] 降级复制失败', error)
  }
  document.body.removeChild(textarea)
  return copied
}

async function copyCode(value: string): Promise<void> {
  let copied = false
  if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
    try {
      await navigator.clipboard.writeText(value)
      copied = true
    } catch (error) {
      console.warn('[tool/gen] clipboard API 复制失败，尝试降级方案', error)
    }
  }
  if (!copied) {
    copied = fallbackCopyText(value)
  }
  if (copied) {
    modal.msgSuccess('复制成功')
  } else {
    modal.msgError('复制失败，请手动选择代码复制')
  }
}

function handleSelectionChange(selection: GenTable[]): void {
  ids.value = selection
    .map((item) => item.tableId)
    .filter((id): id is number => typeof id === 'number')
  tableNames.value = selection
    .map((item) => item.tableName)
    .filter((name): name is string => typeof name === 'string')
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

function handleEditTable(row?: GenTable): void {
  const tableId = row?.tableId ?? ids.value[0]
  const tableName = row?.tableName ?? tableNames.value[0] ?? ''
  if (tableId === undefined) {
    return
  }
  const params = { pageNum: queryParams.pageNum }
  void tab.openPage('修改[' + tableName + ']生成配置', '/tool/gen-edit/index/' + tableId, params)
}

function handleDelete(row?: GenTable): void {
  const tableIds = row?.tableId ?? ids.value
  if (Array.isArray(tableIds) && tableIds.length === 0) {
    return
  }
  modal
    .confirm('是否确认删除表编号为"' + tableIds + '"的数据项？')
    .then(() => delTable(tableIds))
    .then(() => {
      getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function queryString(value: string | null | (string | null)[] | undefined): string {
  if (Array.isArray(value)) {
    return value[0] ?? ''
  }
  return value ?? ''
}

onMounted(() => {
  void nextTick(() => {
    getList()
  })
})

onActivated(() => {
  const time = queryString(route.query.t)
  if (time && time !== uniqueId.value) {
    uniqueId.value = time
    const pageNum = Number(queryString(route.query.pageNum))
    if (Number.isFinite(pageNum) && pageNum > 0) {
      queryParams.pageNum = pageNum
    }
    getList()
  }
})
</script>

<template>
  <div class="page-container gen-page">
    <AppPageHeader
      eyebrow="TOOL"
      title="代码生成"
      description="导入数据库表结构并配置字段信息，预览或生成前后端代码。"
    />

    <AppCard class="gen-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="72px"
        class="gen-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="表名称" prop="tableName">
          <el-input
            v-model="queryParams.tableName"
            class="query-field"
            placeholder="请输入表名称"
            clearable
          />
        </el-form-item>
        <el-form-item label="表描述" prop="tableComment">
          <el-input
            v-model="queryParams.tableComment"
            class="query-field"
            placeholder="请输入表描述"
            clearable
          />
        </el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker
            v-model="dateRange"
            class="query-field query-field--date"
            value-format="YYYY-MM-DD"
            type="daterange"
            range-separator="-"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
          />
        </el-form-item>
        <el-form-item>
          <div class="query-form-actions">
            <AppButton variant="primary" size="sm" @click="handleQuery">
              <template #icon><Search :size="14" /></template>
              搜索
            </AppButton>
            <AppButton variant="secondary" size="sm" @click="resetQuery">重置</AppButton>
          </div>
        </el-form-item>
      </el-form>

      <div class="query-toolbar">
        <div class="query-toolbar__actions">
          <AppButton
            v-hasPermi="['tool:gen:code']"
            variant="primary"
            size="sm"
            :disabled="multiple"
            @click="handleGenTable()"
          >
            <template #icon><Download :size="14" /></template>
            生成
          </AppButton>
          <AppButton
            v-hasRole="['admin']"
            variant="outline"
            size="sm"
            @click="openCreateTable"
          >
            <template #icon><Plus :size="14" /></template>
            创建
          </AppButton>
          <AppButton
            v-hasPermi="['tool:gen:import']"
            variant="outline"
            size="sm"
            @click="openImportTable"
          >
            <template #icon><Upload :size="14" /></template>
            导入
          </AppButton>
          <AppButton
            v-hasPermi="['tool:gen:edit']"
            variant="secondary"
            size="sm"
            :disabled="single"
            @click="handleEditTable()"
          >
            <template #icon><Pencil :size="14" /></template>
            修改
          </AppButton>
          <AppButton
            v-hasPermi="['tool:gen:remove']"
            variant="danger"
            size="sm"
            :disabled="multiple"
            @click="handleDelete()"
          >
            <template #icon><Trash2 :size="14" /></template>
            删除
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="gen-page__table" padding="sm">
      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="tableList"
        :default-sort="defaultSort"
        @selection-change="handleSelectionChange"
        @sort-change="handleSortChange"
      >
        <el-table-column type="selection" align="center" width="55" />
        <el-table-column label="序号" width="60" align="center">
          <template #default="scope">
            <span>
              {{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}
            </span>
          </template>
        </el-table-column>
        <el-table-column
          label="表名称"
          align="center"
          prop="tableName"
          :show-overflow-tooltip="true"
          width="140"
        />
        <el-table-column
          label="表描述"
          align="center"
          prop="tableComment"
          :show-overflow-tooltip="true"
          width="140"
        />
        <el-table-column
          label="实体"
          align="center"
          prop="className"
          :show-overflow-tooltip="true"
          width="140"
        />
        <el-table-column
          label="创建时间"
          align="center"
          prop="createTime"
          sortable="custom"
          :sort-orders="['descending', 'ascending']"
          width="160"
        />
        <el-table-column
          label="更新时间"
          align="center"
          prop="updateTime"
          sortable="custom"
          :sort-orders="['descending', 'ascending']"
          width="160"
        />
        <el-table-column label="操作" align="center" class-name="small-padding fixed-width">
          <template #default="scope">
            <el-button
              v-hasPermi="['tool:gen:preview']"
              link
              type="primary"
              size="small"
              :icon="Eye"
              @click="handlePreview(scope.row)"
            >
              预览
            </el-button>
            <el-button
              v-hasPermi="['tool:gen:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleEditTable(scope.row)"
            >
              编辑
            </el-button>
            <el-button
              v-hasPermi="['tool:gen:remove']"
              link
              type="danger"
              size="small"
              :icon="Trash2"
              @click="handleDelete(scope.row)"
            >
              删除
            </el-button>
            <el-button
              v-hasPermi="['tool:gen:edit']"
              link
              type="primary"
              size="small"
              :icon="RefreshCw"
              @click="handleSynchDb(scope.row)"
            >
              同步
            </el-button>
            <el-button
              v-hasPermi="['tool:gen:code']"
              link
              type="primary"
              size="small"
              :icon="Download"
              @click="handleGenTable(scope.row)"
            >
              生成代码
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pagination">
        <Pagination
          v-show="total > 0"
          v-model:page="queryParams.pageNum"
          v-model:limit="queryParams.pageSize"
          :total="total"
          @pagination="getList"
        />
      </div>
    </AppCard>

    <el-dialog
      v-model="preview.open"
      :title="preview.title"
      width="80%"
      top="5vh"
      append-to-body
      class="scrollbar"
    >
      <el-tabs v-model="preview.activeName">
        <el-tab-pane
          v-for="(value, key) in preview.data"
          :key="key"
          :label="getTabName(String(key))"
          :name="getTabName(String(key))"
        >
          <div class="preview-copy">
            <AppButton variant="ghost" size="sm" @click="copyCode(value)">
              <template #icon><Copy :size="14" /></template>
              复制
            </AppButton>
          </div>
          <pre class="preview-code"><code class="hljs" v-html="highlightedCode(value, String(key))"></code></pre>
        </el-tab-pane>
      </el-tabs>
    </el-dialog>

    <ImportTable ref="importRef" @ok="handleQuery" />
    <CreateTable ref="createRef" @ok="handleQuery" />
  </div>
</template>

<style scoped lang="scss">
.gen-page {
  min-width: 0;
}

.gen-query-form {
  display: flex;
  flex-wrap: wrap;
  gap: 12px var(--spacing-gap);
  align-items: center;
  width: 100%;

  :deep(.el-form-item) {
    margin-right: 0;
    margin-bottom: 0;
  }

  :deep(.el-form-item__label) {
    color: var(--color-text-secondary);
  }
}

.query-field {
  width: 200px;
}

.query-field--date {
  width: 240px;
}

.query-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.query-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  padding-top: 14px;
  margin-top: 14px;
  border-top: 1px solid var(--color-border-subtle);
}

.query-toolbar__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.preview-copy {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 8px;
}

.preview-code {
  margin: 0;
  max-height: 65vh;
  overflow: auto;
  padding: 16px;
  border-radius: 8px;
  font-size: 13px;
  line-height: 1.6;

  code {
    font-family: Consolas, Monaco, 'Courier New', monospace;
    white-space: pre;
  }
}

@media (max-width: 768px) {
  .gen-query-form {
    gap: 10px;

    :deep(.el-form-item) {
      width: 100%;
    }

    :deep(.el-form-item__content) {
      flex: 1;
      min-width: 0;
    }
  }

  .query-field,
  .query-field--date {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
