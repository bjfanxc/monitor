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
          <div class="stat-icon"><i class="el-icon-cpu" /></div>
          <div class="stat-meta">
            <div class="stat-label">设备总数</div>
            <div class="stat-value">{{ stats.total }}</div>
          </div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <div class="stat-card stat-online">
          <div class="stat-icon"><i class="el-icon-success" /></div>
          <div class="stat-meta">
            <div class="stat-label">在线设备</div>
            <div class="stat-value">{{ stats.online }}</div>
          </div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <div class="stat-card stat-mirroring">
          <div class="stat-icon"><i class="el-icon-video-camera" /></div>
          <div class="stat-meta">
            <div class="stat-label">投屏中</div>
            <div class="stat-value">{{ stats.mirroring }}</div>
          </div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <div class="stat-card stat-idle">
          <div class="stat-icon"><i class="el-icon-monitor" /></div>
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
          <el-radio-button label="multi">多窗口</el-radio-button>
          <el-radio-button label="single">单窗口</el-radio-button>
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
          prefix-icon="el-icon-search"
          clearable
        />
        <span class="online-label">仅在线</span>
        <el-switch v-model="onlineOnly" active-color="#36cfc9" />
      </div>
      <div class="toolbar-right">
        <span v-if="lastRefreshTime" class="refresh-tip">最近刷新：{{ lastRefreshTime }}</span>
        <el-button v-if="hiddenCount > 0" size="small" icon="el-icon-view" @click="restoreHidden">恢复已关闭窗口</el-button>
        <el-button
          type="primary"
          plain
          size="small"
          icon="el-icon-video-play"
          :loading="startAllLoading"
          v-hasPermi="['monitor:device:control']"
          @click="handleStartAll"
        >全部开始</el-button>
        <el-button
          type="danger"
          plain
          size="small"
          icon="el-icon-video-pause"
          :loading="stopAllLoading"
          v-hasPermi="['monitor:device:control']"
          @click="handleStopAll"
        >全部停止</el-button>
        <el-button type="primary" plain size="small" icon="el-icon-refresh" :loading="loading" @click="loadDevices(false)">刷新</el-button>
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

<script>
import MirrorTile from './MirrorTile'
import { isWebCodecsSupported } from './player'
import { listEmulator } from '@/api/monitor/device'
import { listVideoSessions, stopVideo } from '@/api/monitor/mirror'

const ACTIVE_STATES = ['STARTING', 'RUNNING', 'RECONNECTING']

export default {
  name: 'MonitorMirror',
  components: { MirrorTile },
  data() {
    return {
      deviceList: [],
      loading: false,
      startAllLoading: false,
      stopAllLoading: false,
      keyword: '',
      onlineOnly: false,
      viewMode: 'multi',
      singleSerial: '',
      activeMap: {},
      hiddenMap: {},
      zoomedSerial: '',
      refreshTimer: null,
      lastRefreshTime: '',
      queryApplied: false,
      webCodecsSupported: isWebCodecsSupported()
    }
  },
  computed: {
    stats() {
      let online = 0
      this.deviceList.forEach(item => {
        if (item.online) {
          online += 1
        }
      })
      const mirroring = this.deviceList.filter(item => this.isActive(item.serial)).length
      return {
        total: this.deviceList.length,
        online: online,
        mirroring: mirroring,
        idle: Math.max(0, this.deviceList.length - mirroring)
      }
    },
    hiddenCount() {
      return Object.keys(this.hiddenMap).filter(key => this.hiddenMap[key]).length
    },
    visibleDevices() {
      const keyword = this.keyword.trim().toLowerCase()
      const matched = this.deviceList.filter(item => {
        if (this.hiddenMap[item.serial] && this.viewMode !== 'single') {
          return false
        }
        if (this.onlineOnly && !item.online) {
          return false
        }
        if (!keyword) {
          return true
        }
        return (item.serial && item.serial.toLowerCase().indexOf(keyword) >= 0)
          || (item.model && item.model.toLowerCase().indexOf(keyword) >= 0)
          || (item.instanceName && item.instanceName.toLowerCase().indexOf(keyword) >= 0)
      })
      if (this.viewMode === 'single') {
        if (!this.singleSerial) {
          return matched.slice(0, 1)
        }
        return matched.filter(item => item.serial === this.singleSerial)
      }
      return matched
    }
  },
  watch: {
    viewMode() {
      this.ensureSingleSerial()
    }
  },
  created() {
    this.loadDevices(false)
    this.restoreSessions()
    this.startAutoRefresh()
    document.addEventListener('visibilitychange', this.handleVisibilityChange)
  },
  beforeDestroy() {
    this.stopAutoRefresh()
    document.removeEventListener('visibilitychange', this.handleVisibilityChange)
  },
  methods: {
    loadDevices(silent) {
      if (silent) {
        if (this.loading) {
          return
        }
      } else {
        this.loading = true
      }
      return listEmulator().then(response => {
        const list = response.data || []
        this.deviceList = list.filter(item => item && item.serial)
        this.lastRefreshTime = this.formatNow()
        this.applyQuerySerial()
        this.ensureSingleSerial()
      }).catch(() => {
        if (!silent) {
          this.$modal.msgError('设备列表加载失败')
        }
      }).finally(() => {
        this.loading = false
      })
    },
    restoreSessions() {
      listVideoSessions().then(response => {
        const sessions = response.data || []
        sessions.forEach(item => {
          if (item && item.serial && ACTIVE_STATES.indexOf(item.state) >= 0) {
            this.$set(this.activeMap, item.serial, true)
          }
        })
      }).catch(() => {
        // 会话列表获取失败不影响页面使用
      })
    },
    applyQuerySerial() {
      if (this.queryApplied) {
        return
      }
      const serial = this.$route.query.serial
      if (!serial) {
        return
      }
      this.queryApplied = true
      this.singleSerial = serial
      const device = this.deviceList.find(item => item.serial === serial)
      if (device && device.online) {
        this.$set(this.activeMap, serial, true)
      }
    },
    ensureSingleSerial() {
      if (this.singleSerial && this.deviceList.some(item => item.serial === this.singleSerial)) {
        return
      }
      const activeDevice = this.deviceList.find(item => this.isActive(item.serial))
      const fallback = activeDevice || this.deviceList[0]
      this.singleSerial = fallback ? fallback.serial : ''
    },
    isActive(serial) {
      return !!this.activeMap[serial]
    },
    handleStart(device) {
      if (!device.online) {
        this.$modal.msgWarning('设备当前离线，无法开始投屏')
        return
      }
      this.$set(this.hiddenMap, device.serial, false)
      this.$set(this.activeMap, device.serial, true)
      if (this.viewMode === 'single') {
        this.singleSerial = device.serial
      }
    },
    handleStartAll() {
      const targets = this.visibleDevices.filter(item => item.online && !this.isActive(item.serial))
      if (targets.length === 0) {
        this.$message.info('没有需要启动的在线设备')
        return
      }
      this.startAllLoading = true
      targets.forEach(item => {
        this.$set(this.activeMap, item.serial, true)
      })
      // 启动请求由各窗口独立发起，这里只负责释放按钮 loading
      setTimeout(() => {
        this.startAllLoading = false
      }, 600)
    },
    handleStopAll() {
      const serials = Object.keys(this.activeMap).filter(serial => this.activeMap[serial])
      if (serials.length === 0) {
        this.$message.info('当前没有正在投屏的设备')
        return
      }
      this.stopAllLoading = true
      const tasks = serials.map(serial => {
        this.$set(this.activeMap, serial, false)
        return stopVideo(serial).catch(() => {})
      })
      Promise.all(tasks).finally(() => {
        this.stopAllLoading = false
        this.zoomedSerial = ''
      })
    },
    handleTileStop(serial) {
      this.$set(this.activeMap, serial, false)
      if (this.zoomedSerial === serial) {
        this.zoomedSerial = ''
      }
    },
    handleTileFailed(serial) {
      this.$set(this.activeMap, serial, false)
    },
    handleClose(serial) {
      this.$set(this.activeMap, serial, false)
      this.$set(this.hiddenMap, serial, true)
      if (this.zoomedSerial === serial) {
        this.zoomedSerial = ''
      }
      stopVideo(serial).catch(() => {})
    },
    handleSingleChange(serial) {
      this.$set(this.hiddenMap, serial, false)
    },
    restoreHidden() {
      this.hiddenMap = {}
    },
    toggleZoom(serial) {
      this.zoomedSerial = this.zoomedSerial === serial ? '' : serial
    },
    startAutoRefresh() {
      if (this.refreshTimer) {
        return
      }
      this.refreshTimer = setInterval(() => {
        if (!document.hidden) {
          this.loadDevices(true)
        }
      }, 30000)
    },
    stopAutoRefresh() {
      if (this.refreshTimer) {
        clearInterval(this.refreshTimer)
        this.refreshTimer = null
      }
    },
    handleVisibilityChange() {
      if (!document.hidden) {
        this.loadDevices(true)
      }
    },
    formatNow() {
      const date = new Date()
      const pad = num => (num < 10 ? '0' + num : '' + num)
      return pad(date.getHours()) + ':' + pad(date.getMinutes()) + ':' + pad(date.getSeconds())
    }
  }
}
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
      font-size: 24px;
      border-radius: 10px;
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

    ::v-deep .el-input__inner {
      color: #d6e1f5;
      background-color: rgba(255, 255, 255, 0.06);
      border-color: rgba(255, 255, 255, 0.12);
    }
    ::v-deep .el-input__inner::placeholder { color: #6b7f9f; }
    ::v-deep .el-input__icon,
    ::v-deep .el-input__prefix { color: #8aa0c3; }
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
