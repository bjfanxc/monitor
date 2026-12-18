<template>
  <div class="page-container monitor-mirror-page">
    <AppPageHeader
      eyebrow="MONITOR"
      title="实时投屏"
      description="实时查看并操作 MuMu 模拟器画面，支持多窗口 / 单窗口切换与触控输入。"
    >
      <template #extra>
        <span v-if="lastRefreshTime" class="refresh-tip">最近刷新：{{ lastRefreshTime }}</span>
      </template>
    </AppPageHeader>

    <el-alert
      v-if="!webCodecsSupported"
      title="当前浏览器不支持 WebCodecs API，无法播放实时视频，请使用 Chrome 或 Edge 最新版本"
      type="warning"
      :closable="false"
      show-icon
      class="support-alert"
    />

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
        <AppCard hoverable class="overview-card stat-mirroring">
          <div class="overview-label">
            <Video :size="14" />
            <span>投屏中</span>
          </div>
          <div class="overview-value">{{ stats.mirroring }}</div>
        </AppCard>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <AppCard hoverable class="overview-card stat-idle">
          <div class="overview-label">
            <Monitor :size="14" />
            <span>未投屏</span>
          </div>
          <div class="overview-value">{{ stats.idle }}</div>
        </AppCard>
      </el-col>
    </el-row>

    <AppCard class="mirror-toolbar-card" padding="sm">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-radio-group v-model="viewMode">
            <el-radio-button value="multi">多窗口</el-radio-button>
            <el-radio-button value="single">单窗口</el-radio-button>
          </el-radio-group>
          <el-select
            v-if="viewMode === 'single'"
            v-model="singleSerial"
            class="single-select"
            placeholder="选择设备"
            @change="handleSingleChange"
          >
            <el-option
              v-for="item in deviceList"
              :key="item.serial"
              :label="(item.model || item.instanceName || item.serial) + (item.online ? '' : '（离线）')"
              :value="item.serial"
            />
          </el-select>
          <el-input
            v-model="keyword"
            class="filter-input"
            placeholder="按型号或 serial 过滤"
            :prefix-icon="Search"
            clearable
          />
          <span class="online-label">仅在线</span>
          <el-switch v-model="onlineOnly" />
        </div>
        <div class="toolbar-right">
          <AppButton v-if="hiddenCount > 0" variant="secondary" size="sm" @click="restoreHidden">
            <template #icon><Eye :size="14" /></template>
            恢复已关闭窗口
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:device:control']"
            variant="primary"
            size="sm"
            :loading="startAllLoading"
            @click="handleStartAll"
          >
            <template #icon><Play :size="14" /></template>
            全部开始
          </AppButton>
          <AppButton
            v-hasPermi="['monitor:device:control']"
            variant="outline"
            size="sm"
            :loading="stopAllLoading"
            @click="handleStopAll"
          >
            <template #icon><CirclePause :size="14" /></template>
            全部停止
          </AppButton>
          <AppButton variant="secondary" size="sm" :loading="loading" @click="loadDevices(false)">
            <template #icon><RefreshCw :size="14" /></template>
            刷新
          </AppButton>
        </div>
      </div>
    </AppCard>

    <div v-loading="loading" class="mirror-grid-wrap">
      <el-empty v-if="!loading && visibleDevices.length === 0" description="暂无可投屏设备" />
      <el-row v-else :gutter="16">
        <el-col
          v-for="item in visibleDevices"
          :key="item.serial"
          :xs="24"
          :sm="viewMode === 'single' ? 24 : 12"
          :lg="viewMode === 'single' ? 24 : 8"
          :xl="viewMode === 'single' ? 24 : 6"
        >
          <mirror-tile
            :ref="'tile-' + item.serial"
            :device="item"
            :active="isActive(item.serial)"
            :zoomed="zoomedSerial === item.serial"
            :web-codecs-supported="webCodecsSupported"
            @start="handleStart(item)"
            @stop="handleTileStop(item.serial)"
            @failed="handleTileFailed(item.serial)"
            @close="handleClose(item.serial)"
            @zoom="toggleZoom(item.serial)"
            @refresh="loadDevices(false)"
          />
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { vLoading } from 'element-plus'
import { CircleCheck, CirclePause, Cpu, Eye, Monitor, Play, RefreshCw, Search, Video } from 'lucide-vue-next'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import modal from '@/utils/modal'
import MirrorTile from './MirrorTile.vue'
import { isWebCodecsSupported } from './player.ts'
import { listEmulator } from '@/api/monitor/device'
import type { MonitorDevice } from '@/api/monitor/device'
import { listVideoSessions, stopVideo } from '@/api/monitor/mirror'

const ACTIVE_STATES = ['STARTING', 'RUNNING', 'RECONNECTING']

defineOptions({ name: 'MonitorMirror' })

const route = useRoute()

const deviceList = ref<MonitorDevice[]>([])
const loading = ref(false)
const startAllLoading = ref(false)
const stopAllLoading = ref(false)
const keyword = ref('')
const onlineOnly = ref(false)
const viewMode = ref('multi')
const singleSerial = ref('')
const activeMap = reactive<Record<string, boolean>>({})
const hiddenMap = reactive<Record<string, boolean>>({})
const zoomedSerial = ref('')
const lastRefreshTime = ref('')
const webCodecsSupported = isWebCodecsSupported()

let refreshTimer: ReturnType<typeof setInterval> | null = null
let startAllTimer: ReturnType<typeof setTimeout> | null = null
let queryApplied = false
let isUnmounted = false

const stats = computed(() => {
  let online = 0
  deviceList.value.forEach((item) => {
    if (item.online) {
      online += 1
    }
  })
  const mirroring = deviceList.value.filter((item) => isActive(item.serial)).length
  return {
    total: deviceList.value.length,
    online,
    mirroring,
    idle: Math.max(0, deviceList.value.length - mirroring)
  }
})

const hiddenCount = computed(() => {
  return Object.keys(hiddenMap).filter((key) => hiddenMap[key]).length
})

const visibleDevices = computed<MonitorDevice[]>(() => {
  const search = keyword.value.trim().toLowerCase()
  const matched = deviceList.value.filter((item) => {
    if (hiddenMap[item.serial] && viewMode.value !== 'single') {
      return false
    }
    if (onlineOnly.value && !item.online) {
      return false
    }
    if (!search) {
      return true
    }
    return Boolean(item.serial && item.serial.toLowerCase().indexOf(search) >= 0)
      || Boolean(item.model && item.model.toLowerCase().indexOf(search) >= 0)
      || Boolean(item.instanceName && item.instanceName.toLowerCase().indexOf(search) >= 0)
  })
  if (viewMode.value === 'single') {
    if (!singleSerial.value) {
      return matched.slice(0, 1)
    }
    return matched.filter((item) => item.serial === singleSerial.value)
  }
  return matched
})

watch(viewMode, () => {
  ensureSingleSerial()
})

function loadDevices(silent: boolean): void {
  if (silent) {
    if (loading.value) {
      return
    }
  } else {
    loading.value = true
  }
  listEmulator().then((response) => {
    if (isUnmounted) {
      return
    }
    const list = response.data || []
    deviceList.value = list.filter((item) => Boolean(item && item.serial))
    lastRefreshTime.value = formatNow()
    applyQuerySerial()
    ensureSingleSerial()
  }).catch(() => {
    if (!silent) {
      modal.msgError('设备列表加载失败')
    }
  }).finally(() => {
    loading.value = false
  })
}

function restoreSessions(): void {
  listVideoSessions().then((response) => {
    if (isUnmounted) {
      return
    }
    const sessions = response.data || []
    sessions.forEach((item) => {
      if (item && item.serial && item.state && ACTIVE_STATES.indexOf(item.state) >= 0) {
        activeMap[item.serial] = true
      }
    })
  }).catch(() => {
    // 会话列表获取失败不影响页面使用
  })
}

function applyQuerySerial(): void {
  if (queryApplied) {
    return
  }
  const rawSerial = route.query.serial
  const serial = Array.isArray(rawSerial) ? rawSerial[0] : rawSerial
  if (!serial) {
    return
  }
  queryApplied = true
  singleSerial.value = serial
  const device = deviceList.value.find((item) => item.serial === serial)
  if (device && device.online) {
    activeMap[serial] = true
  }
}

function ensureSingleSerial(): void {
  if (singleSerial.value && deviceList.value.some((item) => item.serial === singleSerial.value)) {
    return
  }
  const activeDevice = deviceList.value.find((item) => isActive(item.serial))
  const fallback = activeDevice || deviceList.value[0]
  singleSerial.value = fallback ? fallback.serial : ''
}

function isActive(serial: string): boolean {
  return !!activeMap[serial]
}

function handleStart(device: MonitorDevice): void {
  if (!device.online) {
    modal.msgWarning('设备当前离线，无法开始投屏')
    return
  }
  hiddenMap[device.serial] = false
  activeMap[device.serial] = true
  if (viewMode.value === 'single') {
    singleSerial.value = device.serial
  }
}

function handleStartAll(): void {
  const targets = visibleDevices.value.filter((item) => item.online && !isActive(item.serial))
  if (targets.length === 0) {
    modal.msg('没有需要启动的在线设备')
    return
  }
  startAllLoading.value = true
  targets.forEach((item) => {
    activeMap[item.serial] = true
  })
  // 启动请求由各窗口独立发起，这里只负责释放按钮 loading
  if (startAllTimer) {
    clearTimeout(startAllTimer)
  }
  startAllTimer = setTimeout(() => {
    startAllTimer = null
    startAllLoading.value = false
  }, 600)
}

function handleStopAll(): void {
  const serials = Object.keys(activeMap).filter((serial) => activeMap[serial])
  if (serials.length === 0) {
    modal.msg('当前没有正在投屏的设备')
    return
  }
  stopAllLoading.value = true
  const tasks = serials.map((serial) => {
    activeMap[serial] = false
    return stopVideo(serial).catch(() => {
      // 忽略单设备停止失败
    })
  })
  Promise.all(tasks).finally(() => {
    stopAllLoading.value = false
    zoomedSerial.value = ''
  })
}

function handleTileStop(serial: string): void {
  activeMap[serial] = false
  if (zoomedSerial.value === serial) {
    zoomedSerial.value = ''
  }
}

function handleTileFailed(serial: string): void {
  activeMap[serial] = false
}

function handleClose(serial: string): void {
  activeMap[serial] = false
  hiddenMap[serial] = true
  if (zoomedSerial.value === serial) {
    zoomedSerial.value = ''
  }
  stopVideo(serial).catch(() => {
    // 会话可能已不存在，忽略停止失败
  })
}

function handleSingleChange(serial: string): void {
  hiddenMap[serial] = false
}

function restoreHidden(): void {
  Object.keys(hiddenMap).forEach((key) => {
    delete hiddenMap[key]
  })
}

function toggleZoom(serial: string): void {
  zoomedSerial.value = zoomedSerial.value === serial ? '' : serial
}

function startAutoRefresh(): void {
  if (refreshTimer) {
    return
  }
  refreshTimer = setInterval(() => {
    if (!document.hidden) {
      loadDevices(true)
    }
  }, 30000)
}

function stopAutoRefresh(): void {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
}

function handleVisibilityChange(): void {
  if (!document.hidden) {
    loadDevices(true)
  }
}

function formatNow(): string {
  const date = new Date()
  const pad = (num: number): string => (num < 10 ? '0' + num : '' + num)
  return pad(date.getHours()) + ':' + pad(date.getMinutes()) + ':' + pad(date.getSeconds())
}

onMounted(() => {
  loadDevices(false)
  restoreSessions()
  startAutoRefresh()
  document.addEventListener('visibilitychange', handleVisibilityChange)
})

onBeforeUnmount(() => {
  isUnmounted = true
  stopAutoRefresh()
  if (startAllTimer) {
    clearTimeout(startAllTimer)
    startAllTimer = null
  }
  document.removeEventListener('visibilitychange', handleVisibilityChange)
})
</script>

<style lang="scss" scoped>
.monitor-mirror-page {
  .refresh-tip {
    font-size: var(--font-size-xs);
    color: var(--color-muted);
  }

  .support-alert {
    margin-bottom: var(--spacing-gap);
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

    &.stat-mirroring .overview-value {
      color: var(--color-primary);
    }

    &.stat-idle .overview-value {
      color: var(--color-muted-strong);
    }
  }

  .mirror-toolbar-card {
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

    .single-select {
      width: 220px;
    }

    .filter-input {
      width: 200px;
    }

    .online-label {
      font-size: var(--font-size-sm);
      color: var(--color-text-secondary);
    }
  }

  .mirror-grid-wrap {
    min-height: 240px;
  }
}

@media (max-width: 768px) {
  .monitor-mirror-page .toolbar {
    .toolbar-left,
    .toolbar-right {
      width: 100%;
    }

    .single-select,
    .filter-input {
      width: 100%;
    }
  }
}
</style>
