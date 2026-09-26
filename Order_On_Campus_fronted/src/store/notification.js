import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useNotificationStore = defineStore('notification', () => {
  const unreadCount = ref(0)
  const list = ref([])

  async function fetchUnreadCount() {
    try {
      const { notificationApi } = await import('@/api/notification')
      const res = await notificationApi.unreadCount()
      unreadCount.value = res.data.count
    } catch { console.error('[notification] fetchUnreadCount failed') }
  }

  async function fetchList() {
    try {
      const { notificationApi } = await import('@/api/notification')
      const res = await notificationApi.list({ page: 1, size: 20 })
      list.value = res.data?.records || []
    } catch { console.error('[notification] fetchList failed') }
  }

  function addPush(notification) {
    list.value.unshift(notification)
    unreadCount.value++
  }

  return { unreadCount, list, fetchUnreadCount, fetchList, addPush }
})
