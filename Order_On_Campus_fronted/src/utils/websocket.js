/**
 * WebSocket 全局单例
 * 连接 ws://host:8099/ws/order（Token 不拼在 URL 中，连接后通过消息认证）
 * 自动重连 + 心跳保活 + 消息回调
 */

let ws = null
let reconnectTimer = null
let heartbeatTimer = null
let reconnectCount = 0
let authenticated = false
const MAX_RECONNECT = 5
const listeners = []

function createConnection() {
  const token = localStorage.getItem('token')
  if (!token || token === 'undefined' || token === 'null') {
    console.warn('[WS] token无效，不连接:', token)
    return null
  }

  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  const host = location.host.replace('5173', '8099')
  // Token 不拼在 URL 中，避免被 Referer / 日志 / 浏览器历史泄露
  const url = `${protocol}://${host}/ws/order`
  console.log('[WS] 连接中:', url)
  return new WebSocket(url)
}

function sendAuth() {
  const token = localStorage.getItem('token')
  if (!token || (ws && ws.readyState !== WebSocket.OPEN)) return
  ws.send(JSON.stringify({ type: 'auth', token }))
}

function startHeartbeat() {
  stopHeartbeat()
  heartbeatTimer = setInterval(() => {
    if (ws && ws.readyState === WebSocket.OPEN) {
      ws.send('ping')
    }
  }, 30000)
}

function stopHeartbeat() {
  if (heartbeatTimer) { clearInterval(heartbeatTimer); heartbeatTimer = null }
}

function scheduleReconnect() {
  if (reconnectCount >= MAX_RECONNECT) return
  reconnectTimer = setTimeout(() => {
    reconnectCount++
    authenticated = false
    connect()
  }, 3000)
}

export function connect() {
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return

  ws = createConnection()
  if (!ws) return

  ws.onopen = () => {
    console.log('[WS] connected')
    reconnectCount = 0
    // 连接建立后立即发送认证消息（Token 不暴露在 URL 中）
    sendAuth()
    startHeartbeat()
  }

  ws.onmessage = (event) => {
    if (event.data === 'pong') return
    // 认证成功响应
    if (event.data === 'auth_ok') {
      authenticated = true
      console.log('[WS] 认证成功')
      return
    }
    if (event.data === 'auth_fail') {
      console.warn('[WS] 认证失败，关闭连接')
      disconnect()
      return
    }
    try {
      const msg = JSON.parse(event.data)
      console.log('[WS] 收到消息:', msg.type, msg.data)
      listeners.forEach(fn => { try { fn(msg) } catch {} })
    } catch (e) {
      console.warn('[WS] 消息解析失败:', e)
    }
  }

  ws.onclose = () => {
    console.log('[WS] disconnected')
    authenticated = false
    stopHeartbeat()
    scheduleReconnect()
  }

  ws.onerror = (e) => {
    console.error('[WS] error', e)
    stopHeartbeat()
  }
}

export function disconnect() {
  stopHeartbeat()
  if (reconnectTimer) { clearTimeout(reconnectTimer); reconnectTimer = null }
  reconnectCount = MAX_RECONNECT
  authenticated = false
  if (ws) {
    ws.onclose = null
    ws.close()
    ws = null
  }
}

/**
 * Token 变更后重新连接（登录/登出时调用）
 */
export function reconnectWithNewToken() {
  authenticated = false
  if (ws) {
    ws.onclose = null
    ws.close()
    ws = null
  }
  reconnectCount = 0
  connect()
}

/**
 * 注册消息回调
 * @param {(msg: object) => void} fn
 * @returns {() => void} 取消注册函数
 */
export function onMessage(fn) {
  listeners.push(fn)
  return () => {
    const idx = listeners.indexOf(fn)
    if (idx >= 0) listeners.splice(idx, 1)
  }
}
