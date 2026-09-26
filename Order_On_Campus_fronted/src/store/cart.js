import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

export const useCartStore = defineStore('cart', () => {
  const items = ref([])

  const itemCount = computed(() => items.value.reduce((s, i) => s + i.quantity, 0))
  const totalAmount = computed(() => items.value.reduce((s, i) => s + (i.subtotal || 0), 0))

  async function fetch() {
    try {
      const { cartApi } = await import('@/api/cart')
      const res = await cartApi.list()
      items.value = res.data?.items || []
    } catch { console.error('[cart] fetch failed, using local cache') }
  }

  async function add(dishId, quantity = 1) {
    try {
      const { cartApi } = await import('@/api/cart')
      const res = await cartApi.add({ dishId, quantity })
      if (res.data) {
        items.value.push(res.data)
        return
      }
    } catch (e) { console.error('[cart] add failed', e) }
    // API 失败或无数据时抛出让调用方 fallback
    throw new Error('cart add: no item returned')
  }

  async function update(id, quantity) {
    // 本地立即更新（乐观更新）
    const item = items.value.find(i => i.id === id)
    if (item) { item.quantity = quantity; item.subtotal = (item.dishPrice || 0) * quantity }
    try {
      const { cartApi } = await import('@/api/cart')
      await cartApi.update(id, { quantity })
    } catch { console.error('[cart] update failed') }
  }

  async function remove(id) {
    // 本地立即移除（乐观移除）
    items.value = items.value.filter(i => i.id !== id)
    try {
      const { cartApi } = await import('@/api/cart')
      await cartApi.remove(id)
    } catch { console.error('[cart] remove failed') }
  }

  async function clear() {
    items.value = []
    try {
      const { cartApi } = await import('@/api/cart')
      await cartApi.clear()
    } catch { console.error('[cart] clear failed') }
  }

  async function batchRemove(ids) {
    items.value = items.value.filter(i => !ids.includes(i.id))
    try {
      const { cartApi } = await import('@/api/cart')
      await cartApi.batchRemove(ids)
    } catch { console.error('[cart] batchRemove failed') }
  }

  return { items, itemCount, totalAmount, fetch, add, update, remove, clear, batchRemove }
})
