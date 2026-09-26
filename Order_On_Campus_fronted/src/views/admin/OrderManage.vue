<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { orderApi } from '@/api/order'
import { useUserStore } from '@/store/user'
import {
  NButton, NIcon, NTag, NCard, NPagination, useMessage, NText, NDivider, NBadge, NEmpty, NSkeleton
} from 'naive-ui'
import { ArrowBackOutline, RefreshOutline, CreateOutline, FastFoodOutline, NotificationsOutline, CheckmarkCircleOutline, CloseCircleOutline, TimeOutline, PersonOutline } from '@vicons/ionicons5'

const msg = useMessage()
const user = useUserStore()

const tab = ref('pending')
const orders = ref([])
const selectedId = ref(null)
const detailLoading = ref(false)
const loading = ref(false)
const initLoading = ref(true)  // 首次加载才显示骨架屏
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(10)

// 统计（独立API，不分页）
const statsCounts = ref({ pending: 0, preparing: 0, ready: 0, done: 0, cancelled: 0, total: 0 })

const statusMap = { 0: '待支付', 1: '待制作', 2: '待取餐', 3: '已取餐', 4: '已取消' }
const statusType = { 0: 'warning', 1: 'info', 2: 'success', 3: 'default', 4: 'error' }
const statusIcon = { 0: TimeOutline, 1: FastFoodOutline, 2: NotificationsOutline, 3: CheckmarkCircleOutline, 4: CloseCircleOutline }

// 根据订单状态和接单时间返回显示文本（status=1 且已接单 → 制作中）
function getDisplayStatus(o) {
  if (!o) return '未知'
  if (o.status === 1 && o.acceptTime) return '制作中'
  return statusMap[o.status] || '未知'
}
function getDisplayStatusType(o) {
  if (!o) return 'default'
  if (o.status === 1 && o.acceptTime) return 'warning'
  return statusType[o.status] || 'default'
}

const tabs = [
  { key: 'pending', label: '待制作', status: 1, accepted: false, icon: CreateOutline },
  { key: 'preparing', label: '制作中', status: 1, accepted: true, icon: FastFoodOutline },
  { key: 'ready', label: '待取餐', status: 2, icon: NotificationsOutline },
  { key: 'done', label: '已完成', status: 3, icon: CheckmarkCircleOutline },
  { key: 'cancelled', label: '已取消', status: 4, icon: CloseCircleOutline },
]

function switchTab(key) { tab.value = key; selectedId.value = null; currentPage.value = 1; fetchOrders() }

const selected = computed(() => orders.value.find(o => o.orderId === selectedId.value))

function getManagedCanteenId() {
  return user.managedCanteenId || (() => { try { return JSON.parse(localStorage.getItem('managedCanteenId') || 'null') } catch { return null } })()
}
function getManagedWindowId() {
  return user.managedWindowId || (() => { try { return JSON.parse(localStorage.getItem('managedWindowId') || 'null') } catch { return null } })()
}

// ========== 拉取订单列表（分页） ==========
async function fetchOrders() {
  const cid = getManagedCanteenId()
  const wid = getManagedWindowId()
  const params = { currentPage: currentPage.value, pageSize: pageSize.value }
  if (cid) params.canteenId = cid
  else if (wid) params.windowId = wid
  if (!params.canteenId && !params.windowId) { console.warn('OrderManage: no window/canteen'); return }

  const t = tabs.find(t => t.key === tab.value)
  if (t) {
    params.status = t.status
    if (t.accepted !== undefined) params.accepted = t.accepted
  }

  // 仅首次加载显示骨架屏，切换tab/筛选时静默刷新
  if (initLoading.value) loading.value = true
  try {
    const res = await orderApi.list(params)
    const pageData = res.data || {}
    orders.value = pageData.records || []
    total.value = pageData.total || 0
  } catch { orders.value = []; total.value = 0 }
  finally {
    loading.value = false
    initLoading.value = false
  }
}

// ========== 拉取统计（独立API，不分页） ==========
async function fetchStats() {
  const cid = getManagedCanteenId()
  const wid = getManagedWindowId()
  const params = {}
  if (cid) params.canteenId = cid
  else if (wid) params.windowId = wid
  if (!params.canteenId && !params.windowId) return
  try {
    const res = await orderApi.getStats(params)
    statsCounts.value = res.data || { pending: 0, preparing: 0, ready: 0, done: 0, cancelled: 0, total: 0 }
  } catch {}
}

// 统一刷新：列表 + 统计
async function refreshAll() {
  await Promise.all([fetchOrders(), fetchStats()])
}

watch(pageSize, () => { currentPage.value = 1; fetchOrders() })

async function initPage() {
  await refreshAll()
}
function refresh() { refreshAll() }
onMounted(initPage)

async function selectOrder(row) {
  selectedId.value = row.orderId
  detailLoading.value = true
  try {
    const res = await orderApi.detail(row.orderId)
    if (res.data) {
      const idx = orders.value.findIndex(o => o.orderId === row.orderId)
      if (idx >= 0) orders.value[idx] = { ...orders.value[idx], ...res.data }
    }
  } catch {}
  detailLoading.value = false
}

// 返回列表时刷新数据（操作可能改变了状态/分页）
function backToList() {
  selectedId.value = null
  refreshAll()
}

// ========== 操作（列表和详情共用） ==========
async function doStartPrepare(o) {
  if (!o) return
  try {
    await orderApi.startPrepare(o.orderId)
    o.acceptTime = new Date().toISOString()
    msg.success(`${o.pickupNo} 已接单`)
    await fetchStats()
  } catch { msg.error('操作失败') }
}

async function doFinish(o) {
  if (!o) return
  try {
    await orderApi.finish(o.orderId)
    o.status = 2
    msg.success(`${o.pickupNo} 制作完成`)
    await fetchStats()
    // 如果在列表中操作，状态变更后该订单可能不属于当前 tab 了，需要刷新列表
    if (!selectedId.value) await fetchOrders()
  } catch { msg.error('操作失败') }
}

async function remindPickup(o) {
  if (!o) return
  try {
    await orderApi.remind(o.orderId)
    msg.success(`已提醒 ${o.studentName} 取餐`)
  } catch { msg.error('操作失败') }
}

// 判断某个订单可执行的操作（列表和详情共用）
function getActions(o) {
  if (!o) return []
  const actions = []
  if (o.status === 1) {
    if (!o.acceptTime) {
      actions.push({ label: '接单', icon: CreateOutline, type: 'primary', action: () => doStartPrepare(o) })
    } else {
      actions.push({ label: '制作完成', icon: CheckmarkCircleOutline, type: 'success', action: () => doFinish(o) })
    }
  }
  if (o.status === 2) {
    actions.push({ label: '提醒取餐', icon: NotificationsOutline, type: 'warning', action: () => remindPickup(o) })
  }
  return actions
}

// 详情视图的操作（通过 computed）
const availableActions = computed(() => getActions(selected.value))
</script>

<template>
  <div class="admin-page">
    <!-- Header -->
    <div class="page-header">
      <div>
        <h1 class="page-title">订单管理</h1>
        <NText depth="2">{{ statsCounts.total }} 个订单</NText>
      </div>
      <div style="display:flex;align-items:center;gap:8px;">
        <NButton v-if="!selectedId" circle @click="refresh"><template #icon><NIcon :component="RefreshOutline" /></template></NButton>
      </div>
    </div>

    <!-- List View -->
    <template v-if="!selectedId">
      <!-- Tabs -->
      <div class="tabs-bar">
        <button v-for="t in tabs" :key="t.key" class="tab-btn" :class="{ active: tab === t.key }" @click="switchTab(t.key)">
          <NIcon :component="t.icon" size="16" /> {{ t.label }}
          <NBadge v-if="statsCounts[t.key]" :value="statsCounts[t.key]" type="info" :processing="tab === t.key" style="margin-left:4px;" />
        </button>
      </div>

      <!-- Order Cards -->
      <NSkeleton v-if="loading" v-for="i in 4" :key="i" height="84px" style="margin-bottom:8px;border-radius:var(--radius-md);" />
      <NEmpty v-else-if="!orders.length" description="没有订单" />
      <div v-else class="order-list">
        <NCard v-for="o in orders" :key="o.orderId" hoverable class="order-card" @click="selectOrder(o)">
          <div class="order-row">
            <div class="pickup-badge">{{ o.pickupNo }}</div>
            <div style="flex:1;min-width:0;">
              <div style="display:flex;align-items:center;gap:8px;">
                <NText strong>{{ o.studentName }}</NText>
                <NTag :type="getDisplayStatusType(o)" size="small" round>{{ getDisplayStatus(o) }}</NTag>
              </div>
              <NText depth="3" style="font-size:0.8rem;">{{ o.pickupTimeSlot }} · {{ o.createTime?.slice(5,16) }}</NText>
            </div>
            <NText style="font-family:var(--font-display);font-size:1.1rem;color:var(--color-primary);white-space:nowrap;">¥{{ o.totalAmount }}</NText>
            <!-- 列表内操作按钮 -->
            <div class="list-actions" v-if="getActions(o).length" @click.stop>
              <NButton v-for="act in getActions(o)" :key="act.label" :type="act.type" size="small" round @click="act.action"><template #icon><NIcon :component="act.icon" size="14" /></template>{{ act.label }}</NButton>
            </div>
          </div>
        </NCard>
      </div>

      <!-- Pagination -->
      <div style="margin-top:20px;display:flex;justify-content:center;" v-if="total > 0">
        <NPagination
          v-model:page="currentPage"
          v-model:page-size="pageSize"
          :item-count="total"
          :page-sizes="[10, 20, 50]"
          show-size-picker
          show-quick-jumper
          @update:page="fetchOrders"
        />
      </div>
    </template>

    <!-- Detail View -->
    <template v-else-if="selected">
      <NButton text size="large" @click="backToList" style="margin-bottom:16px;">
        <template #icon><NIcon :component="ArrowBackOutline" /></template>返回列表
      </NButton>

      <NCard class="detail-card">
        <div class="detail-top">
          <div class="pickup-badge large">{{ selected.pickupNo }}</div>
          <div style="flex:1;">
            <div style="display:flex;align-items:center;gap:10px;">
              <NText strong style="font-size:1.3rem;">{{ selected.studentName }}</NText>
              <NTag :type="getDisplayStatusType(selected)" round size="medium"><NIcon :component="statusIcon[selected.status]" size="14" style="margin-right:2px;" /> {{ getDisplayStatus(selected) }}</NTag>
            </div>
            <NText depth="3" style="font-size:0.8rem;">订单号 {{ selected.orderNo }} · {{ selected.createTime }}</NText>
          </div>
          <NText style="font-family:var(--font-display);font-size:1.8rem;color:var(--color-primary);">¥{{ selected.totalAmount }}</NText>
        </div>

        <NDivider />

        <div class="info-grid">
          <div class="info-item">
            <div class="info-label">取餐时段</div>
            <div class="info-value">{{ selected.pickupTimeSlot }}</div>
          </div>
          <div class="info-item">
            <div class="info-label">支付方式</div>
            <div class="info-value">{{ selected.paymentMethod || '-' }}</div>
          </div>
          <div class="info-item" v-if="selected.remark">
            <div class="info-label">备注</div>
            <div class="info-value">{{ selected.remark }}</div>
          </div>
        </div>

        <div class="section" v-if="selected.items">
          <NText depth="3" class="section-label">菜品明细</NText>
          <div class="items-box">
            <div v-for="(it, idx) in selected.items" :key="it.dishId || idx" class="item-row">
              <span>{{ it.dishName }} × {{ it.quantity }}</span>
              <span style="color:var(--color-primary);">¥{{ it.subtotal }}</span>
            </div>
          </div>
        </div>

        <div v-if="availableActions.length" class="section">
          <NDivider />
          <NText depth="3" class="section-label">操作</NText>
          <div style="display:flex;gap:10px;flex-wrap:wrap;">
            <NButton v-for="act in availableActions" :key="act.label" :type="act.type" size="large" round @click="act.action"><template #icon><NIcon :component="act.icon" size="16" /></template>{{ act.label }}</NButton>
          </div>
        </div>
      </NCard>
    </template>
  </div>
</template>

<style scoped>
.admin-page { padding: var(--space-lg); max-width: 1200px; margin: 0 auto; width: 100%; }
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20px; flex-wrap: wrap; gap: 12px; }
.page-title { font-family: var(--font-display); font-size: 1.6rem; margin: 0; }

.tabs-bar { display: flex; gap: 4px; margin-bottom: 16px; }
.tab-btn {
  display: flex; align-items: center; gap: 4px;
  padding: 10px 18px; border: 1px solid var(--color-border-light); border-radius: var(--radius-full);
  background: var(--color-surface); font-size: 0.88rem; font-weight: 500;
  color: var(--color-text-soft); cursor: pointer; transition: all .18s;
  font-family: inherit;
}
.tab-btn.active { background: var(--color-primary); color: #fff; border-color: var(--color-primary); font-weight: 600; }
.tab-btn:hover:not(.active) { border-color: var(--color-primary); }

.order-list { display: flex; flex-direction: column; gap: 8px; }
.order-card { border-radius: var(--radius-md) !important; cursor: pointer; transition: all .15s; }
.order-card:hover { transform: translateX(3px); border-color: var(--color-primary) !important; }
.order-row { display: flex; align-items: center; gap: 14px; }

.list-actions { display: flex; gap: 6px; flex-shrink: 0; }

.pickup-badge {
  background: var(--color-primary); color: #fff; font-weight: 700; font-family: var(--font-display);
  padding: 8px 14px; border-radius: var(--radius-sm); font-size: 1.1rem; min-width: 60px; text-align: center;
}
.pickup-badge.large { font-size: 1.5rem; padding: 10px 18px; }

.detail-card { border-radius: var(--radius-lg) !important; padding: 8px; }
.detail-top { display: flex; align-items: center; gap: 16px; flex-wrap: wrap; }
.info-grid { display: flex; gap: 24px; flex-wrap: wrap; margin: 12px 0; }
.info-item { }
.info-label { font-size: 0.75rem; color: var(--color-text-soft); text-transform: uppercase; letter-spacing: .5px; }
.info-value { font-size: 0.95rem; font-weight: 500; }

.section { margin-top: 16px; }
.section-label { display: block; font-size: 0.78rem; margin-bottom: 8px; text-transform: uppercase; letter-spacing: .5px; }
.items-box { background: var(--color-bg); padding: 12px 16px; border-radius: var(--radius-md); }
.item-row { display: flex; justify-content: space-between; padding: 4px 0; font-size: 0.92rem; }
</style>
