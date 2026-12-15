<template>
  <div class="mirror-tile" :class="{ active: active, zoomed: zoomed, offline: !device.online }">
    <div class="tile-header">
      <div class="tile-title">
        <i class="el-icon-monitor" />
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
        ref="canvas"
        class="mirror-canvas"
        v-show="active"
        @pointerdown="handlePointerDown"
        @pointerup="handlePointerUp"
        @pointercancel="resetPointer"
        @contextmenu.prevent
      />

      <div v-if="!active" class="tile-placeholder">
        <i class="el-icon-video-camera" />
        <div class="placeholder-main">{{ device.online ? '未开始投屏' : '设备未在线' }}</div>
        <div class="placeholder-sub">
          <span class="serial-text">{{ device.serial }}</span>
          <span v-if="device.screenResolution"> / {{ device.screenResolution }}</span>
        </div>
        <el-button
          v-if="device.online"
          size="small"
          type="primary"
          icon="el-icon-video-play"
          :loading="starting"
          v-hasPermi="['monitor:device:control']"
          @click="emitStart"
        >开始投屏</el-button>
        <el-button v-else size="small" icon="el-icon-refresh" @click="$emit('refresh')">刷新状态</el-button>
      </div>

      <div v-if="active && errorMessage" class="video-mask error-mask">
        <i class="el-icon-warning-outline" />
        <div class="mask-text">{{ errorMessage }}</div>
        <el-button size="mini" type="warning" plain icon="el-icon-refresh-right" @click="handleRetry">重新连接</el-button>
      </div>
      <div v-else-if="active && !firstFrame" class="video-mask">
        <i class="el-icon-loading" />
        <div class="mask-text">{{ loadingText }}</div>
      </div>

      <div v-if="active" class="control-bar" @pointerdown.stop @pointerup.stop @click.stop>
        <el-tooltip content="返回键" placement="top">
          <button type="button" class="ctrl-btn" :disabled="!device.online" @click="handleKey('BACK')">
            <i class="el-icon-back" />
          </button>
        </el-tooltip>
        <el-tooltip content="Home 键" placement="top">
          <button type="button" class="ctrl-btn" :disabled="!device.online" @click="handleKey('HOME')">
            <i class="el-icon-house" />
          </button>
        </el-tooltip>
        <el-tooltip content="最近任务" placement="top">
          <button type="button" class="ctrl-btn" :disabled="!device.online" @click="handleKey('RECENTS')">
            <i class="el-icon-menu" />
          </button>
        </el-tooltip>
        <el-tooltip content="输入文字" placement="top">
          <button type="button" class="ctrl-btn" :disabled="!device.online" @click="textDialogVisible = true">
            <i class="el-icon-edit-outline" />
          </button>
        </el-tooltip>
        <span class="ctrl-divider" />
        <span class="ctrl-tip">点击 / 滑动可直接操作设备</span>
      </div>
    </div>

    <div class="tile-footer">
      <span class="serial-text" :title="device.serial">{{ device.serial }}</span>
      <div class="footer-actions">
        <el-button v-if="active" size="mini" type="danger" plain icon="el-icon-video-pause" v-hasPermi="['monitor:device:control']" @click="handleStop">停止投屏</el-button>
        <el-button v-if="active" size="mini" icon="el-icon-full-screen" @click="$emit('zoom')">{{ zoomed ? '还原' : '放大' }}</el-button>
        <el-button size="mini" icon="el-icon-close" @click="$emit('close')">关闭窗口</el-button>
      </div>
    </div>

    <el-dialog
      :title="'输入文字 - ' + device.serial"
      :visible.sync="textDialogVisible"
      width="420px"
      append-to-body
      custom-class="device-dark-dialog"
    >
      <el-input
        v-model="textValue"
        size="small"
        maxlength="200"
        placeholder="仅支持 ASCII 字母、数字和常见标点"
        @keyup.enter.native="submitText"
      />
      <div class="text-dialog-tip">文本将通过 adb input text 注入到当前设备，不会影响其他设备。</div>
      <div slot="footer">
        <el-button size="small" @click="textDialogVisible = false">取消</el-button>
        <el-button size="small" type="primary" :loading="textSubmitting" @click="submitText">发送</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import MirrorPlayer from './player'
import { startVideo, stopVideo, restartVideo, keyDevice, tapDevice, swipeDevice, inputDeviceText } from '@/api/monitor/mirror'

const STATE_TEXT = {
  STARTING: '启动中',
  RUNNING: '投屏中',
  RECONNECTING: '重连中',
  STOPPING: '停止中',
  STOPPED: '已停止',
  FAILED: '投屏异常'
}

const CONNECTION_TEXT = {
  connecting: '视频连接中',
  open: '视频已连接',
  reconnecting: '视频重连中',
  closed: '视频未连接'
}

export default {
  name: 'MirrorTile',
  props: {
    device: {
      type: Object,
      required: true
    },
    active: {
      type: Boolean,
      default: false
    },
    zoomed: {
      type: Boolean,
      default: false
    },
    webCodecsSupported: {
      type: Boolean,
      default: true
    }
  },
  data() {
    return {
      player: null,
      connection: 'closed',
      videoState: '',
      statusWidth: 0,
      statusHeight: 0,
      frameWidth: 0,
      frameHeight: 0,
      firstFrame: false,
      errorMessage: '',
      starting: false,
      startingSession: false,
      pointerStart: null,
      textDialogVisible: false,
      textValue: '',
      textSubmitting: false
    }
  },
  computed: {
    mirrorStateText() {
      if (!this.active) {
        return '未投屏'
      }
      return STATE_TEXT[this.videoState] || '等待中'
    },
    mirrorStateClass() {
      if (!this.active) {
        return 'chip-idle'
      }
      if (this.videoState === 'RUNNING') {
        return 'chip-online'
      }
      if (this.videoState === 'FAILED') {
        return 'chip-danger'
      }
      return 'chip-warning'
    },
    connectionText() {
      if (!this.active) {
        return '视频未连接'
      }
      return CONNECTION_TEXT[this.connection] || '未知状态'
    },
    connectionClass() {
      if (this.connection === 'open') {
        return 'chip-online'
      }
      if (this.connection === 'reconnecting' || this.connection === 'connecting') {
        return 'chip-warning'
      }
      return 'chip-idle'
    },
    resolutionText() {
      if (this.frameWidth && this.frameHeight) {
        return this.frameWidth + '×' + this.frameHeight
      }
      if (this.statusWidth && this.statusHeight) {
        return this.statusWidth + '×' + this.statusHeight
      }
      return this.device.screenResolution || '--'
    },
    loadingText() {
      if (!this.webCodecsSupported) {
        return '当前浏览器不支持 WebCodecs，无法播放实时视频'
      }
      if (this.connection === 'connecting') {
        return '正在建立视频连接…'
      }
      if (this.connection === 'reconnecting') {
        return '视频连接断开，正在重连…'
      }
      if (this.connection === 'open') {
        return '已连接，等待视频关键帧…'
      }
      return '视频未连接'
    },
    videoWidth() {
      return this.frameWidth || this.statusWidth || 0
    },
    videoHeight() {
      return this.frameHeight || this.statusHeight || 0
    }
  },
  watch: {
    active(value) {
      if (value) {
        this.begin()
      } else {
        this.end()
      }
    }
  },
  mounted() {
    // immediate watcher 在 mounted 之前触发时 canvas ref 尚未就绪，这里补充首次启动
    if (this.active) {
      this.begin()
    }
  },
  beforeDestroy() {
    this.end()
  },
  methods: {
    emitStart() {
      this.$emit('start')
    },
    async begin() {
      if (this.player) {
        return
      }
      this.errorMessage = ''
      this.firstFrame = false
      this.statusWidth = 0
      this.statusHeight = 0
      this.frameWidth = 0
      this.frameHeight = 0
      this.videoState = 'STARTING'
      this.connection = 'connecting'
      if (!this.webCodecsSupported) {
        this.errorMessage = '当前浏览器不支持 WebCodecs API，请使用 Chrome 或 Edge 最新版本'
        return
      }
      this.starting = true
      this.startingSession = true
      this.createPlayer()
      try {
        await startVideo(this.device.serial)
      } catch (e) {
        const message = (e && e.message) || '启动投屏失败'
        this.starting = false
        this.startingSession = false
        if (message.indexOf('已存在') >= 0) {
          // 会话已存在（例如页面刷新后恢复），直接使用现有会话
          return
        }
        this.errorMessage = message
        this.destroyPlayer()
        this.$emit('failed', message)
        return
      }
      this.starting = false
      this.startingSession = false
    },
    end() {
      this.destroyPlayer()
      this.connection = 'closed'
      this.videoState = ''
      this.firstFrame = false
      this.startingSession = false
    },
    createPlayer() {
      const canvas = this.$refs.canvas
      if (!canvas) {
        return
      }
      this.player = new MirrorPlayer({
        serial: this.device.serial,
        canvas,
        onStatus: status => this.handleStatus(status),
        onConnection: state => {
          this.connection = state
        },
        onError: error => this.handlePlayerError(error),
        onFrame: frame => {
          this.firstFrame = true
          this.frameWidth = frame.width
          this.frameHeight = frame.height
          this.errorMessage = ''
        }
      })
      this.player.start()
    },
    destroyPlayer() {
      if (this.player) {
        this.player.destroy()
        this.player = null
      }
    },
    handleStatus(status) {
      if (status.state === 'STOPPED' && this.startingSession) {
        // 订阅时会话尚未创建完成，忽略启动阶段快照中的 STOPPED
        return
      }
      if (status.state) {
        this.videoState = status.state
      }
      if (status.width) {
        this.statusWidth = status.width
      }
      if (status.height) {
        this.statusHeight = status.height
      }
      if (status.state === 'FAILED') {
        this.errorMessage = status.lastError || '视频会话异常，请重新连接'
      } else if (status.state === 'STOPPED' && this.active) {
        this.errorMessage = '投屏已被停止'
      }
    },
    handlePlayerError(error) {
      if (!error || !error.message) {
        return
      }
      this.errorMessage = error.message
    },
    async handleRetry() {
      this.errorMessage = ''
      this.firstFrame = false
      this.destroyPlayer()
      this.createPlayer()
      try {
        await restartVideo(this.device.serial)
      } catch (e) {
        // 重启失败时保留 WebSocket 重连，错误信息由播放器回调展示
      }
    },
    async handleStop() {
      this.destroyPlayer()
      this.connection = 'closed'
      this.videoState = ''
      this.firstFrame = false
      try {
        await stopVideo(this.device.serial)
      } catch (e) {
        // 会话可能已被其他客户端停止，忽略
      }
      this.$emit('stop')
    },
    handleKey(key) {
      keyDevice(this.device.serial, key).catch(e => {
        this.errorMessage = (e && e.message) || '按键指令执行失败'
      })
    },
    submitText() {
      const text = this.textValue
      if (!text) {
        this.$message.warning('请输入要发送的文字')
        return
      }
      this.textSubmitting = true
      inputDeviceText(this.device.serial, text).then(() => {
        this.textSubmitting = false
        this.textDialogVisible = false
        this.textValue = ''
      }).catch(e => {
        this.textSubmitting = false
        this.errorMessage = (e && e.message) || '文字输入失败'
      })
    },
    handlePointerDown(event) {
      if (!this.active || !this.player) {
        return
      }
      this.pointerStart = {
        x: event.clientX,
        y: event.clientY,
        time: Date.now()
      }
      if (event.target.setPointerCapture) {
        event.target.setPointerCapture(event.pointerId)
      }
    },
    handlePointerUp(event) {
      const start = this.pointerStart
      this.pointerStart = null
      if (!start || !this.active) {
        return
      }
      const dx = event.clientX - start.x
      const dy = event.clientY - start.y
      const distance = Math.sqrt(dx * dx + dy * dy)
      const duration = Date.now() - start.time
      const from = this.toDevicePoint(start.x, start.y)
      const to = this.toDevicePoint(event.clientX, event.clientY)
      if (distance < 8 && duration < 700) {
        tapDevice(this.device.serial, from.x, from.y).catch(e => {
          this.errorMessage = (e && e.message) || '点击指令执行失败'
        })
        return
      }
      const swipeDuration = Math.max(50, Math.min(duration, 2000))
      swipeDevice(this.device.serial, from.x, from.y, to.x, to.y, swipeDuration).catch(e => {
        this.errorMessage = (e && e.message) || '滑动指令执行失败'
      })
    },
    resetPointer() {
      this.pointerStart = null
    },
    toDevicePoint(clientX, clientY) {
      const canvas = this.$refs.canvas
      const width = this.videoWidth || 1080
      const height = this.videoHeight || 1920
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
  }
}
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

      i { margin-right: 8px; color: #36cfc9; }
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

    i { font-size: 30px; margin-bottom: 8px; }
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

    i { font-size: 26px; margin-bottom: 10px; color: #36cfc9; }
    .mask-text { font-size: 13px; line-height: 1.6; word-break: break-all; }
  }

  .error-mask {
    background: rgba(20, 8, 8, 0.78);
    i { color: #ff6b6b; }
    .mask-text { margin-bottom: 12px; color: #ffb4b4; }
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

      ::v-deep .el-button { margin-left: 0; }
    }
  }

  .text-dialog-tip {
    margin-top: 8px;
    font-size: 12px;
    color: #8aa0c3;
  }
}
</style>
