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

export type PlayerConnectionState = 'connecting' | 'open' | 'reconnecting' | 'closed'

export interface PlayerStatusMessage {
  type?: string
  serial?: string
  state?: string
  width?: number
  height?: number
  lastError?: string
}

export interface PlayerErrorMessage {
  serial?: string
  code?: string
  message?: string
}

export interface PlayerFrameInfo {
  width: number
  height: number
}

export interface MirrorPlayerOptions {
  serial: string
  canvas: HTMLCanvasElement
  onStatus?: (status: PlayerStatusMessage) => void
  onConnection?: (state: PlayerConnectionState) => void
  onError?: (error: PlayerErrorMessage) => void
  onFrame?: (frame: PlayerFrameInfo) => void
}

interface ControlMessage {
  type: string
  serial?: string
}

interface AvcConfig {
  codec: string
  description: Uint8Array
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

function getErrorMessage(error: unknown): string {
  if (error instanceof Error) {
    return error.message
  }
  return String(error)
}

export function isWebCodecsSupported(): boolean {
  return typeof window !== 'undefined'
    && typeof VideoDecoder === 'function'
    && typeof EncodedVideoChunk === 'function'
}

function buildWebSocketUrl(token: string | undefined): string {
  const base = (import.meta.env.VITE_APP_BASE_API || '').replace(/\/$/, '')
  let origin: string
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
function splitNalUnits(data: Uint8Array): Uint8Array[] {
  const nals: Uint8Array[] = []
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
  return nals.filter((nal) => nal.length > 0)
}

function toHex2(value: number): string {
  return value.toString(16).padStart(2, '0')
}

/**
 * 从 SPS/PPS 构造 avc1 codec 字符串与 AVCDecoderConfigurationRecord。
 */
function buildAvcConfig(configData: Uint8Array): AvcConfig | null {
  const nals = splitNalUnits(configData)
  const sps = nals.find((nal) => (nal[0] & 0x1f) === 7)
  const pps = nals.find((nal) => (nal[0] & 0x1f) === 8)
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
function annexBToAvcc(data: Uint8Array): Uint8Array {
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
  serial: string
  canvas: HTMLCanvasElement
  onStatus: (status: PlayerStatusMessage) => void
  onConnection: (state: PlayerConnectionState) => void
  onError: (error: PlayerErrorMessage) => void
  onFrame: (frame: PlayerFrameInfo) => void

  socket: WebSocket | null = null
  decoder: VideoDecoder | null = null
  destroyed = false
  codec: string | null = null
  description: Uint8Array | null = null
  needKeyFrame = true
  lastTimestamp = 0
  retryAttempt = 0
  reconnectTimer: ReturnType<typeof setTimeout> | null = null
  pingTimer: ReturnType<typeof setInterval> | null = null
  watchdogTimer: ReturnType<typeof setInterval> | null = null
  lastMessageAt = Date.now()
  fatalError: PlayerErrorMessage | null = null
  frameRendered = false

  constructor(options: MirrorPlayerOptions) {
    this.serial = options.serial
    this.canvas = options.canvas
    this.onStatus = options.onStatus || (() => {})
    this.onConnection = options.onConnection || (() => {})
    this.onError = options.onError || (() => {})
    this.onFrame = options.onFrame || (() => {})
  }

  start(): void {
    this.destroyed = false
    this.connect()
    this.watchdogTimer = setInterval(() => this.checkIdle(), 5000)
  }

  connect(): void {
    if (this.destroyed) {
      return
    }
    this.onConnection(this.retryAttempt > 0 ? 'reconnecting' : 'connecting')
    let socket: WebSocket
    try {
      socket = new WebSocket(buildWebSocketUrl(getToken()))
      socket.binaryType = 'arraybuffer'
    } catch (e) {
      this.onError({ code: 'WS_CONNECT_FAILED', message: '无法创建视频连接: ' + getErrorMessage(e) })
      this.scheduleReconnect()
      return
    }
    this.socket = socket
    socket.onopen = () => this.handleOpen()
    socket.onmessage = (event) => this.handleMessage(event)
    socket.onerror = () => {
      // 具体原因在 onclose 中统一处理
    }
    socket.onclose = () => this.handleClose()
  }

  handleOpen(): void {
    if (this.destroyed) {
      return
    }
    this.retryAttempt = 0
    this.lastMessageAt = Date.now()
    this.onConnection('open')
    this.send({ type: 'subscribe', serial: this.serial })
    this.startPing()
  }

  handleClose(): void {
    this.stopPing()
    if (this.destroyed) {
      this.onConnection('closed')
      return
    }
    this.onConnection('reconnecting')
    this.scheduleReconnect()
  }

  scheduleReconnect(): void {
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

  startPing(): void {
    this.stopPing()
    this.pingTimer = setInterval(() => {
      this.send({ type: 'ping' })
    }, PING_INTERVAL_MILLIS)
  }

  stopPing(): void {
    if (this.pingTimer) {
      clearInterval(this.pingTimer)
      this.pingTimer = null
    }
  }

  checkIdle(): void {
    const socket = this.socket
    if (this.destroyed || !socket || socket.readyState !== WebSocket.OPEN) {
      return
    }
    if (Date.now() - this.lastMessageAt > IDLE_TIMEOUT_MILLIS) {
      // 长时间无任何数据，主动断开触发重连
      socket.close(4000, 'idle')
    }
  }

  send(message: ControlMessage): void {
    const socket = this.socket
    if (socket && socket.readyState === WebSocket.OPEN) {
      socket.send(JSON.stringify(message))
    }
  }

  handleMessage(event: MessageEvent): void {
    if (this.destroyed) {
      return
    }
    this.lastMessageAt = Date.now()
    const data: unknown = event.data
    if (typeof data === 'string') {
      this.handleText(data)
    } else if (data instanceof ArrayBuffer) {
      this.handleBinary(data)
    }
  }

  handleText(payload: string): void {
    let parsed: unknown
    try {
      parsed = JSON.parse(payload)
    } catch {
      return
    }
    if (!isRecord(parsed)) {
      return
    }
    const type = typeof parsed.type === 'string' ? parsed.type : ''
    switch (type) {
      case 'status': {
        const serial = typeof parsed.serial === 'string' ? parsed.serial : undefined
        if (serial && serial !== this.serial) {
          return
        }
        const status: PlayerStatusMessage = {
          type,
          serial,
          state: typeof parsed.state === 'string' ? parsed.state : undefined,
          width: typeof parsed.width === 'number' ? parsed.width : undefined,
          height: typeof parsed.height === 'number' ? parsed.height : undefined,
          lastError: typeof parsed.lastError === 'string' ? parsed.lastError : undefined
        }
        this.onStatus(status)
        break
      }
      case 'error': {
        const error: PlayerErrorMessage = {
          serial: typeof parsed.serial === 'string' ? parsed.serial : undefined,
          code: typeof parsed.code === 'string' ? parsed.code : undefined,
          message: typeof parsed.message === 'string' ? parsed.message : undefined
        }
        this.handleServerError(error)
        break
      }
      case 'ready':
        if (typeof parsed.heartbeatInterval === 'number' && parsed.heartbeatInterval) {
          this.startPing()
        }
        break
      default:
        break
    }
  }

  handleServerError(message: PlayerErrorMessage): void {
    this.onError(message)
    const fatalCodes = ['AUTH_FAILED', 'PERMISSION_DENIED', 'DEVICE_INVALID', 'DEVICE_OFFLINE', 'SUBSCRIPTION_LIMIT']
    if (message.code && fatalCodes.indexOf(message.code) >= 0) {
      this.fatalError = message
      this.destroySocket()
      this.onConnection('closed')
    }
  }

  handleBinary(buffer: ArrayBuffer): void {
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
    let serial: string
    try {
      serial = new TextDecoder('utf-8').decode(new Uint8Array(buffer, 3, serialLength))
    } catch {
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
    const decoder = this.decoder
    if (!decoder) {
      return
    }
    if (decoder.decodeQueueSize > MAX_DECODE_QUEUE) {
      if (!isKeyFrame) {
        // 消费速度不足，丢弃非关键帧等待下一个关键帧，避免队列无限积压
        this.needKeyFrame = true
        return
      }
      if (decoder.decodeQueueSize > MAX_DECODE_QUEUE * 2) {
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
      decoder.decode(chunk)
    } catch (e) {
      this.onError({ code: 'DECODE_FAILED', message: '视频解码失败: ' + getErrorMessage(e) })
      this.closeDecoder()
      this.needKeyFrame = true
    }
  }

  ensureDecoder(): boolean {
    if (this.decoder && this.decoder.state !== 'closed') {
      return true
    }
    const codec = this.codec
    if (!codec) {
      return false
    }
    try {
      const decoder = new VideoDecoder({
        output: (frame) => this.drawFrame(frame),
        error: (error) => this.handleDecoderError(error)
      })
      decoder.configure({
        codec,
        description: this.description ?? undefined,
        optimizeForLatency: true
      })
      this.decoder = decoder
      this.needKeyFrame = true
      return true
    } catch (e) {
      this.onError({ code: 'DECODER_INIT_FAILED', message: '浏览器无法初始化 H.264 解码器: ' + getErrorMessage(e) })
      return false
    }
  }

  handleDecoderError(error: DOMException): void {
    this.onError({
      code: 'DECODER_ERROR',
      message: '视频解码器异常: ' + (error && error.message ? error.message : String(error))
    })
    this.closeDecoder()
    this.needKeyFrame = true
  }

  drawFrame(frame: VideoFrame): void {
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

  closeDecoder(): void {
    if (this.decoder) {
      try {
        if (this.decoder.state !== 'closed') {
          this.decoder.close()
        }
      } catch {
        // 忽略关闭异常
      }
      this.decoder = null
    }
  }

  destroySocket(): void {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer)
      this.reconnectTimer = null
    }
    const socket = this.socket
    if (socket) {
      socket.onopen = null
      socket.onmessage = null
      socket.onerror = null
      socket.onclose = null
      try {
        if (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING) {
          socket.close(1000, 'client destroy')
        }
      } catch {
        // 忽略关闭异常
      }
      this.socket = null
    }
  }

  destroy(): void {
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
