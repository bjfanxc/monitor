<template>
  <div class="monitor-mirror-page">
    <el-alert
      v-if="!webCodecsSupported"
      title="当前浏览器不支持 WebCodecs API，无法播放实时视频，请使用 Chrome 或 Edge 最新版本"
      type="warning"
      :closable="false"
      show-icon
      class="support-alert"
    />

    <el-row :gutter="16" class="stat-row">
      <el-col :xs="12" :sm="12" :md="6">
        <div class="stat-card stat-total">
          <div class="stat-icon"><Cpu /></div>
          <div class="stat-meta">
            <div class="stat-label">设备总数</div>
            <div class="stat-value">{{ stats.total }}</div>
          </div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <div class="stat-card stat-online">
          <div class="stat-icon"><CircleCheck /></div>
          <div class="stat-meta">
            <div class="stat-label">在线设备</div>
            <div class="stat-value">{{ stats.online }}</div>
          </div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <div class="stat-card stat-mirroring">
          <div class="stat-icon"><Video /></div>
          <div class="stat-meta">
            <div class="stat-label">投屏中</div>
            <div class="stat-value">{{ stats.mirroring }}</div>
          </div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <div class="stat-card stat-idle">
          <div class="stat-icon"><Monitor /></div>
          <div class="stat-meta">
            <div class="stat-label">未投屏</div>
            <div class="stat-value">{{ stats.idle }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <div class="toolbar">
      <div class="toolbar-left">
        <el-radio-group v-model="viewMode" size="small">
          <el-radio-button value="multi">多窗口</el-radio-button>
          <el-radio-button value="single">单窗口</el-radio-button>
        </el-radio-group>
        <el-select
          v-if="viewMode === 'single'"
          v-model="singleSerial"
          size="small"
          class="single-select"
          popper-class="device-dark-popper"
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
          size="small"
          class="filter-input"
          placeholder="按型号或 serial 过滤"
          :prefix-icon="Search"
          clearable
        />
        <span class="online-label">仅在线</span>
        <el-switch v-model="onlineOnly" style="--el-switch-on-color: #36cfc9" />
      </div>
      <div class="toolbar-right">
        <span v-if="lastRefreshTime" class="refresh-tip">最近刷新：{{ lastRefreshTime }}</span>
        <el-button v-if="hiddenCount > 0" size="small" :icon="Eye" @click="restoreHidden">恢复已关闭窗口</el-button>
        <el-button
          v-hasPermi="['monitor:device:control']"
          type="primary"
          plain
          size="small"
          :icon="Play"
          :loading="startAllLoading"
          @click="handleStartAll"
        >全部开始</el-button>
        <el-button
          v-hasPermi="['monitor:device:control']"
          type="danger"
          plain
          size="small"
          :icon="CirclePause"
          :loading="stopAllLoading"
          @click="handleStopAll"
        >全部停止</el-button>
        <el-button type="primary" plain size="small" :icon="RefreshCw" :loading="loading" @click="loadDevices(false)">刷新</el-button>
      </div>
    </div>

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
  min-height: calc(100vh - 84px);
  padding: 16px;
  background: linear-gradient(160deg, #0b1426 0%, #101c33 55%, #0c1527 100%);
  border-radius: 8px;
  color: #d6e1f5;

  .support-alert {
    margin-bottom: 16px;
  }

  .stat-row { margin-bottom: 16px; }

  .stat-card {
    display: flex;
    align-items: center;
    padding: 18px 20px;
    margin-bottom: 16px;
    background: rgba(255, 255, 255, 0.04);
    border: 1px solid rgba(255, 255, 255, 0.08);
    border-radius: 10px;
    transition: transform 0.2s ease, border-color 0.2s ease;

    &:hover {
      transform: translateY(-2px);
      border-color: rgba(54, 207, 201, 0.5);
    }

    .stat-icon {
      display: flex;
      align-items: center;
      justify-content: center;
      width: 48px;
      height: 48px;
      margin-right: 14px;
      border-radius: 10px;

      svg { width: 24px; height: 24px; }
    }

    .stat-label { font-size: 13px; color: #8aa0c3; }
    .stat-value { margin-top: 4px; font-size: 28px; font-weight: 700; line-height: 1; }

    &.stat-total .stat-icon { color: #409eff; background: rgba(64, 158, 255, 0.14); }
    &.stat-online .stat-icon { color: #36cfc9; background: rgba(54, 207, 201, 0.14); }
    &.stat-online .stat-value { color: #36cfc9; }
    &.stat-mirroring .stat-icon { color: #9254de; background: rgba(146, 84, 222, 0.16); }
    &.stat-mirroring .stat-value { color: #b37feb; }
    &.stat-idle .stat-icon { color: #ffa940; background: rgba(255, 169, 64, 0.14); }
    &.stat-idle .stat-value { color: #ffa940; }
  }

  .toolbar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    padding: 12px 16px;
    margin-bottom: 16px;
    background: rgba(255, 255, 255, 0.03);
    border: 1px solid rgba(255, 255, 255, 0.07);
    border-radius: 10px;

    .toolbar-left,
    .toolbar-right {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 10px;
    }

    .single-select { width: 220px; }
    .filter-input { width: 200px; }
    .online-label { font-size: 13px; color: #8aa0c3; }
    .refresh-tip { font-size: 12px; color: #6b7f9f; }

    :deep(.el-input__inner) {
      color: #d6e1f5;
      background-color: rgba(255, 255, 255, 0.06);
      border-color: rgba(255, 255, 255, 0.12);
    }
    :deep(.el-input__inner::placeholder) { color: #6b7f9f; }
    :deep(.el-input__icon),
    :deep(.el-input__prefix) { color: #8aa0c3; }
    :deep(.el-select__wrapper) {
      background-color: rgba(255, 255, 255, 0.06);
      box-shadow: 0 0 0 1px rgba(255, 255, 255, 0.12) inset;
    }
  }

  .mirror-grid-wrap {
    min-height: 240px;
  }
}
</style>

<style lang="scss">
/* 弹窗挂载在 body 下，与设备管理页保持一致，避免直接进入投屏页时样式缺失 */
.device-dark-dialog {
  background: #101c33 !important;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 10px;

  .el-dialog__header { border-bottom: 1px solid rgba(255, 255, 255, 0.08); }
  .el-dialog__title { color: #eef4ff; }
  .el-dialog__headerbtn .el-dialog__close { color: #8aa0c3; }
  .el-dialog__body { color: #d6e1f5; }
}
</style>
