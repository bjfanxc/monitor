import { getToken } from '@/utils/auth'

const WS_PATH = '/ws/scrcpy/video'
// 解码队列积压阈值，超过后丢弃 delta 帧等待下一个关键帧，避免延迟无限增长
const MAX_DECODE_QUEUE = 4
// WebSocket 空闲超时，超过后主动重连
const IDLE_TIMEOUT_MILLIS = 20000
// 客户端主动 ping 间隔
const PING_INTERVAL_MILLIS = 15000
// 重连最大退避时间
const MAX_BACKOFF_MILLIS = 10000

export function isWebCodecsSupported() {
  return typeof window !== 'undefined'
    && typeof window.VideoDecoder === 'function'
    && typeof window.EncodedVideoChunk === 'function'
}

function buildWebSocketUrl(token) {
  const base = (process.env.VUE_APP_BASE_API || '').replace(/\/$/, '')
  let origin
  if (/^https?:\/\//i.test(base)) {
    origin = base.replace(/^http/i, 'ws')
  } else {
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    origin = protocol + '//' + window.location.host + base
  }
  return origin + WS_PATH + '?token=' + encodeURIComponent(token || '')
}

/**
 * 拆分 Annex-B 码流为 NAL 单元（不含起始码）。
 */
function splitNalUnits(data) {
  const nals = []
  let start = -1
  let i = 0
  while (i + 3 < data.length) {
    if (data[i] === 0 && data[i + 1] === 0 && data[i + 2] === 0 && data[i + 3] === 1) {
      if (start >= 0) {
        nals.push(data.subarray(start, i))
      }
      i += 4
      start = i
      continue
    }
    if (data[i] === 0 && data[i + 1] === 0 && data[i + 2] === 1) {
      if (start >= 0) {
        nals.push(data.subarray(start, i))
      }
      i += 3
      start = i
      continue
    }
    i++
  }
  if (start >= 0 && start < data.length) {
    nals.push(data.subarray(start))
  }
  return nals.filter(nal => nal.length > 0)
}

function toHex2(value) {
  return value.toString(16).padStart(2, '0')
}

/**
 * 从 SPS/PPS 构造 avc1 codec 字符串与 AVCDecoderConfigurationRecord。
 */
function buildAvcConfig(configData) {
  const nals = splitNalUnits(configData)
  const sps = nals.find(nal => (nal[0] & 0x1f) === 7)
  const pps = nals.find(nal => (nal[0] & 0x1f) === 8)
  if (!sps || !pps || sps.length < 4) {
    return null
  }
  const codec = 'avc1.' + toHex2(sps[1]) + toHex2(sps[2]) + toHex2(sps[3])
  const description = new Uint8Array(11 + sps.length + pps.length)
  let offset = 0
  description[offset++] = 1
  description[offset++] = sps[1]
  description[offset++] = sps[2]
  description[offset++] = sps[3]
  description[offset++] = 0xff
  description[offset++] = 0xe1
  description[offset++] = (sps.length >> 8) & 0xff
  description[offset++] = sps.length & 0xff
  description.set(sps, offset)
  offset += sps.length
  description[offset++] = 1
  description[offset++] = (pps.length >> 8) & 0xff
  description[offset++] = pps.length & 0xff
  description.set(pps, offset)
  return { codec, description }
}

/**
 * Annex-B 转 AVCC（4 字节长度前缀），与 avcC description 配套使用。
 */
function annexBToAvcc(data) {
  const nals = splitNalUnits(data)
  if (nals.length === 0) {
    return data
  }
  let total = 0
  for (const nal of nals) {
    total += 4 + nal.length
  }
  const out = new Uint8Array(total)
  let offset = 0
  for (const nal of nals) {
    out[offset++] = (nal.length >>> 24) & 0xff
    out[offset++] = (nal.length >>> 16) & 0xff
    out[offset++] = (nal.length >>> 8) & 0xff
    out[offset++] = nal.length & 0xff
    out.set(nal, offset)
    offset += nal.length
  }
  return out
}

/**
 * 单设备视频播放器：独立 WebSocket、独立 VideoDecoder、独立重连状态。
 *
 * 与后端协议对应：二进制帧携带 serial/pts/flags/Annex-B H.264，
 * 文本帧携带 ready/status/error/heartbeat 等控制消息。
 */
export default class MirrorPlayer {
  constructor(options) {
    this.serial = options.serial
    this.canvas = options.canvas
    this.onStatus = options.onStatus || (() => {})
    this.onConnection = options.onConnection || (() => {})
    this.onError = options.onError || (() => {})
    this.onFrame = options.onFrame || (() => {})

    this.socket = null
    this.decoder = null
    this.destroyed = false
    this.codec = null
    this.description = null
    this.needKeyFrame = true
    this.lastTimestamp = 0
    this.retryAttempt = 0
    this.reconnectTimer = null
    this.pingTimer = null
    this.watchdogTimer = null
    this.lastMessageAt = Date.now()
    this.fatalError = null
    this.frameRendered = false
  }

  start() {
    this.destroyed = false
    this.connect()
    this.watchdogTimer = setInterval(() => this.checkIdle(), 5000)
  }

  connect() {
    if (this.destroyed) {
      return
    }
    this.onConnection(this.retryAttempt > 0 ? 'reconnecting' : 'connecting')
    let socket
    try {
      socket = new WebSocket(buildWebSocketUrl(getToken()))
      socket.binaryType = 'arraybuffer'
    } catch (e) {
      this.onError({ code: 'WS_CONNECT_FAILED', message: '无法创建视频连接: ' + e.message })
      this.scheduleReconnect()
      return
    }
    this.socket = socket
    socket.onopen = () => this.handleOpen()
    socket.onmessage = event => this.handleMessage(event)
    socket.onerror = () => {
      // 具体原因在 onclose 中统一处理
    }
    socket.onclose = event => this.handleClose(event)
  }

  handleOpen() {
    if (this.destroyed) {
      return
    }
    this.retryAttempt = 0
    this.lastMessageAt = Date.now()
    this.onConnection('open')
    this.send({ type: 'subscribe', serial: this.serial })
    this.startPing()
  }

  handleClose() {
    this.stopPing()
    if (this.destroyed) {
      this.onConnection('closed')
      return
    }
    this.onConnection('reconnecting')
    this.scheduleReconnect()
  }

  scheduleReconnect() {
    if (this.destroyed || this.reconnectTimer) {
      return
    }
    const delay = Math.min(1000 * Math.pow(2, this.retryAttempt), MAX_BACKOFF_MILLIS)
    this.retryAttempt += 1
    this.reconnectTimer = setTimeout(() => {
      this.reconnectTimer = null
      this.connect()
    }, delay)
  }

  startPing() {
    this.stopPing()
    this.pingTimer = setInterval(() => {
      this.send({ type: 'ping' })
    }, PING_INTERVAL_MILLIS)
  }

  stopPing() {
    if (this.pingTimer) {
      clearInterval(this.pingTimer)
      this.pingTimer = null
    }
  }

  checkIdle() {
    if (this.destroyed || !this.socket || this.socket.readyState !== WebSocket.OPEN) {
      return
    }
    if (Date.now() - this.lastMessageAt > IDLE_TIMEOUT_MILLIS) {
      // 长时间无任何数据，主动断开触发重连
      this.socket.close(4000, 'idle')
    }
  }

  send(message) {
    if (this.socket && this.socket.readyState === WebSocket.OPEN) {
      this.socket.send(JSON.stringify(message))
    }
  }

  handleMessage(event) {
    if (this.destroyed) {
      return
    }
    this.lastMessageAt = Date.now()
    if (typeof event.data === 'string') {
      this.handleText(event.data)
    } else if (event.data instanceof ArrayBuffer) {
      this.handleBinary(event.data)
    }
  }

  handleText(payload) {
    let message
    try {
      message = JSON.parse(payload)
    } catch (e) {
      return
    }
    switch (message.type) {
      case 'status':
        if (message.serial && message.serial !== this.serial) {
          return
        }
        this.onStatus(message)
        break
      case 'error':
        this.handleServerError(message)
        break
      case 'ready':
        if (message.heartbeatInterval) {
          this.startPing()
        }
        break
      default:
        break
    }
  }

  handleServerError(message) {
    this.onError(message)
    const fatalCodes = ['AUTH_FAILED', 'PERMISSION_DENIED', 'DEVICE_INVALID', 'DEVICE_OFFLINE', 'SUBSCRIPTION_LIMIT']
    if (fatalCodes.indexOf(message.code) >= 0) {
      this.fatalError = message
      this.destroySocket()
      this.onConnection('closed')
    }
  }

  handleBinary(buffer) {
    if (buffer.byteLength < 15) {
      return
    }
    const view = new DataView(buffer)
    if (view.getUint8(0) !== 0x01) {
      return
    }
    const flags = view.getUint8(1)
    const serialLength = view.getUint8(2)
    if (buffer.byteLength < 15 + serialLength) {
      return
    }
    let serial
    try {
      serial = new TextDecoder('utf-8').decode(new Uint8Array(buffer, 3, serialLength))
    } catch (e) {
      return
    }
    if (serial !== this.serial) {
      // 多设备隔离保护：忽略不属于当前窗口的数据
      return
    }
    const pts = Number(view.getBigInt64(3 + serialLength))
    const payloadLength = view.getUint32(11 + serialLength)
    if (!payloadLength || buffer.byteLength < 15 + serialLength + payloadLength) {
      return
    }
    const payload = new Uint8Array(buffer, 15 + serialLength, payloadLength)
    const isConfig = (flags & 0x01) !== 0
    const isKeyFrame = (flags & 0x02) !== 0

    if (isConfig) {
      const avc = buildAvcConfig(payload)
      if (avc) {
        const changed = avc.codec !== this.codec
        this.codec = avc.codec
        this.description = avc.description
        if (changed && this.decoder) {
          this.closeDecoder()
        }
      }
      return
    }

    if (!this.codec) {
      // 尚未收到 SPS/PPS，等待解码初始化信息
      return
    }
    if (this.needKeyFrame && !isKeyFrame) {
      return
    }
    if (!this.ensureDecoder()) {
      return
    }
    if (this.decoder.decodeQueueSize > MAX_DECODE_QUEUE) {
      if (!isKeyFrame) {
        // 消费速度不足，丢弃非关键帧等待下一个关键帧，避免队列无限积压
        this.needKeyFrame = true
        return
      }
      if (this.decoder.decodeQueueSize > MAX_DECODE_QUEUE * 2) {
        // 积压过多，重建解码器，等待关键帧恢复
        this.closeDecoder()
        this.needKeyFrame = true
        return
      }
    }

    let timestamp = pts
    if (!Number.isFinite(timestamp) || timestamp <= this.lastTimestamp) {
      timestamp = this.lastTimestamp + 1
    }
    this.lastTimestamp = timestamp
    if (isKeyFrame) {
      this.needKeyFrame = false
    }
    try {
      const chunk = new EncodedVideoChunk({
        type: isKeyFrame ? 'key' : 'delta',
        timestamp,
        data: annexBToAvcc(payload)
      })
      this.decoder.decode(chunk)
    } catch (e) {
      this.onError({ code: 'DECODE_FAILED', message: '视频解码失败: ' + e.message })
      this.closeDecoder()
      this.needKeyFrame = true
    }
  }

  ensureDecoder() {
    if (this.decoder && this.decoder.state !== 'closed') {
      return true
    }
    try {
      const decoder = new VideoDecoder({
        output: frame => this.drawFrame(frame),
        error: error => this.handleDecoderError(error)
      })
      decoder.configure({
        codec: this.codec,
        description: this.description,
        optimizeForLatency: true
      })
      this.decoder = decoder
      this.needKeyFrame = true
      return true
    } catch (e) {
      this.onError({ code: 'DECODER_INIT_FAILED', message: '浏览器无法初始化 H.264 解码器: ' + e.message })
      return false
    }
  }

  handleDecoderError(error) {
    this.onError({ code: 'DECODER_ERROR', message: '视频解码器异常: ' + (error && error.message ? error.message : error) })
    this.closeDecoder()
    this.needKeyFrame = true
  }

  drawFrame(frame) {
    try {
      if (this.destroyed) {
        return
      }
      const canvas = this.canvas
      if (!canvas) {
        return
      }
      if (canvas.width !== frame.displayWidth || canvas.height !== frame.displayHeight) {
        canvas.width = frame.displayWidth
        canvas.height = frame.displayHeight
      }
      const context = canvas.getContext('2d')
      if (context) {
        context.drawImage(frame, 0, 0, canvas.width, canvas.height)
      }
      if (!this.frameRendered) {
        this.frameRendered = true
      }
      this.onFrame({ width: frame.displayWidth, height: frame.displayHeight })
    } finally {
      frame.close()
    }
  }

  closeDecoder() {
    if (this.decoder) {
      try {
        if (this.decoder.state !== 'closed') {
          this.decoder.close()
        }
      } catch (e) {
        // 忽略关闭异常
      }
      this.decoder = null
    }
  }

  destroySocket() {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer)
      this.reconnectTimer = null
    }
    if (this.socket) {
      this.socket.onopen = null
      this.socket.onmessage = null
      this.socket.onerror = null
      this.socket.onclose = null
      try {
        if (this.socket.readyState === WebSocket.OPEN || this.socket.readyState === WebSocket.CONNECTING) {
          this.socket.close(1000, 'client destroy')
        }
      } catch (e) {
        // 忽略关闭异常
      }
      this.socket = null
    }
  }

  destroy() {
    this.destroyed = true
    this.stopPing()
    if (this.watchdogTimer) {
      clearInterval(this.watchdogTimer)
      this.watchdogTimer = null
    }
    this.destroySocket()
    this.closeDecoder()
    this.codec = null
    this.description = null
    this.needKeyFrame = true
    this.frameRendered = false
    this.onConnection('closed')
  }
}
