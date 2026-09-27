<script setup>
import { onMounted, onUnmounted, h } from 'vue'
import { useRouter } from 'vue-router'
import { useMessage, useNotification, NButton } from 'naive-ui'
import { useUserStore } from '@/store/user'
import { onMessage } from '@/utils/websocket'
import { registerMsgHandlers } from '@/api/request'

const notif = useNotification()
const msg = useMessage()
const user = useUserStore()
const router = useRouter()

// 全局注册请求提示（本组件挂载于所有登录后页面，硬刷新后错误/成功提示也不会丢失）
registerMsgHandlers({ onError: (t) => msg.error(t), onSuccess: (t) => msg.success(t) })

let unregister = null

/** Web Audio API 播放叮咚提示音 */
function playSound(type) {
  try {
    const ctx = new (window.AudioContext || window.webkitAudioContext)()
    const now = ctx.currentTime

    // 叮 (高频短音)
    const osc1 = ctx.createOscillator()
    const gain1 = ctx.createGain()
    osc1.type = 'sine'
    osc1.frequency.value = type === 'NEW_ORDER' ? 880 : type === 'ORDER_CANCELLED' ? 520 : 660
    gain1.gain.setValueAtTime(0.3, now)
    gain1.gain.exponentialRampToValueAtTime(0.01, now + 0.15)
    osc1.connect(gain1).connect(ctx.destination)
    osc1.start(now); osc1.stop(now + 0.15)

    // 咚 (低频短音，延迟)
    const osc2 = ctx.createOscillator()
    const gain2 = ctx.createGain()
    osc2.type = 'sine'
    osc2.frequency.value = type === 'ORDER_CANCELLED' ? 350 : 550
    gain2.gain.setValueAtTime(0.01, now + 0.12)
    gain2.gain.setValueAtTime(0.25, now + 0.15)
    gain2.gain.exponentialRampToValueAtTime(0.01, now + 0.35)
    osc2.connect(gain2).connect(ctx.destination)
    osc2.start(now + 0.12); osc2.stop(now + 0.35)

    // 清理
    setTimeout(() => ctx.close(), 500)
  } catch { /* 忽略音频错误 */ }
}

function openOrder(orderId) {
  if (!orderId) return
  if (user.isStudent) router.push(`/orders/${orderId}`)
  else router.push(`/admin/orders?detail=${orderId}`)
}

onMounted(() => {
  unregister = onMessage((msg) => {
    const d = msg.data || {}
    const orderId = d.orderId
    const isStudent = user.isStudent

    // 学生端
    if (msg.type === 'ORDER_STATUS_UPDATE' && isStudent) {
      playSound('ORDER_STATUS_UPDATE')
      notif.success({
        title: d.statusText,
        description: d.message,
        duration: 30000, closable: true,
        action: () => h(NButton, { size: 'small', round: true, onClick: () => openOrder(orderId) }, { default: () => '查看订单' }),
      })
    }
    // 管理员端
    else if (msg.type === 'NEW_ORDER' && !isStudent) {
      playSound('NEW_ORDER')
      notif.info({
        title: '新订单',
        description: d.message,
        duration: 30000, closable: true,
        action: () => h(NButton, { size: 'small', round: true, type: 'primary', onClick: () => openOrder(orderId) }, { default: () => '查看订单' }),
      })
    }
    else if (msg.type === 'ORDER_CANCELLED' && !isStudent) {
      playSound('ORDER_CANCELLED')
      notif.warning({
        title: '订单取消',
        description: d.message,
        duration: 30000, closable: true,
        action: () => h(NButton, { size: 'small', round: true, onClick: () => openOrder(orderId) }, { default: () => '查看订单' }),
      })
    }
    else if (msg.type === 'ORDER_PICKED_UP' && !isStudent) {
      playSound('ORDER_PICKED_UP')
      notif.success({
        title: '已取餐',
        description: d.message,
        duration: 30000, closable: true,
        action: () => h(NButton, { size: 'small', round: true, onClick: () => openOrder(orderId) }, { default: () => '查看订单' }),
      })
    }
  })
})

onUnmounted(() => { if (unregister) unregister() })
</script>

<template><div style="display:none;" /></template>
