<template>
  <div class="mirror-tile" :class="{ active: active, zoomed: zoomed, offline: !device.online }">
    <div class="tile-header">
      <div class="tile-title">
        <Monitor />
        <span class="title-text" :title="device.model || device.instanceName">
          {{ device.model || device.instanceName || '未知设备' }}
        </span>
        <span v-if="device.vmIndex !== undefined && device.vmIndex !== null" class="instance-tag">#{{ device.vmIndex }}</span>
      </div>
      <div class="tile-tags">
        <span class="chip" :class="device.online ? 'chip-online' : 'chip-offline'">{{ device.online ? '在线' : '离线' }}</span>
        <span class="chip" :class="mirrorStateClass">{{ mirrorStateText }}</span>
        <span class="chip chip-res">{{ resolutionText }}</span>
        <span class="chip" :class="connectionClass">{{ connectionText }}</span>
      </div>
    </div>

    <div class="tile-body">
      <canvas
        v-show="active"
        ref="canvasRef"
        class="mirror-canvas"
        @pointerdown="handlePointerDown"
        @pointerup="handlePointerUp"
        @pointercancel="resetPointer"
        @contextmenu.prevent
      />

      <div v-if="!active" class="tile-placeholder">
        <Video class="placeholder-icon" />
        <div class="placeholder-main">{{ device.online ? '未开始投屏' : '设备未在线' }}</div>
        <div class="placeholder-sub">
          <span class="serial-text">{{ device.serial }}</span>
          <span v-if="device.screenResolution"> / {{ device.screenResolution }}</span>
        </div>
        <el-button
          v-if="device.online"
          v-hasPermi="['monitor:device:control']"
          size="small"
          type="primary"
          :icon="Play"
          :loading="starting"
          @click="emitStart"
        >开始投屏</el-button>
        <el-button v-else size="small" :icon="RefreshCw" @click="emit('refresh')">刷新状态</el-button>
      </div>

      <div v-if="active && errorMessage" class="video-mask error-mask">
        <TriangleAlert class="mask-icon" />
        <div class="mask-text">{{ errorMessage }}</div>
        <el-button size="small" type="warning" plain :icon="RefreshCw" @click="handleRetry">重新连接</el-button>
      </div>
      <div v-else-if="active && !firstFrame" class="video-mask">
        <LoaderCircle class="mask-icon spin" />
        <div class="mask-text">{{ loadingText }}</div>
      </div>

      <div v-if="active" class="control-bar" @pointerdown.stop @pointerup.stop @click.stop>
        <el-tooltip content="返回键" placement="top">
          <button type="button" class="ctrl-btn" :disabled="!device.online" @click="handleKey('BACK')">
            <ArrowLeft />
          </button>
        </el-tooltip>
        <el-tooltip content="Home 键" placement="top">
          <button type="button" class="ctrl-btn" :disabled="!device.online" @click="handleKey('HOME')">
            <House />
          </button>
        </el-tooltip>
        <el-tooltip content="最近任务" placement="top">
          <button type="button" class="ctrl-btn" :disabled="!device.online" @click="handleKey('RECENTS')">
            <Menu />
          </button>
        </el-tooltip>
        <el-tooltip content="输入文字" placement="top">
          <button type="button" class="ctrl-btn" :disabled="!device.online" @click="textDialogVisible = true">
            <Pencil />
          </button>
        </el-tooltip>
        <span class="ctrl-divider" />
        <span class="ctrl-tip">点击 / 滑动可直接操作设备</span>
      </div>
    </div>

    <div class="tile-footer">
      <span class="serial-text" :title="device.serial">{{ device.serial }}</span>
      <div class="footer-actions">
        <el-button v-if="active" v-hasPermi="['monitor:device:control']" size="small" type="danger" plain :icon="CirclePause" @click="handleStop">停止投屏</el-button>
        <el-button v-if="active" size="small" :icon="Maximize2" @click="emit('zoom')">{{ zoomed ? '还原' : '放大' }}</el-button>
        <el-button size="small" :icon="X" @click="emit('close')">关闭窗口</el-button>
      </div>
    </div>

    <el-dialog
      v-model="textDialogVisible"
      :title="'输入文字 - ' + device.serial"
      width="420px"
      append-to-body
      class="device-dark-dialog"
    >
      <el-input
        v-model="textValue"
        size="small"
        maxlength="200"
        placeholder="仅支持 ASCII 字母、数字和常见标点"
        @keyup.enter="submitText"
      />
      <div class="text-dialog-tip">文本将通过 adb input text 注入到当前设备，不会影响其他设备。</div>
      <template #footer>
        <el-button size="small" @click="textDialogVisible = false">取消</el-button>
        <el-button size="small" type="primary" :loading="textSubmitting" @click="submitText">发送</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  ArrowLeft,
  CirclePause,
  House,
  LoaderCircle,
  Maximize2,
  Menu,
  Monitor,
  Pencil,
  Play,
  RefreshCw,
  TriangleAlert,
  Video,
  X
} from 'lucide-vue-next'
import modal from '@/utils/modal'
import MirrorPlayer from './player.ts'
import type { PlayerConnectionState, PlayerErrorMessage, PlayerStatusMessage } from './player.ts'
import { startVideo, stopVideo, restartVideo, keyDevice, tapDevice, swipeDevice, inputDeviceText } from '@/api/monitor/mirror'
import type { MonitorDevice } from '@/api/monitor/device'

interface PointerPoint {
  x: number
  y: number
  time: number
}

const props = withDefaults(
  defineProps<{
    device: MonitorDevice
    active?: boolean
    zoomed?: boolean
    webCodecsSupported?: boolean
  }>(),
  {
    active: false,
    zoomed: false,
    webCodecsSupported: true
  }
)

const emit = defineEmits<{
  (e: 'start'): void
  (e: 'stop'): void
  (e: 'failed', message: string): void
  (e: 'close'): void
  (e: 'zoom'): void
  (e: 'refresh'): void
}>()

const STATE_TEXT: Record<string, string> = {
  STARTING: '启动中',
  RUNNING: '投屏中',
  RECONNECTING: '重连中',
  STOPPING: '停止中',
  STOPPED: '已停止',
  FAILED: '投屏异常'
}

const CONNECTION_TEXT: Record<string, string> = {
  connecting: '视频连接中',
  open: '视频已连接',
  reconnecting: '视频重连中',
  closed: '视频未连接'
}

function getErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof Error && error.message) {
    return error.message
  }
  if (typeof error === 'object' && error !== null && 'message' in error) {
    const message = (error as { message?: unknown }).message
    if (typeof message === 'string' && message) {
      return message
    }
  }
  return fallback
}

const canvasRef = ref<HTMLCanvasElement | null>(null)
let player: MirrorPlayer | null = null
let startingSession = false
let pointerStart: PointerPoint | null = null

const connection = ref<PlayerConnectionState>('closed')
const videoState = ref('')
const statusWidth = ref(0)
const statusHeight = ref(0)
const frameWidth = ref(0)
const frameHeight = ref(0)
const firstFrame = ref(false)
const errorMessage = ref('')
const starting = ref(false)
const textDialogVisible = ref(false)
const textValue = ref('')
const textSubmitting = ref(false)

const mirrorStateText = computed(() => {
  if (!props.active) {
    return '未投屏'
  }
  return STATE_TEXT[videoState.value] || '等待中'
})

const mirrorStateClass = computed(() => {
  if (!props.active) {
    return 'chip-idle'
  }
  if (videoState.value === 'RUNNING') {
    return 'chip-online'
  }
  if (videoState.value === 'FAILED') {
    return 'chip-danger'
  }
  return 'chip-warning'
})

const connectionText = computed(() => {
  if (!props.active) {
    return '视频未连接'
  }
  return CONNECTION_TEXT[connection.value] || '未知状态'
})

const connectionClass = computed(() => {
  if (connection.value === 'open') {
    return 'chip-online'
  }
  if (connection.value === 'reconnecting' || connection.value === 'connecting') {
    return 'chip-warning'
  }
  return 'chip-idle'
})

const resolutionText = computed(() => {
  if (frameWidth.value && frameHeight.value) {
    return frameWidth.value + '×' + frameHeight.value
  }
  if (statusWidth.value && statusHeight.value) {
    return statusWidth.value + '×' + statusHeight.value
  }
  return props.device.screenResolution || '--'
})

const loadingText = computed(() => {
  if (!props.webCodecsSupported) {
    return '当前浏览器不支持 WebCodecs，无法播放实时视频'
  }
  if (connection.value === 'connecting') {
    return '正在建立视频连接…'
  }
  if (connection.value === 'reconnecting') {
    return '视频连接断开，正在重连…'
  }
  if (connection.value === 'open') {
    return '已连接，等待视频关键帧…'
  }
  return '视频未连接'
})

const videoWidth = computed(() => frameWidth.value || statusWidth.value || 0)
const videoHeight = computed(() => frameHeight.value || statusHeight.value || 0)

function emitStart(): void {
  emit('start')
}

async function begin(): Promise<void> {
  if (player) {
    return
  }
  errorMessage.value = ''
  firstFrame.value = false
  statusWidth.value = 0
  statusHeight.value = 0
  frameWidth.value = 0
  frameHeight.value = 0
  videoState.value = 'STARTING'
  connection.value = 'connecting'
  if (!props.webCodecsSupported) {
    errorMessage.value = '当前浏览器不支持 WebCodecs API，请使用 Chrome 或 Edge 最新版本'
    return
  }
  starting.value = true
  startingSession = true
  createPlayer()
  try {
    await startVideo(props.device.serial)
  } catch (e) {
    const message = getErrorMessage(e, '启动投屏失败')
    starting.value = false
    startingSession = false
    if (message.indexOf('已存在') >= 0) {
      // 会话已存在（例如页面刷新后恢复），直接使用现有会话
      return
    }
    errorMessage.value = message
    destroyPlayer()
    emit('failed', message)
    return
  }
  starting.value = false
  startingSession = false
}

function end(): void {
  destroyPlayer()
  connection.value = 'closed'
  videoState.value = ''
  firstFrame.value = false
  startingSession = false
}

function createPlayer(): void {
  const canvas = canvasRef.value
  if (!canvas) {
    return
  }
  player = new MirrorPlayer({
    serial: props.device.serial,
    canvas,
    onStatus: (status) => handleStatus(status),
    onConnection: (state) => {
      connection.value = state
    },
    onError: (error) => handlePlayerError(error),
    onFrame: (frame) => {
      firstFrame.value = true
      frameWidth.value = frame.width
      frameHeight.value = frame.height
      errorMessage.value = ''
    }
  })
  player.start()
}

function destroyPlayer(): void {
  if (player) {
    player.destroy()
    player = null
  }
}

function handleStatus(status: PlayerStatusMessage): void {
  if (status.state === 'STOPPED' && startingSession) {
    // 订阅时会话尚未创建完成，忽略启动阶段快照中的 STOPPED
    return
  }
  if (status.state) {
    videoState.value = status.state
  }
  if (status.width) {
    statusWidth.value = status.width
  }
  if (status.height) {
    statusHeight.value = status.height
  }
  if (status.state === 'FAILED') {
    errorMessage.value = status.lastError || '视频会话异常，请重新连接'
  } else if (status.state === 'STOPPED' && props.active) {
    errorMessage.value = '投屏已被停止'
  }
}

function handlePlayerError(error: PlayerErrorMessage): void {
  if (!error || !error.message) {
    return
  }
  errorMessage.value = error.message
}

async function handleRetry(): Promise<void> {
  errorMessage.value = ''
  firstFrame.value = false
  destroyPlayer()
  createPlayer()
  try {
    await restartVideo(props.device.serial)
  } catch {
    // 重启失败时保留 WebSocket 重连，错误信息由播放器回调展示
  }
}

async function handleStop(): Promise<void> {
  destroyPlayer()
  connection.value = 'closed'
  videoState.value = ''
  firstFrame.value = false
  try {
    await stopVideo(props.device.serial)
  } catch {
    // 会话可能已被其他客户端停止，忽略
  }
  emit('stop')
}

function handleKey(key: string): void {
  keyDevice(props.device.serial, key).catch((e) => {
    errorMessage.value = getErrorMessage(e, '按键指令执行失败')
  })
}

function submitText(): void {
  const text = textValue.value
  if (!text) {
    modal.msgWarning('请输入要发送的文字')
    return
  }
  textSubmitting.value = true
  inputDeviceText(props.device.serial, text).then(() => {
    textSubmitting.value = false
    textDialogVisible.value = false
    textValue.value = ''
  }).catch((e) => {
    textSubmitting.value = false
    errorMessage.value = getErrorMessage(e, '文字输入失败')
  })
}

function handlePointerDown(event: PointerEvent): void {
  if (!props.active || !player) {
    return
  }
  pointerStart = {
    x: event.clientX,
    y: event.clientY,
    time: Date.now()
  }
  if (event.target instanceof Element && event.target.setPointerCapture) {
    event.target.setPointerCapture(event.pointerId)
  }
}

function handlePointerUp(event: PointerEvent): void {
  const start = pointerStart
  pointerStart = null
  if (!start || !props.active) {
    return
  }
  const dx = event.clientX - start.x
  const dy = event.clientY - start.y
  const distance = Math.sqrt(dx * dx + dy * dy)
  const duration = Date.now() - start.time
  const from = toDevicePoint(start.x, start.y)
  const to = toDevicePoint(event.clientX, event.clientY)
  if (distance < 8 && duration < 700) {
    tapDevice(props.device.serial, from.x, from.y).catch((e) => {
      errorMessage.value = getErrorMessage(e, '点击指令执行失败')
    })
    return
  }
  const swipeDuration = Math.max(50, Math.min(duration, 2000))
  swipeDevice(props.device.serial, from.x, from.y, to.x, to.y, swipeDuration).catch((e) => {
    errorMessage.value = getErrorMessage(e, '滑动指令执行失败')
  })
}

function resetPointer(): void {
  pointerStart = null
}

function toDevicePoint(clientX: number, clientY: number): { x: number; y: number } {
  const canvas = canvasRef.value
  const width = videoWidth.value || 1080
  const height = videoHeight.value || 1920
  if (!canvas) {
    return { x: 0, y: 0 }
  }
  const rect = canvas.getBoundingClientRect()
  if (!rect.width || !rect.height) {
    return { x: 0, y: 0 }
  }
  const x = ((clientX - rect.left) / rect.width) * width
  const y = ((clientY - rect.top) / rect.height) * height
  return {
    x: Math.max(0, Math.min(width, x)),
    y: Math.max(0, Math.min(height, y))
  }
}

watch(
  () => props.active,
  (value) => {
    if (value) {
      void begin()
    } else {
      end()
    }
  }
)

onMounted(() => {
  // immediate watcher 在 mounted 之前触发时 canvas ref 尚未就绪，这里补充首次启动
  if (props.active) {
    void begin()
  }
})

onBeforeUnmount(() => {
  end()
})
</script>

<style lang="scss" scoped>
.mirror-tile {
  display: flex;
  flex-direction: column;
  margin-bottom: 16px;
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 10px;
  overflow: hidden;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;

  &.active {
    border-color: rgba(54, 207, 201, 0.5);
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.35);
  }

  &.offline {
    opacity: 0.85;
  }

  &.zoomed {
    position: fixed;
    top: 24px;
    right: 24px;
    bottom: 24px;
    left: 24px;
    z-index: 2000;
    margin-bottom: 0;
    background: #0b1426;
    box-shadow: 0 20px 60px rgba(0, 0, 0, 0.6);

    .tile-body {
      flex: 1;
      min-height: 0;
      display: flex;
      align-items: center;
      justify-content: center;
      background: #000;
    }

    .mirror-canvas {
      width: auto;
      height: auto;
      max-width: 100%;
      max-height: 100%;
    }
  }

  .tile-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 10px 14px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.06);

    .tile-title {
      display: flex;
      align-items: center;
      min-width: 0;
      font-size: 14px;
      font-weight: 700;
      color: #eef4ff;

      svg { flex-shrink: 0; width: 16px; height: 16px; margin-right: 8px; color: #36cfc9; }
    }

    .title-text {
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .instance-tag {
      margin-left: 6px;
      font-size: 12px;
      font-weight: 400;
      color: #8aa0c3;
    }

    .tile-tags {
      display: flex;
      flex-shrink: 0;
      flex-wrap: wrap;
      gap: 6px;
      margin-left: 10px;
    }
  }

  .chip {
    padding: 2px 8px;
    font-size: 12px;
    line-height: 16px;
    border-radius: 10px;
    background: rgba(148, 163, 184, 0.16);
    color: #cbd5e1;
  }

  .chip-online { color: #36cfc9; background: rgba(54, 207, 201, 0.14); }
  .chip-offline { color: #94a3b8; background: rgba(148, 163, 184, 0.14); }
  .chip-warning { color: #ffa940; background: rgba(255, 169, 64, 0.14); }
  .chip-danger { color: #ff6b6b; background: rgba(255, 107, 107, 0.14); }
  .chip-idle { color: #8aa0c3; background: rgba(148, 163, 184, 0.12); }
  .chip-res { font-family: Consolas, Monaco, 'Courier New', monospace; }

  .tile-body {
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
    min-height: 220px;
    background: #05080f;
  }

  .mirror-canvas {
    display: block;
    width: 100%;
    height: auto;
    max-height: 460px;
    object-fit: contain;
    touch-action: none;
    cursor: crosshair;
  }

  .tile-placeholder {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    width: 100%;
    padding: 28px 12px;
    color: #6b7f9f;

    .placeholder-icon { width: 30px; height: 30px; margin-bottom: 8px; }
    .placeholder-main { font-size: 14px; color: #cbd5e1; }
    .placeholder-sub { margin: 4px 0 12px; font-size: 12px; }
  }

  .serial-text {
    font-family: Consolas, Monaco, 'Courier New', monospace;
    color: #7cc7ff;
    font-size: 12px;
  }

  .video-mask {
    position: absolute;
    top: 0;
    right: 0;
    bottom: 0;
    left: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: 16px;
    text-align: center;
    background: rgba(5, 8, 15, 0.68);
    color: #cbd5e1;

    .mask-icon { width: 26px; height: 26px; margin-bottom: 10px; color: #36cfc9; }
    .mask-text { font-size: 13px; line-height: 1.6; word-break: break-all; }
  }

  .error-mask {
    background: rgba(20, 8, 8, 0.78);
    .mask-icon { color: #ff6b6b; }
    .mask-text { margin-bottom: 12px; color: #ffb4b4; }
  }

  .spin {
    animation: mirror-rotate 1s linear infinite;
  }

  .control-bar {
    position: absolute;
    right: 0;
    bottom: 0;
    left: 0;
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 8px 12px;
    background: linear-gradient(180deg, rgba(5, 8, 15, 0) 0%, rgba(5, 8, 15, 0.85) 100%);

    .ctrl-btn {
      display: flex;
      align-items: center;
      justify-content: center;
      width: 30px;
      height: 30px;
      padding: 0;
      color: #d6e1f5;
      background: rgba(255, 255, 255, 0.1);
      border: 1px solid rgba(255, 255, 255, 0.14);
      border-radius: 6px;
      cursor: pointer;
      transition: background 0.2s ease;

      svg { width: 16px; height: 16px; }
      &:hover { background: rgba(54, 207, 201, 0.28); }
      &:disabled { opacity: 0.4; cursor: not-allowed; }
    }

    .ctrl-divider {
      width: 1px;
      height: 16px;
      margin: 0 4px;
      background: rgba(255, 255, 255, 0.16);
    }

    .ctrl-tip {
      font-size: 12px;
      color: #cbd5e1;
    }
  }

  .tile-footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 8px 14px;
    border-top: 1px solid rgba(255, 255, 255, 0.06);

    .footer-actions {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;

      :deep(.el-button) { margin-left: 0; }
    }
  }

  .text-dialog-tip {
    margin-top: 8px;
    font-size: 12px;
    color: #8aa0c3;
  }
}

@keyframes mirror-rotate {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}
</style>
