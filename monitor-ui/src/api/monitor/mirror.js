import request from '@/utils/request'

// 启动指定设备的 scrcpy 视频流会话（后端返回 STARTING，异步建立视频连接）
export function startVideo(serial) {
  return request({
    url: '/scrcpy/video/start/' + serial,
    method: 'post'
  })
}

// 停止指定设备的视频流会话
export function stopVideo(serial) {
  return request({
    url: '/scrcpy/video/stop/' + serial,
    method: 'post'
  })
}

// 重启指定设备的视频流会话
export function restartVideo(serial) {
  return request({
    url: '/scrcpy/video/restart/' + serial,
    method: 'post'
  })
}

// 查询单台设备视频流状态与统计
export function getVideoStatus(serial) {
  return request({
    url: '/scrcpy/video/status/' + serial,
    method: 'get'
  })
}

// 查询全部视频流会话，用于页面刷新后恢复正在投屏的设备
export function listVideoSessions() {
  return request({
    url: '/scrcpy/video/sessions',
    method: 'get'
  })
}

// 停止全部视频流会话
export function stopAllVideo() {
  return request({
    url: '/scrcpy/video/stopAll',
    method: 'post'
  })
}

// 远程点击，坐标为设备原始分辨率坐标
export function tapDevice(serial, x, y) {
  return request({
    url: '/monitor/device/' + serial + '/input/tap',
    method: 'post',
    params: { x: Math.round(x), y: Math.round(y) }
  })
}

// 远程滑动，duration 单位为毫秒
export function swipeDevice(serial, x1, y1, x2, y2, duration) {
  return request({
    url: '/monitor/device/' + serial + '/input/swipe',
    method: 'post',
    params: {
      x1: Math.round(x1),
      y1: Math.round(y1),
      x2: Math.round(x2),
      y2: Math.round(y2),
      duration: Math.round(duration)
    }
  })
}

// 远程系统按键，key 支持 BACK/HOME/RECENTS
export function keyDevice(serial, key) {
  return request({
    url: '/monitor/device/' + serial + '/input/key',
    method: 'post',
    params: { key }
  })
}

// 远程文本输入，仅支持 ASCII 字符
export function inputDeviceText(serial, text) {
  return request({
    url: '/monitor/device/' + serial + '/input/text',
    method: 'post',
    params: { text }
  })
}
