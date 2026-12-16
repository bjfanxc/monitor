<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { vLoading } from 'element-plus'
import { Pencil, Plus, Search, Trash2 } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import {
  addAlertChannel,
  delAlertChannel,
  discoverTelegramChats,
  getAlertBindingInfo,
  listAlertChannel,
  updateAlertChannel,
  type AlertBindingInfo,
  type AlertChannel,
  type AlertChannelQuery,
  type DiscoveredTelegramChat,
} from '@/api/monitor/alertChannel'
import { parseTime, resetForm } from '@/utils/ruoyi'
import modal from '@/utils/modal'

defineOptions({ name: 'MonitorAlertChannel' })

function createDefaultForm(): AlertChannel {
  return {
    id: undefined,
    accessMode: 'custom',
    name: undefined,
    chatId: undefined,
    botToken: undefined,
    enabled: 1,
    remark: undefined,
  }
}

const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
const single = ref(true)
const ids = ref<number[]>([])
const channelList = ref<AlertChannel[]>([])
const open = ref(false)
const submitting = ref(false)
const discoverLoading = ref(false)
const discoveredChats = ref<DiscoveredTelegramChat[]>([])
const selectedDiscoveredChatId = ref<string | undefined>(undefined)
const lastDiscoveredToken = ref('')
const title = ref('')

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()

const bindingInfo = reactive<Required<Pick<AlertBindingInfo, 'botLink' | 'botUsername' | 'bindKeyword' | 'tokenConfigured'>>>({
  botLink: '',
  botUsername: '',
  bindKeyword: '',
  tokenConfigured: true,
})

const queryParams = reactive<AlertChannelQuery>({
  pageNum: 1,
  pageSize: 10,
  name: undefined,
  enabled: undefined,
})

const form = ref<AlertChannel>(createDefaultForm())

const rules: FormRules = {
  accessMode: [{ required: true, message: '请选择添加方式', trigger: 'change' }],
  name: [{ required: true, message: '群组名称不能为空', trigger: 'blur' }],
  chatId: [{ required: true, message: 'Chat ID 不能为空', trigger: 'blur' }],
}

const bindingCommandExample = computed<string>(() => {
  const keyword = bindingInfo.bindKeyword || '绑定机器人'
  return `${keyword}:你的用户名或邮箱`
})

function getBindingInfo(): Promise<void> {
  return getAlertBindingInfo()
    .then((response) => {
      const data = response.data ?? {}
      bindingInfo.botLink = data.botLink || ''
      bindingInfo.botUsername = data.botUsername || ''
      bindingInfo.bindKeyword = data.bindKeyword || ''
      bindingInfo.tokenConfigured = data.tokenConfigured !== false
    })
    .catch((error) => {
      console.warn('[monitor/alertChannel] 获取绑定信息失败', error)
    })
}

function getList(): Promise<void> {
  loading.value = true
  return listAlertChannel(queryParams)
    .then((response) => {
      channelList.value = response.rows ?? []
      total.value = response.total ?? 0
    })
    .catch((error) => {
      console.warn('[monitor/alertChannel] 获取告警群组列表失败', error)
    })
    .finally(() => {
      loading.value = false
    })
}

function resetDiscoveredChats(resetToken = true): void {
  discoverLoading.value = false
  discoveredChats.value = []
  selectedDiscoveredChatId.value = undefined
  if (resetToken) {
    lastDiscoveredToken.value = ''
  }
}

function reset(): void {
  form.value = createDefaultForm()
  resetDiscoveredChats()
  void nextTick(() => {
    formRef.value?.clearValidate()
  })
}

function handleSelectionChange(selection: AlertChannel[]): void {
  ids.value = selection
    .map((item) => item.id)
    .filter((id): id is number => typeof id === 'number')
  single.value = selection.length !== 1
}

function handleQuery(): void {
  queryParams.pageNum = 1
  void getList()
}

function resetQuery(): void {
  resetForm(queryFormRef.value)
  handleQuery()
}

function handleAdd(): void {
  reset()
  open.value = true
  title.value = '新增告警群组'
}

function fetchDiscoveredChats(force = false): void {
  if (form.value.accessMode !== 'custom') {
    return
  }
  const token = (form.value.botToken || '').trim()
  if (!token) {
    resetDiscoveredChats()
    return
  }
  if (!force && token === lastDiscoveredToken.value) {
    return
  }
  discoverLoading.value = true
  discoverTelegramChats({ botToken: token })
    .then((response) => {
      const chats = Array.isArray(response.data) ? response.data : []
      discoveredChats.value = chats
      lastDiscoveredToken.value = token
      if (form.value.chatId && chats.some((item) => item.chatId === form.value.chatId)) {
        selectedDiscoveredChatId.value = form.value.chatId
      } else {
        selectedDiscoveredChatId.value = undefined
      }
    })
    .catch((error) => {
      console.warn('[monitor/alertChannel] 读取可选群组失败', error)
      discoveredChats.value = []
      selectedDiscoveredChatId.value = undefined
    })
    .finally(() => {
      discoverLoading.value = false
    })
}

function handleUpdate(row?: AlertChannel): void {
  reset()
  const current = row ?? channelList.value.find((item) => item.id === ids.value[0])
  if (!current) {
    return
  }
  form.value = {
    ...current,
    accessMode: current.accessMode || 'custom',
  }
  open.value = true
  if (form.value.accessMode === 'custom' && form.value.botToken) {
    fetchDiscoveredChats(true)
  }
  title.value = '修改告警群组'
}

function cancel(): void {
  open.value = false
  reset()
}

function handleAccessModeChange(value: string | number | boolean | undefined): void {
  if (value !== 'custom') {
    resetDiscoveredChats()
  }
}

function handleBotTokenInput(): void {
  resetDiscoveredChats()
}

function handleBotTokenBlur(): void {
  fetchDiscoveredChats()
}

function handleDiscoveredChatChange(chatId?: string): void {
  const selected = discoveredChats.value.find((item) => item.chatId === chatId)
  if (!selected) {
    return
  }
  form.value.chatId = selected.chatId
  form.value.name = selected.name
}

async function submitForm(): Promise<void> {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  const payload: AlertChannel = { ...form.value }
  submitting.value = true
  try {
    if (payload.id) {
      await updateAlertChannel(payload)
    } else {
      await addAlertChannel(payload)
    }
    modal.msgSuccess(payload.id ? '修改成功' : '新增成功')
    open.value = false
    void getList()
    void getBindingInfo()
    window.dispatchEvent(new Event('monitor-quota-refresh'))
  } catch (error) {
    console.warn('[monitor/alertChannel] 保存告警群组失败', error)
  } finally {
    submitting.value = false
  }
}

function handleDelete(row?: AlertChannel): void {
  const target = row ?? channelList.value.find((item) => item.id === ids.value[0])
  if (!target || target.id === undefined) {
    return
  }
  const targetId = target.id
  modal
    .confirm('确认删除告警群组 "' + (target.name ?? '') + '" 吗？')
    .then(() => delAlertChannel(targetId))
    .then(() => {
      modal.msgSuccess('删除成功')
      void getList()
      void getBindingInfo()
      window.dispatchEvent(new Event('monitor-quota-refresh'))
    })
    .catch(() => {
      // 取消删除或接口异常（接口异常已由请求拦截器提示）
    })
}

onMounted(() => {
  void getBindingInfo()
  void getList()
})
</script>

<template>
  <div class="page-container alert-channel-page">
    <AppPageHeader
      eyebrow="MONITOR"
      title="告警渠道"
      description="管理 Telegram 告警群组，支持平台机器人 Webhook 绑定与自定义机器人添加。"
    />

    <div class="guide-grid">
      <AppCard class="guide-card" padding="md">
        <div class="guide-card__title">方式一：Webhook 绑定平台机器人</div>
        <div class="guide-card__desc">
          适合快速添加群组。只要把平台机器人拉进群里并发送绑定指令，系统会自动识别并创建告警群组。
        </div>
        <div class="guide-card__steps">
          <div>1. 把平台机器人拉进群组或频道，并授予发送消息权限。</div>
          <div>2. 在群里发送：<code>{{ bindingCommandExample }}</code></div>
          <div>3. 发送后群组会自动出现在下方列表，无需手动填写 Chat ID。</div>
        </div>
        <div class="guide-card__extra">
          <span v-if="bindingInfo.botLink">
            平台机器人地址：<a :href="bindingInfo.botLink" target="_blank" rel="noopener noreferrer">{{
              bindingInfo.botLink
            }}</a>
          </span>
          <span v-else>请先在系统参数里维护平台机器人地址。</span>
        </div>
      </AppCard>

      <AppCard class="guide-card" padding="md">
        <div class="guide-card__title">方式二：自定义手动添加</div>
        <div class="guide-card__desc">
          适合已经准备好群组 Chat ID 和自有机器人 Token 的场景，可直接手动创建告警群组。
        </div>
        <div class="guide-card__steps">
          <div>1. 填写一个便于识别的群组名称。</div>
          <div>2. 填写群组 Chat ID。</div>
          <div>3. 填写你自己的机器人 Token，系统会使用该机器人向群组发送告警。</div>
        </div>
        <AppButton
          v-hasPermi="['monitor:alert:channel:add']"
          variant="primary"
          size="sm"
          @click="handleAdd"
        >
          <template #icon><Plus :size="14" /></template>
          自定义添加
        </AppButton>
      </AppCard>
    </div>

    <el-alert
      v-if="!bindingInfo.tokenConfigured"
      :closable="false"
      type="warning"
      show-icon
      title="当前平台机器人 Token 未配置，Webhook 绑定和平台默认发送能力都会受影响，请先维护系统参数 monitor.telegram.botToken。"
      class="page-alert"
    />

    <AppCard class="alert-channel-page__query" padding="sm">
      <el-form
        v-show="showSearch"
        ref="queryFormRef"
        :model="queryParams"
        :inline="true"
        label-width="72px"
        class="channel-query-form"
        @keyup.enter="handleQuery"
      >
        <el-form-item label="名称" prop="name">
          <el-input
            v-model="queryParams.name"
            class="query-field query-field--name"
            placeholder="请输入群组名或绑定账号"
            clearable
          />
        </el-form-item>
        <el-form-item label="状态" prop="enabled">
          <el-select
            v-model="queryParams.enabled"
            class="query-field query-field--select"
            placeholder="请选择状态"
            clearable
          >
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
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
            v-hasPermi="['monitor:alert:channel:add']"
            variant="primary"
            size="sm"
            @click="handleAdd"
          >
            <template #icon><Plus :size="14" /></template>
            新增
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:alert:channel:edit']"
            variant="secondary"
            size="sm"
            :disabled="single"
            @click="handleUpdate()"
          >
            <template #icon><Pencil :size="14" /></template>
            修改
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:alert:channel:remove']"
            variant="danger"
            size="sm"
            :disabled="single"
            @click="handleDelete()"
          >
            <template #icon><Trash2 :size="14" /></template>
            删除
          </AppButton>
        </div>
        <RightToolbar v-model:show-search="showSearch" @query-table="getList" />
      </div>
    </AppCard>

    <AppCard class="alert-channel-page__table" padding="sm">
      <el-table
        v-loading="loading"
        :data="channelList"
        class="channel-table"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="ID" align="center" prop="id" width="80" />
        <el-table-column
          label="群组名称"
          align="center"
          prop="name"
          min-width="180"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="添加方式" align="center" min-width="140">
          <template #default="scope">
            <el-tag :type="scope.row.accessMode === 'webhook' ? 'success' : 'warning'">
              {{
                scope.row.accessMode === 'webhook' ? '平台机器人 Webhook' : '自定义手动添加'
              }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column
          label="绑定账号"
          align="center"
          prop="createBy"
          min-width="140"
          :show-overflow-tooltip="true"
        />
        <el-table-column
          label="Chat ID"
          align="center"
          prop="chatId"
          min-width="180"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="Token来源" align="center" min-width="120">
          <template #default="scope">
            <span>{{ scope.row.accessMode === 'custom' ? '自定义机器人' : '平台默认' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" width="100">
          <template #default="scope">
            <el-tag :type="scope.row.enabled === 1 ? 'success' : 'info'">
              {{ scope.row.enabled === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column
          label="备注"
          align="center"
          prop="remark"
          min-width="180"
          :show-overflow-tooltip="true"
        />
        <el-table-column label="更新时间" align="center" prop="updateTime" width="170">
          <template #default="scope">
            <span>{{ parseTime(scope.row.updateTime || scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column
          label="操作"
          align="center"
          class-name="small-padding fixed-width"
          width="180"
        >
          <template #default="scope">
            <el-button
              v-hasPermi="['monitor:alert:channel:edit']"
              link
              type="primary"
              size="small"
              :icon="Pencil"
              @click="handleUpdate(scope.row)"
            >
              修改
            </el-button>
            <el-button
              v-hasPermi="['monitor:alert:channel:remove']"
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

    <el-dialog v-model="open" :title="title" width="620px" append-to-body destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="添加方式" prop="accessMode">
          <el-radio-group v-model="form.accessMode" @change="handleAccessModeChange">
            <el-radio value="webhook">平台机器人 Webhook</el-radio>
            <el-radio value="custom">自定义手动添加</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="群组名称" prop="name">
          <el-input v-model="form.name" placeholder="例如：GooglePlay 告警群" />
        </el-form-item>
        <el-form-item label="Chat ID" prop="chatId">
          <el-input v-model="form.chatId" placeholder="例如：-1001234567890" />
          <div class="form-tip">如果你不知道 Chat ID，建议优先使用“平台机器人 Webhook 绑定”方式。</div>
        </el-form-item>
        <el-form-item
          v-if="form.accessMode === 'custom'"
          label="机器人Token"
          prop="botToken"
          :rules="[{ required: true, message: '机器人Token不能为空', trigger: 'blur' }]"
        >
          <el-input
            v-model="form.botToken"
            placeholder="请输入你自己的机器人 Token"
            show-password
            @input="handleBotTokenInput"
            @blur="handleBotTokenBlur"
          />
          <div class="form-tip">自定义手动添加会使用你自己的机器人发送消息，因此 Token 为必填项。</div>
        </el-form-item>
        <el-form-item v-if="form.accessMode === 'custom'" label="可选群组">
          <el-select
            v-model="selectedDiscoveredChatId"
            style="width: 100%"
            clearable
            filterable
            :loading="discoverLoading"
            :disabled="discoverLoading || discoveredChats.length === 0"
            placeholder="输入 Token 后自动读取最近可见的群组/频道，选择后会自动回填群组名称和 Chat ID"
            @change="handleDiscoveredChatChange"
          >
            <el-option
              v-for="item in discoveredChats"
              :key="item.chatId"
              :label="`${item.name ?? ''} (${item.chatId ?? ''})`"
              :value="item.chatId ?? ''"
            />
          </el-select>
          <div class="form-tip">
            <span>机器人需要先在目标群组或频道里收到过消息，这里才能识别出来。</span>
            <el-button type="primary" link :loading="discoverLoading" @click="fetchDiscoveredChats(true)">
              重新读取
            </el-button>
          </div>
        </el-form-item>
        <el-form-item label="状态" prop="enabled">
          <el-radio-group v-model="form.enabled">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="3"
            placeholder="可填写群组用途、负责人等"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="primary" size="sm" :loading="submitting" @click="submitForm">
            确定
          </AppButton>
          <AppButton variant="secondary" size="sm" :disabled="submitting" @click="cancel">
            取消
          </AppButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.alert-channel-page {
  min-width: 0;
}

.guide-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.guide-card__title {
  margin-bottom: 10px;
  font-size: var(--font-size-md);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text);
}

.guide-card__desc {
  margin-bottom: 10px;
  line-height: 1.8;
  color: var(--color-text-secondary);
}

.guide-card__steps {
  margin-bottom: 12px;
  font-size: var(--font-size-sm);
  line-height: 1.9;
  color: var(--color-text-secondary);
}

.guide-card__steps code {
  padding: 1px 6px;
  font-size: var(--font-size-xs);
  color: var(--color-primary);
  background-color: var(--color-primary-soft);
  border-radius: var(--radius-sm);
}

.guide-card__extra {
  margin-bottom: 12px;
  font-size: var(--font-size-xs);
  color: var(--color-muted);
}

.guide-card__extra a {
  color: var(--color-primary);
  word-break: break-all;
}

.page-alert {
  margin-bottom: 16px;
}

.channel-query-form {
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
  width: 180px;
}

.query-field--name {
  width: 280px;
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

.alert-channel-page__table {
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

.form-tip {
  margin-top: 6px;
  font-size: var(--font-size-xs);
  line-height: 1.6;
  color: var(--color-muted);
}

@media (max-width: 960px) {
  .guide-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .channel-query-form {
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
  .query-field--name {
    width: 100%;
  }

  .query-toolbar {
    justify-content: flex-start;
  }
}
</style>
