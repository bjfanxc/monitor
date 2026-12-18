<template>
  <div class="page-container monitor-device-page">
    <AppPageHeader
      eyebrow="MONITOR"
      title="设备管理"
      description="查看 MuMu 模拟器设备状态，支持启动、重启、截图、安装 APK 与打开实时投屏。"
    >
      <template #extra>
        <span v-if="lastRefreshTime" class="refresh-tip">最近刷新：{{ lastRefreshTime }}</span>
      </template>
    </AppPageHeader>

    <!-- 顶部统计区域 -->
    <el-row :gutter="16" class="overview-row">
      <el-col :xs="12" :sm="12" :md="6">
        <AppCard hoverable class="overview-card stat-total">
          <div class="overview-label">
            <Cpu :size="14" />
            <span>设备总数</span>
          </div>
          <div class="overview-value">{{ stats.total }}</div>
        </AppCard>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <AppCard hoverable class="overview-card stat-online">
          <div class="overview-label">
            <CircleCheck :size="14" />
            <span>在线设备</span>
          </div>
          <div class="overview-value">{{ stats.online }}</div>
        </AppCard>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <AppCard hoverable class="overview-card stat-offline">
          <div class="overview-label">
            <CircleMinus :size="14" />
            <span>离线设备</span>
          </div>
          <div class="overview-value">{{ stats.offline }}</div>
        </AppCard>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <AppCard hoverable class="overview-card stat-abnormal">
          <div class="overview-label">
            <TriangleAlert :size="14" />
            <span>异常设备</span>
          </div>
          <div class="overview-value">{{ stats.abnormal }}</div>
        </AppCard>
      </el-col>
    </el-row>

    <!-- 工具栏 -->
    <AppCard class="device-toolbar-card" padding="sm">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-select v-model="statusFilter" class="filter-select" placeholder="在线状态">
            <el-option label="全部状态" value="" />
            <el-option label="在线" value="online" />
            <el-option label="离线" value="offline" />
            <el-option label="异常" value="abnormal" />
          </el-select>
          <el-input
            v-model="modelKeyword"
            class="filter-input"
            placeholder="按设备型号搜索"
            :prefix-icon="Search"
            clearable
            @keyup.enter="handleQuery"
            @clear="handleQuery"
          />
          <AppButton variant="primary" size="sm" @click="handleQuery">
            <template #icon><Search :size="14" /></template>
            搜索
          </AppButton>
        </div>
        <div class="toolbar-right">
          <span class="auto-label">定时刷新</span>
          <el-switch v-model="autoRefresh" @change="toggleAutoRefresh" />
          <el-select v-model="refreshInterval" class="interval-select" @change="restartTimer">
            <el-option v-for="opt in intervalOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <AppButton
            v-hasPermi="['monitor:device:control']"
            variant="outline"
            size="sm"
            :loading="startAllLoading"
            @click="handleStartAll"
          >
            <template #icon><Play :size="14" /></template>
            一键启动全部
          </AppButton>
          <AppButton variant="secondary" size="sm" :loading="loading" @click="getList(false)">
            <template #icon><RefreshCw :size="14" /></template>
            手动刷新
          </AppButton>
        </div>
      </div>
    </AppCard>

    <!-- 设备卡片列表 -->
    <div v-loading="loading" class="device-grid-wrap">
      <el-empty v-if="!loading && filteredList.length === 0" description="暂无匹配的设备" />
      <el-row v-else :gutter="16">
        <el-col v-for="row in filteredList" :key="row.serial" :xs="24" :sm="12" :lg="8" :xl="6">
          <AppCard hoverable padding="sm" class="device-card" :class="[statusOf(row), { booting: row.state === 'booting' }]">
            <div class="card-header">
              <div class="device-name">
                <Smartphone :size="16" />
                <span :title="row.model || row.instanceName || '未知设备'">{{ row.model || row.instanceName || '未知设备' }}</span>
              </div>
              <div class="status-badge">
                <span class="status-dot" />
                <span class="status-text">{{ statusText(row) }}</span>
              </div>
            </div>
            <div class="card-body">
              <div class="info-row">
                <span class="info-key">实例</span>
                <span class="info-val">#{{ row.vmIndex }} {{ row.instanceName || '--' }}</span>
              </div>
              <div class="info-row">
                <span class="info-key">Serial</span>
                <span class="info-val serial-val">{{ row.serial }}</span>
              </div>
              <div class="info-row">
                <span class="info-key">Android</span>
                <span class="info-val">{{ row.androidVersion ? 'Android ' + row.androidVersion + ' (API ' + row.sdkLevel + ')' : '--' }}</span>
              </div>
              <div class="info-row">
                <span class="info-key">分辨率</span>
                <span class="info-val">{{ row.screenResolution || '--' }}<template v-if="row.screenDensity"> / {{ row.screenDensity }}dpi</template></span>
              </div>
              <div class="info-row">
                <span class="info-key">检测时间</span>
                <span class="info-val">{{ row.checkedAt || '--' }}</span>
              </div>
            </div>
            <div class="card-footer">
              <el-tooltip content="查看详情" placement="top">
                <el-button v-hasPermi="['monitor:device:query']" link type="primary" size="small" :icon="Eye" @click="handleDetail(row)">详情</el-button>
              </el-tooltip>
              <el-tooltip v-if="!row.processStarted" content="启动 MuMu 模拟器实例" placement="top">
                <el-button v-hasPermi="['monitor:device:control']" link type="primary" size="small" :icon="Play" :loading="isActionLoading(row.serial, 'start')" @click="handleStart(row)">启动</el-button>
              </el-tooltip>
              <template v-else>
                <el-tooltip content="关闭 MuMu 模拟器进程（整个模拟器将退出）" placement="top">
                  <el-button v-hasPermi="['monitor:device:control']" link type="danger" size="small" :icon="Power" :loading="isActionLoading(row.serial, 'shutdown')" @click="handleShutdown(row)">关闭</el-button>
                </el-tooltip>
                <el-tooltip content="重启 MuMu 模拟器进程（完全关闭后重新启动）" placement="top">
                  <el-button v-hasPermi="['monitor:device:control']" link type="primary" size="small" :icon="RefreshCw" :loading="isActionLoading(row.serial, 'restartEmu')" @click="handleRestartEmu(row)">进程重启</el-button>
                </el-tooltip>
              </template>
              <el-tooltip content="获取截图" placement="top">
                <el-button v-hasPermi="['monitor:device:query']" link type="primary" size="small" :icon="Camera" :disabled="!row.online" :loading="isActionLoading(row.serial, 'screenshot')" @click="handleScreenshot(row)">截图</el-button>
              </el-tooltip>
              <el-tooltip content="重启 Android 系统（adb reboot，模拟器进程不退出）" placement="top">
                <el-button v-hasPermi="['monitor:device:control']" link type="primary" size="small" :icon="RotateCcw" :disabled="!row.online" :loading="isActionLoading(row.serial, 'reboot')" @click="handleReboot(row)">系统重启</el-button>
              </el-tooltip>
              <el-tooltip content="安装 APK" placement="top">
                <el-button v-hasPermi="['monitor:device:control']" link type="primary" size="small" :icon="Upload" :disabled="!row.online" @click="openInstall(row)">安装</el-button>
              </el-tooltip>
              <el-tooltip content="打开实时投屏页面" placement="top">
                <span class="placeholder-btn-wrap">
                  <el-button v-hasPermi="['monitor:device:control']" link type="primary" size="small" :icon="Video" :disabled="!row.online" @click="handleMirror(row)">投屏</el-button>
                </span>
              </el-tooltip>
              <el-tooltip content="刷新该设备状态" placement="top">
                <el-button link type="primary" size="small" :icon="RefreshCw" :loading="isActionLoading(row.serial, 'refresh')" @click="refreshOne(row)">刷新</el-button>
              </el-tooltip>
            </div>
          </AppCard>
        </el-col>
      </el-row>
    </div>

    <!-- 预留：实时日志区域 -->
    <AppCard class="log-panel" padding="sm" title="实时日志">
      <template #extra>
        <el-tag size="small" type="info" effect="plain">预留区域</el-tag>
      </template>
      <div class="log-panel-body">
        <FileText class="log-empty-icon" :size="28" />
        <span class="log-empty-text">实时日志通道预留中，后续将在此展示设备任务与 ADB 执行日志</span>
      </div>
    </AppCard>

    <!-- 设备详情弹窗 -->
    <el-dialog v-model="detailOpen" title="设备详情" width="560px" append-to-body>
      <div v-loading="detailLoading" class="detail-grid">
        <div class="detail-item"><span class="info-key">实例下标</span><span class="info-val">{{ detailData && detailData.vmIndex != null ? '#' + detailData.vmIndex : '--' }}</span></div>
        <div class="detail-item"><span class="info-key">实例名称</span><span class="info-val">{{ detailData && detailData.instanceName || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">进程状态</span><span class="info-val">{{ detailData ? (detailData.processStarted ? '运行中' : '已停止') : '--' }}</span></div>
        <div class="detail-item"><span class="info-key">ADB 端点</span><span class="info-val serial-val">{{ detailData && detailData.adbEndpoint || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">设备型号</span><span class="info-val">{{ detailData && detailData.model || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">ADB Serial</span><span class="info-val serial-val">{{ detailData && detailData.serial || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">连接状态</span><span class="info-val">{{ detailData && statusText(detailData) || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">产品标识</span><span class="info-val">{{ detailData && detailData.product || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">设备标识</span><span class="info-val">{{ detailData && detailData.device || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">Transport ID</span><span class="info-val">{{ detailData && detailData.transportId || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">Android 版本</span><span class="info-val">{{ detailData && detailData.androidVersion || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">API Level</span><span class="info-val">{{ detailData && detailData.sdkLevel || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">屏幕分辨率</span><span class="info-val">{{ detailData && detailData.screenResolution || '--' }}</span></div>
        <div class="detail-item"><span class="info-key">屏幕密度</span><span class="info-val">{{ detailData && detailData.screenDensity ? detailData.screenDensity + ' dpi' : '--' }}</span></div>
        <div class="detail-item"><span class="info-key">启动完成</span><span class="info-val">{{ detailData && detailData.bootCompleted === '1' ? '已完成' : (detailData && detailData.bootCompleted === '0' ? '启动中' : '--') }}</span></div>
        <div class="detail-item"><span class="info-key">检测时间</span><span class="info-val">{{ detailData && detailData.checkedAt || '--' }}</span></div>
      </div>
      <template #footer>
        <AppButton variant="secondary" size="sm" @click="detailOpen = false">关 闭</AppButton>
      </template>
    </el-dialog>

    <!-- 设备截图弹窗 -->
    <el-dialog v-model="shotOpen" :title="'设备截图 - ' + shotSerial" width="640px" append-to-body @closed="revokeShotUrl">
      <div v-loading="shotLoading" class="shot-wrap">
        <img v-if="shotUrl" :src="shotUrl" alt="设备截图" class="shot-img" />
      </div>
      <template #footer>
        <AppButton variant="secondary" size="sm" @click="shotOpen = false">关 闭</AppButton>
      </template>
    </el-dialog>

    <!-- 安装 APK 弹窗 -->
    <el-dialog v-model="installOpen" :title="'安装 APK - ' + installSerial" width="520px" append-to-body @closed="resetUpload">
      <el-upload
        ref="apkUpload"
        action="#"
        drag
        :auto-upload="false"
        :limit="1"
        accept=".apk"
        :file-list="fileList"
        :on-change="handleUploadChange"
        :on-remove="handleUploadRemove"
        :on-exceed="handleUploadExceed"
      >
        <Upload class="apk-upload-icon" />
        <div class="el-upload__text">将 APK 文件拖到此处，或<em>点击选择</em></div>
        <template #tip>
          <div class="el-upload__tip">仅支持 .apk 文件，安装过程异步执行，请勿重复提交</div>
        </template>
      </el-upload>
      <template #footer>
        <AppButton variant="secondary" size="sm" @click="installOpen = false">取 消</AppButton>
        <AppButton variant="primary" size="sm" :loading="installLoading" :disabled="!uploadFile" @click="submitInstall">开始安装</AppButton>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { vLoading } from 'element-plus'
import type { UploadFile, UploadInstance, UploadRawFile, UploadUserFile } from 'element-plus'
import {
  Camera,
  CircleCheck,
  CircleMinus,
  Cpu,
  Eye,
  FileText,
  Play,
  Power,
  RefreshCw,
  RotateCcw,
  Search,
  Smartphone,
  TriangleAlert,
  Upload,
  Video
} from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import modal from '@/utils/modal'
import {
  listEmulator,
  getDeviceInfo,
  getDeviceScreenshot,
  rebootDevice,
  installDeviceApk,
  startEmulator,
  startAllEmulator,
  shutdownEmulator,
  restartEmulator
} from '@/api/monitor/device'
import type { MonitorDevice } from '@/api/monitor/device'

type StatusKey = 'online' | 'offline' | 'abnormal'

interface DeviceStats {
  total: number
  online: number
  offline: number
  abnormal: number
}

defineOptions({ name: 'MonitorDevice' })

const router = useRouter()

const deviceList = ref<MonitorDevice[]>([])
const loading = ref(false)
const backgroundLoading = ref(false)
const statusFilter = ref('')
const modelKeyword = ref('')
const autoRefresh = ref(true)
const refreshInterval = ref(30000)
const intervalOptions: { label: string; value: number }[] = [
  { label: '10 秒', value: 10000 },
  { label: '30 秒', value: 30000 },
  { label: '60 秒', value: 60000 }
]
const actionLoading = reactive<Record<string, boolean>>({})
const startAllLoading = ref(false)
const lastRefreshTime = ref('')

// 详情弹窗
const detailOpen = ref(false)
const detailLoading = ref(false)
const detailData = ref<MonitorDevice | null>(null)

// 截图弹窗
const shotOpen = ref(false)
const shotLoading = ref(false)
const shotUrl = ref('')
const shotSerial = ref('')

// 安装弹窗
const installOpen = ref(false)
const installSerial = ref('')
const installLoading = ref(false)
const uploadFile = ref<UploadRawFile | null>(null)
const fileList = ref<UploadUserFile[]>([])
const apkUpload = ref<UploadInstance>()

let refreshTimer: ReturnType<typeof setInterval> | null = null
const pendingTimeouts = new Set<ReturnType<typeof setTimeout>>()
let isUnmounted = false

const filteredList = computed<MonitorDevice[]>(() => {
  const keyword = modelKeyword.value.trim().toLowerCase()
  return deviceList.value.filter((item) => {
    const matchStatus = !statusFilter.value || statusOf(item) === statusFilter.value
    const matchModel = !keyword
      || Boolean(item.model && item.model.toLowerCase().includes(keyword))
      || Boolean(item.instanceName && item.instanceName.toLowerCase().includes(keyword))
    return matchStatus && matchModel
  })
})

const stats = computed<DeviceStats>(() => {
  const result: DeviceStats = { total: deviceList.value.length, online: 0, offline: 0, abnormal: 0 }
  deviceList.value.forEach((item) => {
    const status = statusOf(item)
    // booting(启动中)、stopped(已停止) 统一计入离线统计
    if (status === 'online' || status === 'abnormal') {
      result[status] += 1
    } else {
      result.offline += 1
    }
  })
  return result
})

// 在线：state=device；异常：unauthorized；其余视为离线
function statusOf(row: MonitorDevice): StatusKey {
  if (row.online) {
    return 'online'
  }
  return row.state === 'unauthorized' ? 'abnormal' : 'offline'
}

function statusText(row: MonitorDevice): string {
  if (row.online) {
    return '在线'
  }
  const stateMap: Record<string, string> = {
    stopped: '已停止',
    booting: '启动中',
    absent: '未连接',
    unauthorized: '未授权',
    offline: '离线'
  }
  return stateMap[row.state || ''] || '离线'
}

function actionKey(serial: string, action: string): string {
  return serial + ':' + action
}

function isActionLoading(serial: string, action: string): boolean {
  return !!actionLoading[actionKey(serial, action)]
}

function setActionLoading(serial: string, action: string, value: boolean): void {
  actionLoading[actionKey(serial, action)] = value
}

function formatNow(): string {
  const date = new Date()
  const pad = (num: number): string => (num < 10 ? '0' + num : '' + num)
  return pad(date.getHours()) + ':' + pad(date.getMinutes()) + ':' + pad(date.getSeconds())
}

function scheduleTimeout(fn: () => void, delay: number): void {
  const timer = setTimeout(() => {
    pendingTimeouts.delete(timer)
    if (!isUnmounted) {
      fn()
    }
  }, delay)
  pendingTimeouts.add(timer)
}

// 加载设备列表，silent=true 为定时刷新（不显示整页遮罩）
function getList(silent: boolean): void {
  if (silent) {
    if (backgroundLoading.value) {
      return
    }
    backgroundLoading.value = true
  } else {
    loading.value = true
  }
  listEmulator().then((response) => {
    if (isUnmounted) {
      return
    }
    deviceList.value = response.data || []
    lastRefreshTime.value = formatNow()
  }).catch(() => {
    if (!silent) {
      modal.msgError('设备列表加载失败')
    }
  }).finally(() => {
    loading.value = false
    backgroundLoading.value = false
  })
}

function handleQuery(): void {
  // 前端筛选，无需重新请求；保留方法便于后续扩展为服务端筛选
}

function startTimer(): void {
  if (autoRefresh.value && !refreshTimer) {
    refreshTimer = setInterval(() => {
      if (!document.hidden) {
        getList(true)
      }
    }, refreshInterval.value)
  }
}

function stopTimer(): void {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
}

function restartTimer(): void {
  stopTimer()
  startTimer()
}

function toggleAutoRefresh(val: boolean | string | number): void {
  if (val) {
    startTimer()
  } else {
    stopTimer()
  }
}

function handleVisibilityChange(): void {
  if (document.hidden) {
    return
  }
  // 从后台切回时立即刷新一次
  getList(true)
}

// 单台卡片状态刷新：MuMu 进程状态以实例列表为准，静默刷新全量列表
function refreshOne(row: MonitorDevice): void {
  setActionLoading(row.serial, 'refresh', true)
  listEmulator().then((response) => {
    if (isUnmounted) {
      return
    }
    deviceList.value = response.data || []
    lastRefreshTime.value = formatNow()
    modal.msgSuccess('实例 #' + row.vmIndex + ' 状态已刷新：' + statusText(row))
  }).catch(() => {
    modal.msgError('设备状态刷新失败')
  }).finally(() => {
    setActionLoading(row.serial, 'refresh', false)
  })
}

function handleDetail(row: MonitorDevice): void {
  detailOpen.value = true
  detailLoading.value = true
  detailData.value = null
  // 离线/已停止实例无法执行 adb 详情命令，直接使用列表已采集的数据展示
  if (!row.online) {
    detailData.value = { ...row }
    detailLoading.value = false
    return
  }
  getDeviceInfo(row.serial).then((response) => {
    detailData.value = response.data || null
  }).catch(() => {
    modal.msgError('设备详情获取失败')
  }).finally(() => {
    detailLoading.value = false
  })
}

function handleMirror(row: MonitorDevice): void {
  void router.push({ path: '/monitor/mirror', query: { serial: row.serial } })
}

function handleScreenshot(row: MonitorDevice): void {
  setActionLoading(row.serial, 'screenshot', true)
  shotSerial.value = row.serial
  shotOpen.value = true
  shotLoading.value = true
  revokeShotUrl()
  getDeviceScreenshot(row.serial).then((blob) => {
    if (isUnmounted) {
      return
    }
    shotUrl.value = URL.createObjectURL(blob)
  }).catch(() => {
    shotOpen.value = false
    modal.msgError('设备截图获取失败')
  }).finally(() => {
    shotLoading.value = false
    setActionLoading(row.serial, 'screenshot', false)
  })
}

function revokeShotUrl(): void {
  if (shotUrl.value) {
    URL.revokeObjectURL(shotUrl.value)
    shotUrl.value = ''
  }
}

function requireVmIndex(row: MonitorDevice): number | null {
  const vmIndex = row.vmIndex
  if (vmIndex === undefined || vmIndex === null) {
    modal.msgWarning('该设备缺少 MuMu 实例下标，无法执行该操作')
    return null
  }
  return vmIndex
}

function handleReboot(row: MonitorDevice): void {
  modal.confirm('确认向设备 ' + row.serial + ' 下发 Android 系统重启指令？重启期间设备将短暂离线（MuMu 模拟器进程不会退出）。').then(() => {
    setActionLoading(row.serial, 'reboot', true)
    return rebootDevice(row.serial)
  }).then(() => {
    modal.msgSuccess('Android 重启指令已下发，设备稍后将自动恢复在线')
    scheduleTimeout(() => getList(true), 5000)
  }).catch(() => {
    // 用户取消或请求失败，失败提示已由请求拦截器统一处理
  }).finally(() => {
    setActionLoading(row.serial, 'reboot', false)
  })
}

// 启动 MuMu 实例（进程级）
function handleStart(row: MonitorDevice): void {
  const vmIndex = requireVmIndex(row)
  if (vmIndex === null) {
    return
  }
  modal.confirm('确认启动 MuMu 实例 #' + vmIndex + '（' + (row.instanceName || '') + '）？启动约需 10-30 秒，状态将自动刷新。').then(() => {
    setActionLoading(row.serial, 'start', true)
    return startEmulator(vmIndex)
  }).then(() => {
    modal.msgSuccess('实例 #' + vmIndex + ' 启动指令已下发')
    scheduleRefresh()
  }).catch(() => {
    // 用户取消或请求失败，失败提示已由请求拦截器统一处理
  }).finally(() => {
    setActionLoading(row.serial, 'start', false)
  })
}

// 关闭 MuMu 实例（进程级，区别于 Android 系统重启）
function handleShutdown(row: MonitorDevice): void {
  const vmIndex = requireVmIndex(row)
  if (vmIndex === null) {
    return
  }
  modal.confirm('确认关闭 MuMu 实例 #' + vmIndex + '？该操作会结束整个模拟器进程，ADB 连接将断开。').then(() => {
    setActionLoading(row.serial, 'shutdown', true)
    return shutdownEmulator(vmIndex)
  }).then(() => {
    modal.msgSuccess('实例 #' + vmIndex + ' 关闭指令已下发')
    scheduleRefresh()
  }).catch(() => {
    // 用户取消或请求失败，失败提示已由请求拦截器统一处理
  }).finally(() => {
    setActionLoading(row.serial, 'shutdown', false)
  })
}

// 重启 MuMu 实例（进程级重启）
function handleRestartEmu(row: MonitorDevice): void {
  const vmIndex = requireVmIndex(row)
  if (vmIndex === null) {
    return
  }
  modal.confirm('确认重启 MuMu 实例 #' + vmIndex + '？模拟器进程将完全关闭并重新启动。').then(() => {
    setActionLoading(row.serial, 'restartEmu', true)
    return restartEmulator(vmIndex)
  }).then(() => {
    modal.msgSuccess('实例 #' + vmIndex + ' 重启指令已下发')
    scheduleRefresh()
  }).catch(() => {
    // 用户取消或请求失败，失败提示已由请求拦截器统一处理
  }).finally(() => {
    setActionLoading(row.serial, 'restartEmu', false)
  })
}

// 一键启动全部未运行实例（后端异步逐个下发）
function handleStartAll(): void {
  modal.confirm('确认一键启动全部未运行的 MuMu 实例？批量启动任务将在后台异步执行。').then(() => {
    startAllLoading.value = true
    return startAllEmulator()
  }).then(() => {
    modal.msgSuccess('批量启动任务已提交，实例将陆续上线')
    scheduleRefresh()
  }).catch(() => {
    // 用户取消或请求失败，失败提示已由请求拦截器统一处理
  }).finally(() => {
    startAllLoading.value = false
  })
}

// 电源操作后安排两次静默刷新，配合定时刷新跟踪启动/关闭进度
function scheduleRefresh(): void {
  scheduleTimeout(() => getList(true), 5000)
  scheduleTimeout(() => getList(true), 15000)
}

function openInstall(row: MonitorDevice): void {
  installSerial.value = row.serial
  installOpen.value = true
}

function handleUploadChange(file: UploadFile, files: UploadFile[]): void {
  fileList.value = files.slice(-1)
  uploadFile.value = file.raw || null
}

function handleUploadRemove(): void {
  fileList.value = []
  uploadFile.value = null
}

function handleUploadExceed(): void {
  modal.msgWarning('只能上传一个 APK 文件，请先移除已选文件')
}

function resetUpload(): void {
  uploadFile.value = null
  fileList.value = []
  installLoading.value = false
  apkUpload.value?.clearFiles()
}

function submitInstall(): void {
  const file = uploadFile.value
  if (!file) {
    modal.msgWarning('请先选择 APK 文件')
    return
  }
  const formData = new FormData()
  formData.append('file', file)
  installLoading.value = true
  installDeviceApk(installSerial.value, formData).then(() => {
    modal.msgSuccess('APK 安装任务已提交，可稍后在设备上查看安装结果')
    installOpen.value = false
  }).catch(() => {
    modal.msgError('APK 安装任务提交失败')
  }).finally(() => {
    installLoading.value = false
  })
}

onMounted(() => {
  getList(false)
  startTimer()
  document.addEventListener('visibilitychange', handleVisibilityChange)
})

onBeforeUnmount(() => {
  isUnmounted = true
  stopTimer()
  pendingTimeouts.forEach((timer) => clearTimeout(timer))
  pendingTimeouts.clear()
  document.removeEventListener('visibilitychange', handleVisibilityChange)
  revokeShotUrl()
})
</script>

<style lang="scss" scoped>
.monitor-device-page {
  .refresh-tip {
    font-size: var(--font-size-xs);
    color: var(--color-muted);
  }

  .overview-row {
    margin-bottom: var(--spacing-gap);
  }

  .overview-card {
    margin-bottom: var(--spacing-gap);

    .overview-label {
      display: flex;
      gap: 6px;
      align-items: center;
      font-size: var(--font-size-sm);
      color: var(--color-muted);
    }

    .overview-value {
      margin-top: 8px;
      font-size: var(--font-size-3xl);
      font-weight: var(--font-weight-semibold);
      line-height: 1.1;
      color: var(--color-text);
      font-variant-numeric: tabular-nums;
    }

    &.stat-online .overview-value {
      color: var(--color-success);
    }

    &.stat-offline .overview-value {
      color: var(--color-muted-strong);
    }

    &.stat-abnormal .overview-value {
      color: var(--color-warning);
    }
  }

  .device-toolbar-card {
    margin-bottom: var(--spacing-gap);
  }

  .toolbar {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    align-items: center;
    justify-content: space-between;

    .toolbar-left,
    .toolbar-right {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
      align-items: center;
    }

    .filter-select {
      width: 132px;
    }

    .filter-input {
      width: 220px;
    }

    .interval-select {
      width: 104px;
    }

    .auto-label {
      font-size: var(--font-size-sm);
      color: var(--color-text-secondary);
    }
  }

  .device-grid-wrap {
    min-height: 200px;
  }

  .device-card {
    margin-bottom: var(--spacing-gap);

    .card-header {
      display: flex;
      gap: 12px;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 12px;

      .device-name {
        display: flex;
        gap: 8px;
        align-items: center;
        min-width: 0;
        font-size: var(--font-size-base);
        font-weight: var(--font-weight-semibold);
        color: var(--color-text);

        svg {
          flex-shrink: 0;
          color: var(--color-muted);
        }

        span {
          overflow: hidden;
          text-overflow: ellipsis;
          white-space: nowrap;
        }
      }

      .status-badge {
        display: flex;
        flex-shrink: 0;
        gap: 6px;
        align-items: center;
        font-size: var(--font-size-xs);

        .status-dot {
          width: 8px;
          height: 8px;
          border-radius: var(--radius-pill);
        }
      }
    }

    &.online .status-dot {
      background: var(--color-success);
      box-shadow: 0 0 0 3px var(--color-success-soft);
      animation: pulse 1.6s infinite;
    }

    &.online .status-text {
      color: var(--color-success);
    }

    &.offline .status-dot {
      background: var(--color-muted);
    }

    &.offline .status-text {
      color: var(--color-muted);
    }

    &.abnormal .status-dot,
    &.booting .status-dot {
      background: var(--color-warning);
      box-shadow: 0 0 0 3px var(--color-warning-soft);
    }

    &.abnormal .status-text,
    &.booting .status-text {
      color: var(--color-warning);
    }

    &.booting .status-dot {
      animation: pulse 1.6s infinite;
    }

    .card-body {
      padding: 10px 0;
      border-top: 1px solid var(--color-border-subtle);
      border-bottom: 1px solid var(--color-border-subtle);
    }

    .info-row {
      display: flex;
      gap: 12px;
      align-items: center;
      justify-content: space-between;
      padding: 5px 0;
      font-size: var(--font-size-sm);
    }

    .info-key {
      flex-shrink: 0;
      color: var(--color-muted);
    }

    .info-val {
      color: var(--color-text-secondary);
      text-align: right;
      word-break: break-all;
    }

    .serial-val {
      font-family: var(--font-mono);
      color: var(--color-text);
    }

    .card-footer {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 8px;
      padding-top: 12px;

      :deep(.el-button) {
        height: auto;
        padding: 2px 4px;
        margin-left: 0;
      }

      .placeholder-btn-wrap {
        display: inline-flex;
      }
    }
  }

  .log-panel {
    margin-top: var(--spacing-gap);

    .log-panel-body {
      display: flex;
      flex-direction: column;
      gap: 8px;
      align-items: center;
      justify-content: center;
      height: 120px;
      color: var(--color-muted);

      .log-empty-icon {
        color: var(--color-muted);
      }

      .log-empty-text {
        font-size: var(--font-size-sm);
      }
    }
  }

  .detail-grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 12px;

    .detail-item {
      display: flex;
      flex-direction: column;
      gap: 4px;
      padding: 10px 12px;
      overflow: hidden;
      background-color: var(--color-panel-secondary);
      border: 1px solid var(--color-border-subtle);
      border-radius: var(--radius-sm);

      .info-key {
        font-size: var(--font-size-xs);
        color: var(--color-muted);
      }

      .info-val {
        font-size: var(--font-size-base);
        color: var(--color-text);
        word-break: break-all;
      }

      .serial-val {
        font-family: var(--font-mono);
      }
    }
  }

  .shot-wrap {
    display: flex;
    align-items: center;
    justify-content: center;
    min-height: 300px;

    .shot-img {
      max-width: 100%;
      border: 1px solid var(--color-border);
      border-radius: var(--radius-sm);
    }
  }

  .apk-upload-icon {
    width: 36px;
    height: 36px;
    color: var(--color-muted);
  }

  :deep(.el-upload__text em) {
    color: var(--color-primary);
  }
}

@keyframes pulse {
  0% {
    opacity: 1;
  }

  50% {
    opacity: 0.4;
  }

  100% {
    opacity: 1;
  }
}

@media (max-width: 768px) {
  .monitor-device-page {
    .filter-select,
    .filter-input,
    .interval-select {
      width: 100%;
    }

    .detail-grid {
      grid-template-columns: 1fr;
    }
  }
}
</style>
