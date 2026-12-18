<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { vLoading } from 'element-plus'
import { Download, Pencil, Plus, Search, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import {
  addPost,
  delPost,
  getPost,
  listPost,
  updatePost,
  type SysPost,
} from '@/api/system/post'
import { parseTime, resetForm } from '@/utils/ruoyi'
import { download } from '@/utils/request'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'SystemPost' })

interface PostQuery {
  pageNum: number
  pageSize: number
  postCode?: string
  postName?: string
  status?: string
}

function createDefaultForm(): SysPost {
  return {
    postId: undefined,
    postCode: '',
    postName: '',
    postSort: 0,
    status: '0',
    remark: '',
  }
}

const loading = ref(false)
const showSearch = ref(true)
const ids = ref<number[]>([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const postList = ref<SysPost[]>([])
const open = ref(false)
const title = ref('')
const submitting = ref(false)

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()

const queryParams = reactive<PostQuery>({
  pageNum: 1,
  pageSize: 10,
  postCode: undefined,
  postName: undefined,
  status: undefined,
})

const form = ref<SysPost>(createDefaultForm())

const dict = reactive<{ sys_normal_disable: DictItem[] }>({
  sys_normal_disable: [],
})

const rules: FormRules = {
  postName: [{ required: true, message: '岗位名称不能为空', trigger: 'blur' }],
  postCode: [{ required: true, message: '岗位编码不能为空', trigger: 'blur' }],
  postSort: [{ required: true, message: '岗位顺序不能为空', trigger: 'blur' }],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_normal_disable')
  dict.sys_normal_disable = result.sys_normal_disable.value
}

function getList(): Promise<void> {
  loading.value = true
  return listPost(queryParams)
    .then((response) => {
      postList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/post] 获取岗位列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery(): void {
  queryParams.pageNum = 1
  void getList()
}

function resetQuery(): void {
  resetForm(queryFormRef.value)
  handleQuery()
}

function handleSelectionChange(selection: SysPost[]): void {
  ids.value = selection
    .map((item) => item.postId)
    .filter((id): id is number => typeof id === 'number')
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

function reset(): void {
  form.value = createDefaultForm()
  void nextTick(() => {
    formRef.value?.clearValidate()
  })
}

function handleAdd(): void {
  reset()
  open.value = true
  title.value = '添加岗位'
}

function handleUpdate(row?: SysPost): void {
  reset()
  const postId = row?.postId ?? ids.value
  if (postId === undefined) return
  getPost(postId)
    .then((response) => {
      form.value = { ...createDefaultForm(), ...(response.data ?? {}) }
      open.value = true
      title.value = '修改岗位'
    })
    .catch((error) => {
      console.warn('[system/post] 获取岗位详情失败', error)
    })
}

async function submitForm(): Promise<void> {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    if (form.value.postId !== undefined && form.value.postId !== null) {
      await updatePost(form.value)
      modal.msgSuccess('修改成功')
    } else {
      await addPost(form.value)
      modal.msgSuccess('新增成功')
    }
    open.value = false
    await getList()
  } catch (error) {
    console.warn('[system/post] 保存岗位失败', error)
  } finally {
    submitting.value = false
  }
}

function cancel(): void {
  open.value = false
  reset()
}

function handleDelete(row?: SysPost): void {
  const postIds = row?.postId ?? ids.value
  modal
    .confirm(`是否确认删除岗位编号为"${postIds}"的数据项？`)
    .then(() => delPost(postIds))
    .then(() => {
      void getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

function handleExport(): void {
  download('system/post/export', { ...queryParams }, `post_${new Date().getTime()}.xlsx`)
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[system/post] 加载字典 sys_normal_disable 失败', error)
  })
})
</script>

<template>
  <div class="page-container post-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="岗位管理"
      description="维护系统岗位编码、排序与启停状态。"
    />

    <AppCard class="post-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="68px"
        class="post-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="岗位编码" prop="postCode">
          <el-input
            v-model="queryParams.postCode"
            class="query-field"
            placeholder="请输入岗位编码"
            clearable
          />
        </el-form-item>
        <el-form-item label="岗位名称" prop="postName">
          <el-input
            v-model="queryParams.postName"
            class="query-field"
            placeholder="请输入岗位名称"
            clearable
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select
            v-model="queryParams.status"
            class="query-field query-field--select"
            placeholder="岗位状态"
            clearable
          >
            <el-option
              v-for="item in dict.sys_normal_disable"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <div class="query-form-actions">
            <AppButton variant="primary" size="sm" @click="handleQuery">
              <template #icon><Search :size="14" /></template>
              搜索
            </AppButton>
            <AppButton variant="secondary" size="sm" @click="resetQuery">
              重置
            </AppButton>
          </div>
        </el-form-item>
      </el-form>

      <div class="query-toolbar">
        <div class="query-toolbar__actions">
          <AppButton
            v-hasPermi="['system:post:add']"
            variant="primary"
            size="sm"
            @click="handleAdd"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['system:post:edit']"
            variant="secondary"
            size="sm"
            :disabled="single"
            @click="handleUpdate()"
          >
            <template #icon><Pencil :size="14" /></template>
            修改
          </AppButton>
          <AppButton
            v-hasPermi="['system:post:remove']"
            variant="danger"
            size="sm"
            :disabled="multiple"
            @click="handleDelete()"
          >
            <template #icon><Trash2 :size="14" /></template>
            删除
          </AppButton>
          <AppButton
            v-hasPermi="['system:post:export']"
            variant="outline"
            size="sm"
            @click="handleExport"
          >
            <template #icon><Download :size="14" /></template>
            导出
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="post-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="postList"
        class="post-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="岗位编号" align="center" prop="postId" width="100" />
        <el-table-column
          label="岗位编码"
          align="center"
          prop="postCode"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="岗位名称"
          align="center"
          prop="postName"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="岗位排序" align="center" prop="postSort" width="120" />
        <el-table-column label="状态" align="center" prop="status" width="120">
          <template #default="scope">
            <DictTag :options="dict.sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column
          label="创建时间"
          align="center"
          prop="createTime"
          width="180"
        >
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column
          label="操作"
          align="center"
          width="160"
          class-name="small-padding fixed-width"
        >
          <template #default="scope">
            <el-button
              v-hasPermi="['system:post:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['system:post:remove']"
              link
              type="danger"
              size="small"
              :icon="Trash2"
              @click="handleDelete(scope.row)"
            >
              删除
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
      v-model="open"
      :title="title"
      width="500px"
      append-to-body
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="岗位名称" prop="postName">
          <el-input v-model="form.postName" placeholder="请输入岗位名称" />
        </el-form-item>
        <el-form-item label="岗位编码" prop="postCode">
          <el-input v-model="form.postCode" placeholder="请输入编码名称" />
        </el-form-item>
        <el-form-item label="岗位顺序" prop="postSort">
          <el-input-number
            v-model="form.postSort"
            controls-position="right"
            :min="0"
          />
        </el-form-item>
        <el-form-item label="岗位状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio
              v-for="item in dict.sys_normal_disable"
              :key="item.value"
              :value="item.value"
            >
              {{ item.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            placeholder="请输入内容"
            :rows="3"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" size="sm" :loading="submitting" @click="submitForm">
            确 定
          </AppButton>
          <AppButton variant="secondary" size="sm" :disabled="submitting" @click="cancel">
            取 消
          </AppButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.post-page {
  min-width: 0;
}

.post-query-form {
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

.query-field--select {
  width: 180px;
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

.post-page__table {
  min-width: 0;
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

@media (max-width: 768px) {
  .post-query-form {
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
  .query-field--select {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
