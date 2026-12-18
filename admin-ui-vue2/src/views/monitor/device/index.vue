<template>
  <div class="monitor-device-page">
    <!-- 顶部统计区域 -->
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
        <div class="stat-card stat-offline">
          <div class="stat-icon"><i class="el-icon-remove-outline" /></div>
          <div class="stat-meta">
            <div class="stat-label">离线设备</div>
            <div class="stat-value">{{ stats.offline }}</div>
          </div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <div class="stat-card stat-abnormal">
          <div class="stat-icon"><i class="el-icon-warning-outline" /></div>
          <div class="stat-meta">
            <div class="stat-label">异常设备</div>
            <div class="stat-value">{{ stats.abnormal }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 工具栏 -->
    <div class="toolbar">
      <div class="toolbar-left">
        <el-select v-model="statusFilter" size="small" class="filter-select" popper-class="device-dark-popper" placeholder="在线状态">
          <el-option label="全部状态" value="" />
          <el-option label="在线" value="online" />
          <el-option label="离线" value="offline" />
          <el-option label="异常" value="abnormal" />
        </el-select>
        <el-input
          v-model="modelKeyword"
          size="small"
          class="filter-input"
          placeholder="按设备型号搜索"
          prefix-icon="el-icon-search"
          clearable
          @keyup.enter.native="handleQuery"
          @clear="handleQuery"
        />
        <el-button type="primary" size="small" icon="el-icon-search" @click="handleQuery">搜索</el-button>
      </div>
      <div class="toolbar-right">
        <span class="refresh-tip" v-if="lastRefreshTime">最近刷新：{{ lastRefreshTime }}</span>
        <span class="auto-label">定时刷新</span>
        <el-switch v-model="autoRefresh" active-color="#36cfc9" @change="toggleAutoRefresh" />
        <el-select v-model="refreshInterval" size="small" class="interval-select" popper-class="device-dark-popper" @change="restartTimer">
          <el-option v-for="opt in intervalOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
        <el-button type="success" plain size="small" icon="el-icon-video-play" :loading="startAllLoading" v-hasPermi="['monitor:device:control']" @click="handleStartAll">一键启动全部</el-button>
        <el-button type="primary" plain size="small" icon="el-icon-refresh" :loading="loading" @click="getList(false)">手动刷新</el-button>
      </div>
    </div>

    <!-- 设备卡片列表 -->
    <div v-loading="loading" class="device-grid-wrap">
      <el-empty v-if="!loading && filteredList.length === 0" description="暂无匹配的设备" />
      <el-row v-else :gutter="16">
        <el-col v-for="row in filteredList" :key="row.serial" :xs="24" :sm="12" :lg="8" :xl="6">
          <div class="device-card" :class="[statusOf(row), { booting: row.state === 'booting' }]">
            <div class="card-header">
              <div class="device-name">
                <i class="el-icon-cellphone" />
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
                <el-button size="mini" icon="el-icon-view" v-hasPermi="['monitor:device:query']" @click="handleDetail(row)">详情</el-button>
              </el-tooltip>
              <el-tooltip v-if="!row.processStarted" content="启动 MuMu 模拟器实例" placement="top">
                <el-button size="mini" type="primary" icon="el-icon-video-play" :loading="isActionLoading(row.serial, 'start')" v-hasPermi="['monitor:device:control']" @click="handleStart(row)">启动</el-button>
              </el-tooltip>
              <template v-else>
                <el-tooltip content="关闭 MuMu 模拟器进程（整个模拟器将退出）" placement="top">
                  <el-button size="mini" type="danger" plain icon="el-icon-switch-button" :loading="isActionLoading(row.serial, 'shutdown')" v-hasPermi="['monitor:device:control']" @click="handleShutdown(row)">关闭</el-button>
                </el-tooltip>
                <el-tooltip content="重启 MuMu 模拟器进程（完全关闭后重新启动）" placement="top">
                  <el-button size="mini" type="warning" plain icon="el-icon-refresh" :loading="isActionLoading(row.serial, 'restartEmu')" v-hasPermi="['monitor:device:control']" @click="handleRestartEmu(row)">进程重启</el-button>
                </el-tooltip>
              </template>
              <el-tooltip content="获取截图" placement="top">
                <el-button size="mini" icon="el-icon-camera" :disabled="!row.online" :loading="isActionLoading(row.serial, 'screenshot')" v-hasPermi="['monitor:device:query']" @click="handleScreenshot(row)">截图</el-button>
              </el-tooltip>
              <el-tooltip content="重启 Android 系统（adb reboot，模拟器进程不退出）" placement="top">
                <el-button size="mini" type="warning" plain icon="el-icon-refresh-right" :disabled="!row.online" :loading="isActionLoading(row.serial, 'reboot')" v-hasPermi="['monitor:device:control']" @click="handleReboot(row)">系统重启</el-button>
              </el-tooltip>
              <el-tooltip content="安装 APK" placement="top">
                <el-button size="mini" type="success" plain icon="el-icon-upload2" :disabled="!row.online" v-hasPermi="['monitor:device:control']" @click="openInstall(row)">安装</el-button>
              </el-tooltip>
              <el-tooltip content="打开实时投屏页面" placement="top">
                <span class="placeholder-btn-wrap">
                  <el-button size="mini" type="primary" plain icon="el-icon-video-camera" :disabled="!row.online" v-hasPermi="['monitor:device:control']" @click="handleMirror(row)">投屏</el-button>
                </span>
              </el-tooltip>
              <el-tooltip content="刷新该设备状态" placement="top">
                <el-button size="mini" icon="el-icon-refresh" circle :loading="isActionLoading(row.serial, 'refresh')" @click="refreshOne(row)" />
              </el-tooltip>
            </div>
          </div>
        </el-col>
      </el-row>
    </div>

    <!-- 预留：实时日志区域 -->
    <div class="log-panel">
      <div class="log-panel-header">
        <span class="log-title"><i class="el-icon-document-copy" /> 实时日志</span>
        <el-tag size="mini" type="info" effect="dark">预留区域</el-tag>
      </div>
      <div class="log-panel-body">
        <i class="el-icon-reading log-empty-icon" />
        <span class="log-empty-text">实时日志通道预留中，后续将在此展示设备任务与 ADB 执行日志</span>
      </div>
    </div>

    <!-- 设备详情弹窗 -->
    <el-dialog title="设备详情" :visible.sync="detailOpen" width="560px" custom-class="device-dark-dialog" append-to-body>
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
      <div slot="footer">
        <el-button size="small" @click="detailOpen = false">关 闭</el-button>
      </div>
    </el-dialog>

    <!-- 设备截图弹窗 -->
    <el-dialog :title="'设备截图 - ' + shotSerial" :visible.sync="shotOpen" width="640px" custom-class="device-dark-dialog" append-to-body @closed="revokeShotUrl">
      <div v-loading="shotLoading" class="shot-wrap">
        <img v-if="shotUrl" :src="shotUrl" alt="设备截图" class="shot-img" />
      </div>
      <div slot="footer">
        <el-button size="small" @click="shotOpen = false">关 闭</el-button>
      </div>
    </el-dialog>

    <!-- 安装 APK 弹窗 -->
    <el-dialog :title="'安装 APK - ' + installSerial" :visible.sync="installOpen" width="520px" custom-class="device-dark-dialog" append-to-body @closed="resetUpload">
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
        <i class="el-icon-upload" />
        <div class="el-upload__text">将 APK 文件拖到此处，或<em>点击选择</em></div>
        <div slot="tip" class="el-upload__tip">仅支持 .apk 文件，安装过程异步执行，请勿重复提交</div>
      </el-upload>
      <div slot="footer">
        <el-button size="small" @click="installOpen = false">取 消</el-button>
        <el-button size="small" type="primary" :loading="installLoading" :disabled="!uploadFile" @click="submitInstall">开始安装</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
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

export default {
  name: 'MonitorDevice',
  data() {
    return {
      deviceList: [],
      loading: false,
      backgroundLoading: false,
      statusFilter: '',
      modelKeyword: '',
      autoRefresh: true,
      refreshInterval: 30000,
      intervalOptions: [
        { label: '10 秒', value: 10000 },
        { label: '30 秒', value: 30000 },
        { label: '60 秒', value: 60000 }
      ],
      refreshTimer: null,
      actionLoading: {},
      startAllLoading: false,
      lastRefreshTime: '',
      // 详情弹窗
      detailOpen: false,
      detailLoading: false,
      detailData: null,
      // 截图弹窗
      shotOpen: false,
      shotLoading: false,
      shotUrl: '',
      shotSerial: '',
      // 安装弹窗
      installOpen: false,
      installSerial: '',
      installLoading: false,
      uploadFile: null,
      fileList: []
    }
  },
  computed: {
    filteredList() {
      const keyword = this.modelKeyword.trim().toLowerCase()
      return this.deviceList.filter(item => {
        const matchStatus = !this.statusFilter || this.statusOf(item) === this.statusFilter
        const matchModel = !keyword
          || (item.model && item.model.toLowerCase().includes(keyword))
          || (item.instanceName && item.instanceName.toLowerCase().includes(keyword))
        return matchStatus && matchModel
      })
    },
    stats() {
      const stats = { total: this.deviceList.length, online: 0, offline: 0, abnormal: 0 }
      this.deviceList.forEach(item => {
        const status = this.statusOf(item)
        // booting(启动中)、stopped(已停止) 统一计入离线统计
        if (status === 'online' || status === 'abnormal') {
          stats[status] += 1
        } else {
          stats.offline += 1
        }
      })
      return stats
    }
  },
  created() {
    this.getList(false)
    this.startTimer()
    document.addEventListener('visibilitychange', this.handleVisibilityChange)
  },
  beforeDestroy() {
    this.stopTimer()
    document.removeEventListener('visibilitychange', this.handleVisibilityChange)
    this.revokeShotUrl()
  },
  methods: {
    // 在线：state=device；异常：unauthorized；其余视为离线
    statusOf(row) {
      if (row.online) {
        return 'online'
      }
      return row.state === 'unauthorized' ? 'abnormal' : 'offline'
    },
    statusText(row) {
      if (row.online) {
        return '在线'
      }
      const stateMap = {
        stopped: '已停止',
        booting: '启动中',
        absent: '未连接',
        unauthorized: '未授权',
        offline: '离线'
      }
      return stateMap[row.state] || '离线'
    },
    actionKey(serial, action) {
      return serial + ':' + action
    },
    isActionLoading(serial, action) {
      return !!this.actionLoading[this.actionKey(serial, action)]
    },
    setActionLoading(serial, action, loading) {
      this.$set(this.actionLoading, this.actionKey(serial, action), loading)
    },
    formatNow() {
      const date = new Date()
      const pad = num => (num < 10 ? '0' + num : '' + num)
      return pad(date.getHours()) + ':' + pad(date.getMinutes()) + ':' + pad(date.getSeconds())
    },
    // 加载设备列表，silent=true 为定时刷新（不显示整页遮罩）
    getList(silent) {
      if (silent) {
        if (this.backgroundLoading) {
          return
        }
        this.backgroundLoading = true
      } else {
        this.loading = true
      }
      listEmulator().then(response => {
        this.deviceList = response.data || []
        this.lastRefreshTime = this.formatNow()
      }).catch(() => {
        if (!silent) {
          this.$modal.msgError('设备列表加载失败')
        }
      }).finally(() => {
        this.loading = false
        this.backgroundLoading = false
      })
    },
    handleQuery() {
      // 前端筛选，无需重新请求；保留方法便于后续扩展为服务端筛选
    },
    startTimer() {
      if (this.autoRefresh && !this.refreshTimer) {
        this.refreshTimer = setInterval(() => {
          if (!document.hidden) {
            this.getList(true)
          }
        }, this.refreshInterval)
      }
    },
    stopTimer() {
      if (this.refreshTimer) {
        clearInterval(this.refreshTimer)
        this.refreshTimer = null
      }
    },
    restartTimer() {
      this.stopTimer()
      this.startTimer()
    },
    toggleAutoRefresh(val) {
      if (val) {
        this.startTimer()
      } else {
        this.stopTimer()
      }
    },
    handleVisibilityChange() {
      if (document.hidden) {
        return
      }
      // 从后台切回时立即刷新一次
      this.getList(true)
    },
    // 单台卡片状态刷新：MuMu 进程状态以实例列表为准，静默刷新全量列表
    refreshOne(row) {
      this.setActionLoading(row.serial, 'refresh', true)
      listEmulator().then(response => {
        this.deviceList = response.data || []
        this.lastRefreshTime = this.formatNow()
        this.$modal.msgSuccess('实例 #' + row.vmIndex + ' 状态已刷新：' + this.statusText(row))
      }).catch(() => {
        this.$modal.msgError('设备状态刷新失败')
      }).finally(() => {
        this.setActionLoading(row.serial, 'refresh', false)
      })
    },
    handleDetail(row) {
      this.detailOpen = true
      this.detailLoading = true
      this.detailData = null
      // 离线/已停止实例无法执行 adb 详情命令，直接使用列表已采集的数据展示
      if (!row.online) {
        this.detailData = Object.assign({}, row)
        this.detailLoading = false
        return
      }
      getDeviceInfo(row.serial).then(response => {
        this.detailData = response.data
      }).catch(() => {
        this.$modal.msgError('设备详情获取失败')
      }).finally(() => {
        this.detailLoading = false
      })
    },
    handleMirror(row) {
      this.$router.push({ path: '/monitor/mirror', query: { serial: row.serial } })
    },
    handleScreenshot(row) {
      this.setActionLoading(row.serial, 'screenshot', true)
      this.shotSerial = row.serial
      this.shotOpen = true
      this.shotLoading = true
      this.revokeShotUrl()
      getDeviceScreenshot(row.serial).then(blob => {
        this.shotUrl = URL.createObjectURL(blob)
      }).catch(() => {
        this.shotOpen = false
        this.$modal.msgError('设备截图获取失败')
      }).finally(() => {
        this.shotLoading = false
        this.setActionLoading(row.serial, 'screenshot', false)
      })
    },
    revokeShotUrl() {
      if (this.shotUrl) {
        URL.revokeObjectURL(this.shotUrl)
        this.shotUrl = ''
      }
    },
    handleReboot(row) {
      this.$modal.confirm('确认向设备 ' + row.serial + ' 下发 Android 系统重启指令？重启期间设备将短暂离线（MuMu 模拟器进程不会退出）。').then(() => {
        this.setActionLoading(row.serial, 'reboot', true)
        return rebootDevice(row.serial)
      }).then(() => {
        this.$modal.msgSuccess('Android 重启指令已下发，设备稍后将自动恢复在线')
        setTimeout(() => this.getList(true), 5000)
      }).catch(() => {
        // 用户取消或请求失败，失败提示已由请求拦截器统一处理
      }).finally(() => {
        this.setActionLoading(row.serial, 'reboot', false)
      })
    },
    // 启动 MuMu 实例（进程级）
    handleStart(row) {
      this.$modal.confirm('确认启动 MuMu 实例 #' + row.vmIndex + '（' + (row.instanceName || '') + '）？启动约需 10-30 秒，状态将自动刷新。').then(() => {
        this.setActionLoading(row.serial, 'start', true)
        return startEmulator(row.vmIndex)
      }).then(() => {
        this.$modal.msgSuccess('实例 #' + row.vmIndex + ' 启动指令已下发')
        this.scheduleRefresh()
      }).catch(() => {}).finally(() => {
        this.setActionLoading(row.serial, 'start', false)
      })
    },
    // 关闭 MuMu 实例（进程级，区别于 Android 系统重启）
    handleShutdown(row) {
      this.$modal.confirm('确认关闭 MuMu 实例 #' + row.vmIndex + '？该操作会结束整个模拟器进程，ADB 连接将断开。').then(() => {
        this.setActionLoading(row.serial, 'shutdown', true)
        return shutdownEmulator(row.vmIndex)
      }).then(() => {
        this.$modal.msgSuccess('实例 #' + row.vmIndex + ' 关闭指令已下发')
        this.scheduleRefresh()
      }).catch(() => {}).finally(() => {
        this.setActionLoading(row.serial, 'shutdown', false)
      })
    },
    // 重启 MuMu 实例（进程级重启）
    handleRestartEmu(row) {
      this.$modal.confirm('确认重启 MuMu 实例 #' + row.vmIndex + '？模拟器进程将完全关闭并重新启动。').then(() => {
        this.setActionLoading(row.serial, 'restartEmu', true)
        return restartEmulator(row.vmIndex)
      }).then(() => {
        this.$modal.msgSuccess('实例 #' + row.vmIndex + ' 重启指令已下发')
        this.scheduleRefresh()
      }).catch(() => {}).finally(() => {
        this.setActionLoading(row.serial, 'restartEmu', false)
      })
    },
    // 一键启动全部未运行实例（后端异步逐个下发）
    handleStartAll() {
      this.$modal.confirm('确认一键启动全部未运行的 MuMu 实例？批量启动任务将在后台异步执行。').then(() => {
        this.startAllLoading = true
        return startAllEmulator()
      }).then(() => {
        this.$modal.msgSuccess('批量启动任务已提交，实例将陆续上线')
        this.scheduleRefresh()
      }).catch(() => {}).finally(() => {
        this.startAllLoading = false
      })
    },
    // 电源操作后安排两次静默刷新，配合定时刷新跟踪启动/关闭进度
    scheduleRefresh() {
      setTimeout(() => this.getList(true), 5000)
      setTimeout(() => this.getList(true), 15000)
    },
    openInstall(row) {
      this.installSerial = row.serial
      this.installOpen = true
    },
    handleUploadChange(file, fileList) {
      this.fileList = fileList.slice(-1)
      this.uploadFile = file.raw
    },
    handleUploadRemove() {
      this.fileList = []
      this.uploadFile = null
    },
    handleUploadExceed() {
      this.$modal.msgWarning('只能上传一个 APK 文件，请先移除已选文件')
    },
    resetUpload() {
      this.uploadFile = null
      this.fileList = []
      this.installLoading = false
      if (this.$refs.apkUpload) {
        this.$refs.apkUpload.clearFiles()
      }
    },
    submitInstall() {
      if (!this.uploadFile) {
        this.$modal.msgWarning('请先选择 APK 文件')
        return
      }
      const formData = new FormData()
      formData.append('file', this.uploadFile)
      this.installLoading = true
      installDeviceApk(this.installSerial, formData).then(() => {
        this.$modal.msgSuccess('APK 安装任务已提交，可稍后在设备上查看安装结果')
        this.installOpen = false
      }).catch(() => {
        this.$modal.msgError('APK 安装任务提交失败')
      }).finally(() => {
        this.installLoading = false
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.monitor-device-page {
  min-height: calc(100vh - 84px);
  padding: 16px;
  background: linear-gradient(160deg, #0b1426 0%, #101c33 55%, #0c1527 100%);
  border-radius: 8px;
  color: #d6e1f5;

  .stat-row {
    margin-bottom: 16px;
  }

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

    .stat-label {
      font-size: 13px;
      color: #8aa0c3;
    }

    .stat-value {
      margin-top: 4px;
      font-size: 28px;
      font-weight: 700;
      line-height: 1;
    }

    &.stat-total .stat-icon { color: #409eff; background: rgba(64, 158, 255, 0.14); }
    &.stat-online .stat-icon { color: #36cfc9; background: rgba(54, 207, 201, 0.14); }
    &.stat-online .stat-value { color: #36cfc9; }
    &.stat-offline .stat-icon { color: #94a3b8; background: rgba(148, 163, 184, 0.14); }
    &.stat-offline .stat-value { color: #cbd5e1; }
    &.stat-abnormal .stat-icon { color: #ffa940; background: rgba(255, 169, 64, 0.14); }
    &.stat-abnormal .stat-value { color: #ffa940; }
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
      align-items: center;
      flex-wrap: wrap;
      gap: 10px;
    }

    .filter-select { width: 130px; }
    .filter-input { width: 220px; }
    .interval-select { width: 110px; }
    .auto-label { font-size: 13px; color: #8aa0c3; }
    .refresh-tip { font-size: 12px; color: #6b7f9f; margin-right: 4px; }

    ::v-deep .el-input__inner {
      color: #d6e1f5;
      background-color: rgba(255, 255, 255, 0.06);
      border-color: rgba(255, 255, 255, 0.12);
    }
    ::v-deep .el-input__inner::placeholder { color: #6b7f9f; }
    ::v-deep .el-input__icon,
    ::v-deep .el-input__prefix { color: #8aa0c3; }
  }

  .device-grid-wrap {
    min-height: 200px;
  }

  .device-card {
    padding: 16px;
    margin-bottom: 16px;
    background: rgba(255, 255, 255, 0.04);
    border: 1px solid rgba(255, 255, 255, 0.08);
    border-left: 4px solid #64748b;
    border-radius: 10px;
    transition: transform 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;

    &:hover {
      transform: translateY(-3px);
      box-shadow: 0 8px 24px rgba(0, 0, 0, 0.35);
    }

    &.online { border-left-color: #36cfc9; }
    &.offline { border-left-color: #64748b; }
    &.abnormal { border-left-color: #ffa940; }
    &.booting { border-left-color: #ffa940; }

    .card-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 12px;

      .device-name {
        display: flex;
        align-items: center;
        min-width: 0;
        font-size: 16px;
        font-weight: 700;
        color: #eef4ff;

        i { margin-right: 8px; color: #36cfc9; }
        span {
          overflow: hidden;
          text-overflow: ellipsis;
          white-space: nowrap;
        }
      }

      .status-badge {
        display: flex;
        flex-shrink: 0;
        align-items: center;
        font-size: 12px;

        .status-dot {
          width: 8px;
          height: 8px;
          margin-right: 6px;
          border-radius: 50%;
        }
      }
    }

    &.online .status-dot { background: #36cfc9; box-shadow: 0 0 8px #36cfc9; animation: pulse 1.6s infinite; }
    &.online .status-text { color: #36cfc9; }
    &.offline .status-dot { background: #64748b; }
    &.offline .status-text { color: #94a3b8; }
    &.abnormal .status-dot { background: #ffa940; box-shadow: 0 0 8px #ffa940; }
    &.abnormal .status-text { color: #ffa940; }
    &.booting .status-dot { background: #ffa940; box-shadow: 0 0 8px #ffa940; animation: pulse 1.6s infinite; }
    &.booting .status-text { color: #ffa940; }

    .card-body {
      padding: 10px 0;
      border-top: 1px solid rgba(255, 255, 255, 0.06);
      border-bottom: 1px solid rgba(255, 255, 255, 0.06);
    }

    .info-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 5px 0;
      font-size: 13px;
    }

    .info-key { color: #8aa0c3; flex-shrink: 0; }
    .info-val { color: #d6e1f5; text-align: right; word-break: break-all; }
    .serial-val { font-family: Consolas, Monaco, 'Courier New', monospace; color: #7cc7ff; }

    .card-footer {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
      padding-top: 12px;

      ::v-deep .el-button { margin-left: 0; }
      .placeholder-btn-wrap { display: inline-block; }
    }
  }

  .log-panel {
    margin-top: 4px;
    background: rgba(255, 255, 255, 0.03);
    border: 1px solid rgba(255, 255, 255, 0.07);
    border-radius: 10px;

    .log-panel-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 12px 16px;
      border-bottom: 1px solid rgba(255, 255, 255, 0.06);

      .log-title { font-size: 14px; font-weight: 600; color: #eef4ff; i { margin-right: 6px; color: #36cfc9; } }
    }

    .log-panel-body {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      height: 140px;
      color: #6b7f9f;

      .log-empty-icon { font-size: 30px; margin-bottom: 8px; }
      .log-empty-text { font-size: 13px; }
    }
  }

  .detail-grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 12px 20px;

    .detail-item {
      display: flex;
      flex-direction: column;
      padding: 10px 12px;
      background: rgba(255, 255, 255, 0.04);
      border-radius: 8px;

      .info-key { font-size: 12px; margin-bottom: 4px; }
      .info-val { font-size: 14px; text-align: left; }
    }
  }

  .shot-wrap {
    display: flex;
    align-items: center;
    justify-content: center;
    min-height: 300px;

    .shot-img {
      max-width: 100%;
      border-radius: 6px;
    }
  }
}

@keyframes pulse {
  0% { opacity: 1; }
  50% { opacity: 0.35; }
  100% { opacity: 1; }
}
</style>

<style lang="scss">
/* 弹窗挂载在 body 下，使用页面专属 custom-class 避免污染其他页面 */
.device-dark-dialog {
  background: #101c33 !important;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 10px;

  .el-dialog__header { border-bottom: 1px solid rgba(255, 255, 255, 0.08); }
  .el-dialog__title { color: #eef4ff; }
  .el-dialog__headerbtn .el-dialog__close { color: #8aa0c3; }
  .el-dialog__body { color: #d6e1f5; }

  .el-upload-dragger {
    background: rgba(255, 255, 255, 0.04);
    border-color: rgba(255, 255, 255, 0.15);
  }
  .el-upload-dragger .el-upload__text,
  .el-upload__tip { color: #8aa0c3; }
  .el-upload-list__item { color: #d6e1f5; }
}

.device-dark-popper {
  background: #101c33 !important;
  border: 1px solid rgba(255, 255, 255, 0.12);

  .el-select-dropdown__item { color: #d6e1f5; }
  .el-select-dropdown__item.hover,
  .el-select-dropdown__item:hover { background: rgba(54, 207, 201, 0.12); }
  .el-select-dropdown__item.selected { color: #36cfc9; }
  .popper__arrow::after { border-bottom-color: #101c33 !important; }
  .popper__arrow { border-bottom-color: rgba(255, 255, 255, 0.12) !important; }
}
</style>