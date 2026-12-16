<script setup lang="ts">
import { reactive, ref } from 'vue'
import type { FormInstance, TableInstance } from 'element-plus'
import { RefreshCw, Search } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import Pagination from '@/components/Pagination/index.vue'
import {
  importTable,
  listDbTable,
  type GenTable,
  type GenTableQuery,
} from '@/api/tool/gen'
import { resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'

defineOptions({ name: 'GenImportTable' })

interface DbTableQuery extends GenTableQuery {
  pageNum: number
  pageSize: number
}

const emit = defineEmits<{
  (e: 'ok'): void
}>()

const visible = ref(false)
const tables = ref<string[]>([])
const total = ref(0)
const dbTableList = ref<GenTable[]>([])
const queryFormRef = ref<FormInstance>()
const tableRef = ref<TableInstance>()

const queryParams = reactive<DbTableQuery>({
  pageNum: 1,
  pageSize: 10,
  tableName: undefined,
  tableComment: undefined,
})

function getList(): void {
  listDbTable(queryParams)
    .then((res) => {
      if (res.code === 200) {
        dbTableList.value = res.rows ?? []
        total.value = res.total ?? 0
      }
    })
    .catch((error) => {
      console.warn('[tool/gen] 查询数据库表列表失败', error)
    })
}

function show(): void {
  getList()
  visible.value = true
}

function clickRow(row: GenTable): void {
  tableRef.value?.toggleRowSelection(row, undefined)
}

function handleSelectionChange(selection: GenTable[]): void {
  tables.value = selection
    .map((item) => item.tableName)
    .filter((name): name is string => typeof name === 'string')
}

function handleQuery(): void {
  queryParams.pageNum = 1
  getList()
}

function resetQuery(): void {
  resetForm(queryFormRef.value)
  handleQuery()
}

function handleImportTable(): void {
  const tableNames = tables.value.join(',')
  if (tableNames === '') {
    modal.msgError('请选择要导入的表')
    return
  }
  importTable({ tables: tableNames, tplWebType: 'element-ui' })
    .then((res) => {
      modal.msgSuccess(res.msg || '导入成功')
      if (res.code === 200) {
        visible.value = false
        emit('ok')
      }
    })
    .catch((error) => {
      console.warn('[tool/gen] 导入表失败', error)
    })
}

defineExpose({ show })
</script>

<template>
  <el-dialog v-model="visible" title="导入表" width="800px" top="5vh" append-to-body>
    <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="import-query-form">
      <el-form-item label="表名称" prop="tableName">
        <el-input
          v-model="queryParams.tableName"
          placeholder="请输入表名称"
          clearable
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="表描述" prop="tableComment">
        <el-input
          v-model="queryParams.tableComment"
          placeholder="请输入表描述"
          clearable
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item>
        <div class="query-form-actions">
          <AppButton variant="primary" size="sm" @click="handleQuery">
            <template #icon><Search :size="14" /></template>
            搜索
          </AppButton>
          <AppButton variant="secondary" size="sm" @click="resetQuery">
            <template #icon><RefreshCw :size="14" /></template>
            重置
          </AppButton>
        </div>
      </el-form-item>
    </el-form>

    <el-table
      ref="tableRef"
      :data="dbTableList"
      height="260px"
      @row-click="clickRow"
      @selection-change="handleSelectionChange"
    >
      <el-table-column type="selection" width="55" />
      <el-table-column prop="tableName" label="表名称" :show-overflow-tooltip="true" />
      <el-table-column prop="tableComment" label="表描述" :show-overflow-tooltip="true" />
      <el-table-column prop="createTime" label="创建时间" />
      <el-table-column prop="updateTime" label="更新时间" />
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

    <template #footer>
      <div class="dialog-footer">
        <AppButton variant="primary" size="sm" @click="handleImportTable">确 定</AppButton>
        <AppButton variant="secondary" size="sm" @click="visible = false">取 消</AppButton>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.import-query-form {
  :deep(.el-form-item) {
    margin-bottom: 12px;
  }
}

.query-form-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}
</style>
