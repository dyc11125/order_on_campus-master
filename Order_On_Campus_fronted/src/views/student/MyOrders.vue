<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { NButton, NIcon, NCard, NTag, NEmpty, NText, NDivider, NModal, NRate, NInput, useMessage } from 'naive-ui'
import { ChevronForwardOutline, ArrowBackOutline, FastFoodOutline, CreateOutline, NotificationsOutline, CheckmarkCircleOutline, CloseCircleOutline, WalletOutline, CashOutline, StarOutline } from '@vicons/ionicons5'
import { orderApi } from '@/api/order'
import { evaluationApi } from '@/api/evaluation'
import { startAlipayPay } from '@/utils/alipay'

const router = useRouter()
const msg = useMessage()
const tab = ref('all')

const statusMap = {
  0: { text: '待支付', type: 'warning', color: '#E8A44C' },
  1: { text: '待制作', type: 'info', color: '#5D9FD4' },
  2: { text: '待取餐', type: 'success', color: '#2D8B6E' },
  3: { text: '已取餐', type: 'default', color: '#7C8A9A' },
  4: { text: '已取消', type: 'error', color: '#D9534F' },
}

const tabOptions = [
  { key: 'all', label: '全部' },
  { key: 'unpaid', label: '待支付', statuses: [0], color: '#E8A44C' },
  { key: 'pending', label: '待制作', statuses: [1], color: '#5D9FD4' },
  { key: 'active', label: '待取餐', statuses: [2], color: '#2D8B6E' },
  { key: 'done', label: '已完成', statuses: [3], color: '#7C8A9A' },
  { key: 'canceled', label: '已取消', statuses: [4], color: '#D9534F' },
]

const orders = ref([])
const selectedId = ref(null)
const showDetail = ref(false)  // mobile: toggle list/detail

const isMobile = ref(window.innerWidth <= 768)
window.addEventListener('resize', () => { isMobile.value = window.innerWidth <= 768 })

const filteredOrders = computed(() => {
  let list = [...orders.value]
  const opt = tabOptions.find(t => t.key === tab.value)
  if (opt && opt.statuses) list = list.filter(o => opt.statuses.includes(o.status))
  return list
})

const selected = computed(() => orders.value.find(o => o.orderId === selectedId.value))

function select(id) {
  selectedId.value = id
  if (isMobile.value) showDetail.value = true
}

function backToList() {
  showDetail.value = false
}

function statusIcon(status) {
  if (status === 0) return WalletOutline
  if (status === 2) return NotificationsOutline
  if (status === 1) return FastFoodOutline
  if (status === 3) return CheckmarkCircleOutline
  if (status === 4) return CloseCircleOutline
  return CreateOutline
}

// ========== 倒计时逻辑 ==========
const now = ref(Date.now())
let timer = null

function getCountdown(orderItem) {
  if (!orderItem || orderItem.status !== 0 || !orderItem.payExpireTime) return ''
  const expire = new Date(orderItem.payExpireTime).getTime()
  const diff = expire - now.value
  if (diff <= 0) return '已超时'
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

const showPayModal = ref(false)
// 支付方式已收敛到支付宝，不再是用户可选项，所以这里不存 method 字段了
const payForm = ref({ orderId: null, totalAmount: 0, orderNo: '', pickupNo: '', windowName: '', items: [] })
const paying = ref(false)
const loadingPayDetail = ref(false)

async function doPay(o) {
  payForm.value = { orderId: o.orderId, totalAmount: o.totalAmount,
    orderNo: o.orderNo || '', pickupNo: o.pickupNo || '', windowName: o.windowName || '', items: [] }
  showPayModal.value = true
  // 加载订单详情获取菜品明细
  loadingPayDetail.value = true
  try {
    const res = await orderApi.detail(o.orderId)
    if (res.data) {
      payForm.value.orderNo = res.data.orderNo
      payForm.value.pickupNo = res.data.pickupNo
      payForm.value.windowName = res.data.windowInfo?.name || ''
      payForm.value.items = res.data.items || []
    }
  } catch {}
  loadingPayDetail.value = false
}

// 确认支付 → 发起支付宝支付并整页跳到收银台
//
// 改造前这里是「调 pay 接口 → 本地把 status 改成 1」，一行改动就"付完"了，
// 钱一分没动。现在是真跳走付款，回来时由回跳页向后端反查真实状态。
// 本页只有一笔订单，不涉及多单游标。
async function confirmPay() {
  paying.value = true
  const id = payForm.value.orderId

  const r = await startAlipayPay(id, { orderIds: [id], index: 0, from: '/orders' })

  // ok 时表单已提交、浏览器正在整页跳走：故意不把 paying 置回 false，挡住重复点击。
  // 失败路径必定走到下面两行，不存在按钮卡死在 loading 的风险。
  if (r.ok) return
  // toasted 表示 request.js 的拦截器已经弹过这条错误，别再弹第二条（见 utils/alipay.js 的返回值说明）
  if (!r.toasted) msg.error(r.msg || '发起支付失败')
  paying.value = false
}

function isExpired(o) {
  if (!o || !o.payExpireTime) return false
  const t = o.payExpireTime
  const expire = new Date(t.includes('T') ? t : t.replace(' ', 'T')).getTime()
  if (isNaN(expire)) return false
  return expire < Date.now()
}

async function doPickup(o) {
  try { await orderApi.confirmPickup(o.orderId, o.pickupNo); o.status = 3 } catch {}
}

const showEval = ref(false)
const evalForm = ref({ orderId: null, rating: 5, content: '', items: [] })

function doEvaluate(o) {
  evalForm.value = { orderId: o.orderId, rating: 5, content: '', items: [] }
  showEval.value = true
  orderApi.detail(o.orderId).then(res => {
    if (res.data) evalForm.value.items = res.data.items || []
  }).catch(() => {})
}

async function submitEval() {
  try {
    await evaluationApi.create({ orderId: evalForm.value.orderId, rating: evalForm.value.rating, content: evalForm.value.content })
    showEval.value = false
  } catch {}
}

onMounted(async () => {
  timer = setInterval(() => { now.value = Date.now() }, 1000)
  try { const res = await orderApi.list(); orders.value = res.data.records || [] }
  catch { orders.value = [] }
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<template>
  <div class="layout-root">
    <div class="layout-header">
      <h1 style="margin:0;">我的订单</h1>
      <NText depth="2">共 {{ orders.length }} 单</NText>
    </div>

      <div class="split-layout">
        <!-- ===== Left: Order List ===== -->
        <div class="left-panel" :class="{ 'mobile-hidden': isMobile && showDetail }">
          <!-- Tabs -->
          <div class="tabs-bar">
            <button
              v-for="t in tabOptions" :key="t.key"
              class="tab-btn" :class="{ active: tab === t.key }"
              :style="tab === t.key && t.color ? { '--tab-color': t.color } : {}"
              @click="tab = t.key"
            >
              <span v-if="t.color" class="tab-dot" :style="{ background: t.color }"></span>
              {{ t.label }}
            </button>
          </div>

          <!-- Order List -->
          <div class="order-list">
            <button
              v-for="o in filteredOrders" :key="o.orderId"
              class="order-item"
              :class="{ active: selectedId === o.orderId }"
              @click="select(o.orderId)"
            >
              <div class="oi-left">
                <div class="oi-status-icon"><NIcon size="20" :component="statusIcon(o.status)" /></div>
                <NTag :type="statusMap[o.status]?.type || 'default'" size="small" round>
                  {{ statusMap[o.status]?.text || '未知' }}
                </NTag>
              </div>
              <div class="oi-info">
                <div class="oi-pickup">
                  取餐号 {{ o.pickupNo }}
                  <NTag v-if="o.seckillActivityId" type="error" size="tiny" round :bordered="false" style="margin-left:6px;">秒杀</NTag>
                </div>
                <div class="oi-meta">{{ o.windowName }} · {{ o.pickupTimeSlot }}</div>
              </div>
              <div class="oi-amount">¥{{ o.totalAmount }}</div>
            </button>

            <NEmpty v-if="!filteredOrders.length" description="该分类暂无订单" style="padding:60px 0;" />
          </div>
        </div>

        <!-- ===== Right: Order Preview ===== -->
        <div class="right-panel" :class="{ 'mobile-show': isMobile && showDetail }">
          <NCard v-if="selected" class="detail-card" :bordered="true">
          <!-- Back button -->
          <div class="detail-back">
            <NButton size="small" round @click="backToList">
              <template #icon><NIcon :component="ArrowBackOutline" size="16" /></template>
              返回列表
            </NButton>
          </div>

          <!-- Status Hero -->
          <div class="status-hero" :class="'s' + selected.status">
            <div class="sh-top">
              <span class="sh-badge">{{ statusMap[selected.status]?.text }}</span>
              <span class="sh-time">{{ selected.pickupTimeSlot }}</span>
            </div>
            <div class="sh-body">
              <div class="sh-pickup">
                <span class="sh-pickup-label">取餐号</span>
                <span class="sh-pickup-num">{{ selected.pickupNo }}</span>
              </div>
              <div class="sh-divider"></div>
              <div class="sh-meta">
                <div class="sh-window">{{ selected.windowName }}</div>
                <div class="sh-total">¥{{ selected.totalAmount }}</div>
              </div>
            </div>
            <!-- 待支付倒计时 -->
            <div v-if="selected.status === 0 && selected.payExpireTime" class="sh-countdown">
              <span class="countdown-label">⏱ 支付剩余时间</span>
              <span class="countdown-time">{{ getCountdown(selected) }}</span>
            </div>
            <div class="sh-accent"></div>
          </div>

          <!-- Info -->
          <div class="detail-section" style="margin-top:16px;">
            <div class="info-row">
              <NText depth="3" class="info-label">下单时间</NText>
              <NText>{{ selected.createTime }}</NText>
            </div>
            <div class="info-row">
              <NText depth="3" class="info-label">取餐时段</NText>
              <NText>{{ selected.pickupTimeSlot }}</NText>
            </div>
            <div class="info-row">
              <NText depth="3" class="info-label">窗口</NText>
              <NText>{{ selected.windowName }}</NText>
            </div>
          </div>

          <NDivider style="margin:8px 0;" />

          <!-- Actions -->
          <div style="margin-top:16px;display:flex;flex-direction:column;gap:8px;">
            <NButton v-if="selected.status === 0 && !isExpired(selected)" type="warning" size="large" round block @click="doPay(selected)">
              立即支付 ¥{{ selected.totalAmount }}
            </NButton>
            <NText v-if="selected.status === 0 && isExpired(selected)" depth="3" style="text-align:center;display:block;">⏰ 支付已过期</NText>
            <NButton v-if="selected.status === 2" type="success" size="large" round block @click="doPickup(selected)">
              确认取餐
            </NButton>
            <NButton v-if="selected.status === 3" type="primary" size="large" round block @click="doEvaluate(selected)">
              去评价
            </NButton>
            <NButton type="default" size="large" round block @click="router.push(`/orders/${selected.orderId}`)">
              查看完整详情
              <template #icon><NIcon :component="ChevronForwardOutline" /></template>
            </NButton>
          </div>
        </NCard>

        <NEmpty v-else description="还没有订单" style="margin-top:120px;">
          <template #extra><NButton type="primary" round @click="router.push('/')">去点餐</NButton></template>
        </NEmpty>
      </div>
    </div>

    <!-- Payment Modal -->
    <NModal v-model:show="showPayModal" preset="card" title="确认支付" style="width:480px;border-radius:var(--radius-xl);">
      <div style="display:flex;flex-direction:column;gap:20px;">
        <div style="text-align:center;padding:12px 0;">
          <NTag type="warning" size="large" round>待支付</NTag>
        </div>
        <div style="background:var(--color-bg);border-radius:var(--radius-md);padding:16px;display:flex;justify-content:space-between;align-items:center;">
          <div>
            <NText depth="3" style="font-size:0.85rem;display:block;">订单号 {{ payForm.orderNo }}</NText>
            <NText strong style="font-size:1.05rem;">取餐号 {{ payForm.pickupNo }}</NText>
            <NText depth="3" style="font-size:0.85rem;display:block;margin-top:2px;">{{ payForm.windowName }}</NText>
          </div>
          <NText style="font-family:var(--font-display);font-size:1.6rem;color:var(--color-primary);">¥{{ payForm.totalAmount }}</NText>
        </div>
        <div v-if="payForm.items.length" style="background:var(--color-bg);border-radius:var(--radius-md);padding:12px 16px;">
          <NText depth="2" style="font-size:0.8rem;display:block;margin-bottom:8px;">菜品明细</NText>
          <div v-for="it in payForm.items" :key="it.dishName" style="display:flex;justify-content:space-between;padding:3px 0;font-size:0.9rem;">
            <span>{{ it.dishName }} × {{ it.quantity }}</span>
            <span style="color:var(--color-primary);">¥{{ it.subtotal }}</span>
          </div>
        </div>
        <NDivider />
        <div>
          <NText depth="2" style="display:block;margin-bottom:8px;">支付方式</NText>
          <!-- 只留支付宝，不再做成可选项（理由见 Cart.vue 同一处：不留"能选但是假的"） -->
          <NText strong>支付宝</NText>
        </div>
        <NDivider />
        <div style="display:flex;align-items:center;justify-content:space-between;">
          <NText depth="2">请确认支付</NText>
          <NButton type="primary" size="large" round :loading="paying" @click="confirmPay">
            <template #icon><NIcon :component="WalletOutline" /></template>确认支付 ¥{{ payForm.totalAmount }}
          </NButton>
        </div>
      </div>
    </NModal>

    <!-- Evaluation Modal -->
    <NModal v-model:show="showEval" preset="card" title="评价" style="width:440px;border-radius:var(--radius-xl);">
      <div style="display:flex;flex-direction:column;gap:16px;">
        <div v-if="evalForm.items.length" style="background:var(--color-bg);border-radius:var(--radius-md);padding:12px 16px;">
          <NText depth="2" style="font-size:0.8rem;display:block;margin-bottom:6px;">订单菜品</NText>
          <div v-for="it in evalForm.items" :key="it.dishName" style="display:flex;justify-content:space-between;padding:2px 0;font-size:0.85rem;">
            <span>{{ it.dishName }} × {{ it.quantity }}</span>
            <span style="color:var(--color-primary);">¥{{ it.subtotal }}</span>
          </div>
        </div>
        <div style="text-align:center;">
          <NText depth="2" style="display:block;margin-bottom:8px;">给个评分吧</NText>
          <NRate v-model:value="evalForm.rating" size="large" />
        </div>
        <NInput v-model:value="evalForm.content" type="textarea" placeholder="说说你的用餐体验..." :autosize="{ minRows: 3 }" />
        <NButton type="primary" size="large" round block @click="submitEval">
          <template #icon><NIcon :component="StarOutline" /></template>提交评价
        </NButton>
      </div>
    </NModal>
  </div>
</template>

<style scoped>
.layout-root {
  padding: var(--space-lg); max-width: 1600px; margin: 0 auto;
  width: 100%; display: flex; flex-direction: column;
}
.layout-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: var(--space-md); flex-shrink: 0; }
.split-layout { display: flex; gap: 16px; flex: 1; min-height: 0; }

/* ===== Left ===== */
.left-panel {
  width: 380px; min-width: 300px; flex-shrink: 0; display: flex; flex-direction: column;
  background: var(--color-surface); border-radius: var(--radius-lg);
  border: 1px solid var(--color-border-light); overflow: hidden;
}
.tabs-bar {
  display: flex; border-bottom: 1px solid var(--color-border-light); flex-shrink: 0;
  overflow-x: auto; scrollbar-width: none; -webkit-overflow-scrolling: touch;
}
.tabs-bar::-webkit-scrollbar { display: none; height: 0; }
.tab-btn {
  flex: 1; min-width: 0; padding: 10px 6px; border: none; background: transparent;
  font-size: 0.78rem; font-weight: 600; color: var(--color-text-soft);
  cursor: pointer; position: relative; transition: all .18s; font-family: inherit;
  display: flex; align-items: center; justify-content: center; gap: 3px;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.tab-btn::after {
  content: ''; position: absolute; bottom: 0; left: 20%; right: 20%;
  height: 3px; border-radius: 2px;
  background: var(--tab-color, var(--color-primary));
  transform: scaleX(0); transition: transform .2s;
}
.tab-btn.active { color: var(--tab-color, var(--color-primary)); font-weight: 600; }
.tab-btn.active::after { transform: scaleX(1); }
.tab-btn:hover { background: var(--color-bg); }
.tab-dot {
  width: 7px; height: 7px; border-radius: 50%; display: inline-block; flex-shrink: 0;
}

.order-list { flex: 1; overflow-y: auto; padding: 8px; display: flex; flex-direction: column; gap: 4px; }
.order-item {
  display: flex; align-items: center; gap: 12px; padding: 12px;
  border: none; border-radius: var(--radius-md); background: transparent;
  cursor: pointer; text-align: left; width: 100%;
  transition: all .18s var(--ease-out); font-family: inherit;
}
.order-item:hover { background: var(--color-bg); }
.order-item.active { background: var(--color-primary-soft); box-shadow: inset 3px 0 0 var(--color-primary); }
.oi-left { display: flex; flex-direction: column; align-items: center; gap: 4px; width: 52px; flex-shrink: 0; }
.oi-status-icon { font-size: 1.3rem; }
.oi-info { flex: 1; min-width: 0; }
.oi-pickup { font-size: 0.9rem; font-weight: 600; color: var(--color-text); }
.oi-meta { font-size: 0.75rem; color: var(--color-text-soft); margin-top: 2px; }
.oi-amount { font-family: var(--font-display); font-size: 1.1rem; color: var(--color-primary); flex-shrink: 0; }

/* ===== Right ===== */
.right-panel { flex: 1; overflow-y: auto; }
.detail-back {
  padding: 12px 4px 0;
  border-bottom: 1px solid var(--color-border-light);
  margin-bottom: 20px;
}
.detail-card { border-radius: var(--radius-lg) !important; padding: 0; overflow: hidden; }
.status-hero {
  position: relative; padding: 24px 24px 20px; overflow: hidden;
  display: flex; flex-direction: column; gap: 16px;
}
/* Status color themes */
.s0 .sh-badge { background: #E8A44C; } .s0 .sh-accent { background: #E8A44C; }
.s1 .sh-badge { background: #5D9FD4; } .s1 .sh-accent { background: #5D9FD4; }
.s2 .sh-badge { background: #2D8B6E; } .s2 .sh-accent { background: #2D8B6E; }
.s3 .sh-badge { background: #7C8A9A; } .s3 .sh-accent { background: #7C8A9A; }
.s4 .sh-badge { background: #D9534F; } .s4 .sh-accent { background: #D9534F; }
.s0 { background: #FDF3E4; } .s1 { background: #F0F5FA; } .s2 { background: #EFF7F3; }
.s3 { background: #F4F5F6; } .s4 { background: #FDF0EF; }
[data-theme="dark"] .s0 { background: rgba(232,164,76,0.12); } [data-theme="dark"] .s1 { background: #1A2330; }
[data-theme="dark"] .s2 { background: #182B22; } [data-theme="dark"] .s3 { background: #1E2022; }
[data-theme="dark"] .s4 { background: #2E1C1B; }

.sh-top { display: flex; align-items: center; justify-content: space-between; }
.sh-badge {
  font-size: 0.7rem; font-weight: 700; text-transform: uppercase;
  letter-spacing: 1.2px; padding: 3px 12px; border-radius: 3px;
  color: #fff; display: inline-block;
}
.sh-time { font-size: 0.75rem; color: var(--color-text-soft); letter-spacing: 0.3px; }

.sh-body { display: flex; align-items: flex-end; gap: 20px; }
.sh-pickup { display: flex; flex-direction: column; }
.sh-pickup-label {
  font-size: 0.72rem; text-transform: uppercase; letter-spacing: 1.5px;
  color: var(--color-text-soft); margin-bottom: 2px;
}
.sh-pickup-num {
  font-family: 'DM Sans', 'SF Mono', monospace;
  font-size: 3.2rem; font-weight: 700; line-height: 1;
  color: var(--color-text);
}
.sh-divider {
  width: 1px; align-self: stretch;
  background: var(--color-border-light); flex-shrink: 0;
}
.sh-meta { display: flex; flex-direction: column; gap: 4px; padding-bottom: 4px; }
.sh-window { font-size: 0.85rem; color: var(--color-text); font-weight: 500; }
.sh-total {
  font-family: 'DM Sans', 'SF Mono', monospace;
  font-size: 1.4rem; font-weight: 700; color: var(--color-primary);
}
.sh-accent {
  position: absolute; top: 0; right: 0;
  width: 6px; height: 60px; border-radius: 0 0 0 4px;
}
.sh-countdown {
  display: flex; align-items: center; justify-content: center; gap: 8px;
  padding: 8px 16px;
  background: rgba(232, 164, 76, 0.15);
  border-radius: 8px;
  margin-top: -8px;
}
.countdown-label {
  font-size: 0.75rem;
  color: #E8A44C;
}
.countdown-time {
  font-family: 'DM Sans', 'SF Mono', monospace;
  font-size: 1.1rem;
  font-weight: 700;
  color: #E8A44C;
}
.detail-section { padding: 0 20px; }
.info-row { display: flex; justify-content: space-between; padding: 8px 0; border-bottom: 1px solid var(--color-border-light); }
.info-label { font-size: 0.85rem; }

@media (max-width: 768px) {
  .left-panel { width: 100%; max-height: none; }
  .left-panel.mobile-hidden { display: none; }
  .right-panel { display: none; }
  .right-panel.mobile-show {
    display: block;
    position: fixed; top: 0; left: 0; right: 0; bottom: 0; z-index: 100;
    background: var(--color-bg);
    overflow-y: auto;
    padding: 80px 16px 16px;
    animation: slideInRight .25s ease-out;
  }
  .layout-root { height: auto; padding: var(--space-md); }
  .detail-back { margin-bottom: 10px;margin-top: -3px; }
}
@keyframes slideInRight {
  from { opacity: 0; transform: translateX(60px); }
  to { opacity: 1; transform: translateX(0); }
}

@media (max-width: 480px) {
  .layout-root { padding: var(--space-sm); }
  .order-header { flex-wrap: wrap; gap: 8px; }
  .order-header .n-tag { margin-left: 0; }
}
</style>
