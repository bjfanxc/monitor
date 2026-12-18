<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { vLoading } from 'element-plus'
import { Pencil, Plus, Search, Trash2, UserRound } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import DictTag from '@/components/DictTag/index.vue'
import Editor from '@/components/Editor/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import DetailView from './DetailView.vue'
import ReadUsers from './ReadUsers.vue'
import {
  addNotice,
  delNotice,
  getNotice,
  listNotice,
  updateNotice,
  type SysNotice,
} from '@/api/system/notice'
import { parseTime, resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'
import { useDict, type DictItem } from '@/composables/useDict'

defineOptions({ name: 'SystemNotice' })

interface NoticeQuery {
  pageNum: number
  pageSize: number
  noticeTitle?: string
  createBy?: string
  noticeType?: string
  status?: string
}

function createDefaultForm(): SysNotice {
  return {
    noticeId: undefined,
    noticeTitle: undefined,
    noticeType: undefined,
    noticeContent: undefined,
    status: '0',
  }
}

const loading = ref(false)
const showSearch = ref(true)
const ids = ref<number[]>([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const noticeList = ref<SysNotice[]>([])
const open = ref(false)
const title = ref('')
const submitting = ref(false)

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()
const noticeViewRef = ref<InstanceType<typeof DetailView>>()
const readUsersRef = ref<InstanceType<typeof ReadUsers>>()

const queryParams = reactive<NoticeQuery>({
  pageNum: 1,
  pageSize: 10,
  noticeTitle: undefined,
  createBy: undefined,
  noticeType: undefined,
  status: undefined,
})

const form = ref<SysNotice>(createDefaultForm())

const dict = reactive<{ sys_notice_type: DictItem[]; sys_notice_status: DictItem[] }>({
  sys_notice_type: [],
  sys_notice_status: [],
})

const rules: FormRules = {
  noticeTitle: [{ required: true, message: '公告标题不能为空', trigger: 'blur' }],
  noticeType: [{ required: true, message: '公告类型不能为空', trigger: 'change' }],
}

async function loadDict(): Promise<void> {
  const result = await useDict('sys_notice_status', 'sys_notice_type')
  dict.sys_notice_status = result.sys_notice_status.value
  dict.sys_notice_type = result.sys_notice_type.value
}

function getList(): Promise<void> {
  loading.value = true
  return listNotice(queryParams)
    .then((response) => {
      noticeList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[system/notice] 获取公告列表失败', error)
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

function handleSelectionChange(selection: SysNotice[]): void {
  ids.value = selection
    .map((item) => item.noticeId)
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
  title.value = '添加公告'
}

function handleUpdate(row?: SysNotice): void {
  reset()
  const noticeId = row?.noticeId ?? ids.value
  if (noticeId === undefined) return
  getNotice(noticeId)
    .then((response) => {
      form.value = { ...createDefaultForm(), ...(response.data ?? {}) }
      open.value = true
      title.value = '修改公告'
    })
    .catch((error) => {
      console.warn('[system/notice] 获取公告详情失败', error)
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
    if (form.value.noticeId !== undefined && form.value.noticeId !== null) {
      await updateNotice(form.value)
      modal.msgSuccess('修改成功')
    } else {
      await addNotice(form.value)
      modal.msgSuccess('新增成功')
    }
    open.value = false
    await getList()
  } catch (error) {
    console.warn('[system/notice] 保存公告失败', error)
  } finally {
    submitting.value = false
  }
}

function cancel(): void {
  open.value = false
  reset()
}

function handleViewData(row: SysNotice): void {
  noticeViewRef.value?.open(row)
}

function handleReadUsers(row: SysNotice): void {
  readUsersRef.value?.open(row)
}

function handleDelete(row?: SysNotice): void {
  const noticeIds = row?.noticeId ?? ids.value
  modal
    .confirm(`是否确认删除公告编号为"${noticeIds}"的数据项？`)
    .then(() => delNotice(noticeIds))
    .then(() => {
      void getList()
      modal.msgSuccess('删除成功')
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

onMounted(() => {
  void getList()
  void loadDict().catch((error) => {
    console.warn('[system/notice] 加载字典 sys_notice_type/sys_notice_status 失败', error)
  })
})
</script>

<template>
  <div class="page-container notice-page">
    <AppPageHeader
      eyebrow="SYSTEM"
      title="通知公告"
      description="发布与维护系统通知公告，点击标题可查看详情与阅读情况。"
    />

    <AppCard class="notice-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="72px"
        class="notice-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="公告标题" prop="noticeTitle">
          <el-input
            v-model="queryParams.noticeTitle"
            class="query-field"
            placeholder="请输入公告标题"
            clearable
          />
        </el-form-item>
        <el-form-item label="操作人员" prop="createBy">
          <el-input
            v-model="queryParams.createBy"
            class="query-field"
            placeholder="请输入操作人员"
            clearable
          />
        </el-form-item>
        <el-form-item label="类型" prop="noticeType">
          <el-select
            v-model="queryParams.noticeType"
            class="query-field query-field--select"
            placeholder="公告类型"
            clearable
          >
            <el-option
              v-for="item in dict.sys_notice_type"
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
            v-hasPermi="['system:notice:add']"
            variant="primary"
            size="sm"
            @click="handleAdd"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['system:notice:edit']"
            variant="secondary"
            size="sm"
            :disabled="single"
            @click="handleUpdate()"
          >
            <template #icon><Pencil :size="14" /></template>
            修改
          </AppButton>
          <AppButton
            v-hasPermi="['system:notice:remove']"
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

    <AppCard class="notice-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="noticeList"
        class="notice-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="序号" align="center" prop="noticeId" width="100" />
        <el-table-column label="公告标题" align="center" :show-overflow-tooltip="true">
          <template #default="scope">
            <a class="link-type notice-title-link" @click="handleViewData(scope.row)">
              {{ scope.row.noticeTitle }}
            </a>
          </template>
        </el-table-column>
        <el-table-column label="公告类型" align="center" prop="noticeType" width="100">
          <template #default="scope">
            <DictTag :options="dict.sys_notice_type" :value="scope.row.noticeType" />
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" prop="status" width="100">
          <template #default="scope">
            <DictTag :options="dict.sys_notice_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="创建者" align="center" prop="createBy" width="100" />
        <el-table-column label="创建时间" align="center" prop="createTime" width="100">
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime, '{y}-{m}-{d}') }}</span>
          </template>
        </el-table-column>
        <el-table-column
          label="操作"
          align="center"
          width="240"
          class-name="small-padding fixed-width"
        >
          <template #default="scope">
            <el-button
              v-hasPermi="['system:notice:list']"
              link
              type="primary"
              size="small"
              :icon="UserRound"
              @click="handleReadUsers(scope.row)"
            >
              阅读用户
            </el-button>
            <el-button
              v-hasPermi="['system:notice:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['system:notice:remove']"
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
      width="780px"
      append-to-body
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="公告标题" prop="noticeTitle">
              <el-input v-model="form.noticeTitle" placeholder="请输入公告标题" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="公告类型" prop="noticeType">
              <el-select v-model="form.noticeType" placeholder="请选择公告类型">
                <el-option
                  v-for="item in dict.sys_notice_type"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio
                  v-for="item in dict.sys_notice_status"
                  :key="item.value"
                  :value="item.value"
                >
                  {{ item.label }}
                </el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="内容">
              <Editor v-model="form.noticeContent" :min-height="192" />
            </el-form-item>
          </el-col>
        </el-row>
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

    <DetailView ref="noticeViewRef" />
    <ReadUsers ref="readUsersRef" />
  </div>
</template>

<style scoped lang="scss">
.notice-page {
  min-width: 0;
}

.notice-query-form {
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

.notice-page__table {
  min-width: 0;
}

.notice-title-link {
  cursor: pointer;
  color: var(--color-primary);
}

.notice-title-link:hover {
  text-decoration: underline;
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
  .notice-query-form {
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
