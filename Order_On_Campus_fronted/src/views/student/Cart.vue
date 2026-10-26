<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useCartStore } from '@/store/cart'
import { orderApi } from '@/api/order'
import {
  NButton, NIcon, NCard, NEmpty, NInputNumber, NSelect, NTag, NText,
  NModal, NInput, NDivider, NCheckbox, NTooltip, NSpin, useMessage
} from 'naive-ui'
import { TrashOutline, ChevronBackOutline, WalletOutline, CashOutline, RemoveOutline, AddOutline, CartOutline } from '@vicons/ionicons5'
import { startAlipayPay } from '@/utils/alipay'

const router = useRouter()
const cart = useCartStore()
const msg = useMessage()

onMounted(async () => {
  await cart.fetch()
  checkedIds.value = new Set(cart.items.map(i => i.id))
})

const showPayModal = ref(false)
const orderForm = ref({ pickupTimeSlot: '11:30-12:00', remark: '', paymentMethod: 'alipay' })
const submitting = ref(false)
const paying = ref(false)
const checkedIds = ref(new Set())
const windowFilter = ref('all')

// 下单后的中间态：已生成待支付订单（单个或多个）
const createdOrders = ref([]) // [{ orderId, orderNo, totalAmount, pickupNo, windowName, items }]
const batchMode = ref(false) // 多窗口下单
// 注：这里原来还有个 payIndex（"当前支付到第几个"）。接了真支付之后它必然恒为 0——
// 整页跳走会销毁本组件，永远没有机会自增——所以连同它驱动的进度条一起删掉了，
// 免得留一个只会显示 1/N 的假进度。多笔的游标改由回跳页从 sessionStorage 读。

// 切换窗口筛选时自动全选当前列表
import { watch } from 'vue'
watch(windowFilter, () => {
  checkedIds.value = new Set(filteredItems.value.map(i => i.id))
})

// 从购物车数据中提取唯一窗口，只有1个窗口时自动选中
const cartWindows = computed(() => {
  const map = new Map()
  cart.items.forEach(i => { if (i.windowId) map.set(i.windowId, i.windowName) })
  const list = Array.from(map, ([id, name]) => ({ id, name }))
  if (list.length === 1 && windowFilter.value !== list[0].id) {
    windowFilter.value = list[0].id
  }
  return list
})

// 当前窗口筛选后的菜品
const filteredItems = computed(() => {
  if (windowFilter.value === 'all') return cart.items
  return cart.items.filter(i => i.windowId === windowFilter.value)
})

// 所有窗口选中项的总计
const checkedTotal = computed(() =>
  allCheckedItems.value.reduce((s, i) => s + (i.subtotal || 0), 0)
)
const filteredCount = computed(() => filteredItems.value.length)

const allChecked = computed({
  get: () => filteredCount.value > 0 && filteredItems.value.every(i => checkedIds.value.has(i.id)),
  set: (v) => {
    const next = new Set(v ? filteredItems.value.map(i => i.id) : [])
    // 保留其他窗口的选中状态
    cart.items.filter(i => !filteredItems.value.includes(i)).forEach(i => { if (checkedIds.value.has(i.id)) next.add(i.id) })
    checkedIds.value = next
  }
})

function toggleCheck(id) {
  const next = new Set(checkedIds.value)
  if (next.has(id)) next.delete(id)
  else next.add(id)
  checkedIds.value = next
}

const timeSlots = [
  { label: '11:00-11:30', value: '11:00-11:30' },
  { label: '11:30-12:00', value: '11:30-12:00' },
  { label: '12:00-12:30', value: '12:00-12:30' },
  { label: '12:30-13:00', value: '12:30-13:00' },
  { label: '17:00-17:30', value: '17:00-17:30' },
  { label: '17:30-18:00', value: '17:30-18:00' },
]

async function doRemove(item) {
  try { await cart.remove(item.id) } catch {}
}

async function changeQty(item, delta) {
  const newQty = (item.quantity || 1) + delta
  if (newQty < 1) return
  try { await cart.update(item.id, newQty); await cart.fetch() } catch {}
}

async function doBatchRemove() {
  if (checkedIds.value.size === 0) return
  try {
    await cart.batchRemove([...checkedIds.value])
    checkedIds.value = new Set()
  } catch {}
}

// 全部选中的菜品（不受窗口筛选影响）
const allCheckedItems = computed(() =>
  cart.items.filter(i => checkedIds.value.has(i.id))
)

// 判断是否包含多个窗口
function hasMultiWindow() {
  const windows = new Set(allCheckedItems.value.map(i => i.windowId))
  return windows.size > 1
}

// 点"去下单"
async function goToCheckout() {
  const checked = allCheckedItems.value
  if (!checked.length) { msg.warning('请选择要下单的菜品'); return }

  const multi = hasMultiWindow()
  batchMode.value = multi
  createdOrders.value = []
  showPayModal.value = true
  submitting.value = true

  try {
    const items = checked.map(i => ({ dishId: i.dishId, quantity: i.quantity }))
    const body = {
      items,
      pickupTimeSlot: orderForm.value.pickupTimeSlot,
      remark: orderForm.value.remark,
      paymentMethod: orderForm.value.paymentMethod
    }
    if (!multi) {
      body.windowId = checked[0].windowId
    }
    const res = await orderApi.create(body)
    // 后端返回单个对象或数组
    const orders = Array.isArray(res.data) ? res.data : [res.data]
    createdOrders.value = orders

    // 清空购物车中已下单的商品
    const checkedIdsList = checked.map(i => i.id)
    await cart.batchRemove(checkedIdsList)
  } catch (e) {
    console.error('[Cart] 创建订单失败:', e)
    msg.error(e?.response?.data?.msg || e?.message || '创建订单失败')
    showPayModal.value = false
  }
  finally { submitting.value = false }
}

// 当前要支付的订单：这一批里的第一笔。后面的几笔由回跳页带着往前走
const currentPayOrder = computed(() => createdOrders.value[0] || null)

// 确认支付 → 发起支付宝支付并整页跳到收银台
//
// 和改造前最大的差别：**原来那个 "payIndex++ 付下一笔" 的循环没有了**。
// 真实支付必须整页跳走，本组件连同 createdOrders / payIndex 一起销毁，
// 循环没法在组件里活着。多单的游标现在交给 sessionStorage，
// 由回跳页（PayResult.vue）负责「继续支付下一笔」——三个入口共用同一套逻辑，
// 「在购物车里能付、在订单页付不了」这类问题才不会再冒出来。
async function doPayInCart() {
  const order = currentPayOrder.value
  if (!order) return
  paying.value = true

  const r = await startAlipayPay(order.orderId, {
    orderIds: createdOrders.value.map(o => o.orderId),
    index: 0,
    // 全部付完后回订单列表：与改造前"付完 router.push('/orders')"的行为保持一致
    from: '/orders'
  })

  // ok 时表单已提交，浏览器正在整页跳走。这里**故意不把 paying 置回 false**——
  // 页面在等支付宝响应期间仍可见，按钮若恢复可点，用户就会再点一次、再提交一次表单。
  // （失败路径一定会走到下面两行，所以不存在"按钮卡死在 loading"的风险。）
  if (r.ok) return
  // toasted 表示 request.js 的拦截器已经弹过这条错误，别再弹第二条（见 utils/alipay.js 的返回值说明）
  if (!r.toasted) msg.error(r.msg || '发起支付失败')
  paying.value = false
}
</script>

<template>
  <div class="cart-page">
    <div style="margin-bottom:var(--space-md);display:flex;align-items:center;gap:12px;flex-wrap:wrap;">
      <NButton text @click="router.push('/')"><template #icon><NIcon :component="ChevronBackOutline" /></template></NButton>
      <h1 style="margin:0;">购物车</h1>
      <NTag v-if="cart.itemCount" size="small">{{ cart.itemCount }} 件</NTag>
      <div style="flex:1;"></div>
      <NCheckbox v-if="cart.itemCount" v-model:checked="allChecked">全选</NCheckbox>
      <NButton v-if="checkedIds.size > 0" type="error" size="small" round @click="doBatchRemove">删除选中({{ checkedIds.size }})</NButton>
    </div>

    <!-- Window Filter -->
    <div v-if="cartWindows.length > 0" style="margin-bottom:12px;display:flex;gap:6px;flex-wrap:wrap;">
      <NButton :type="windowFilter === 'all' ? 'primary' : 'default'" round size="small" @click="windowFilter = 'all'">全部</NButton>
      <NButton v-for="w in cartWindows" :key="w.id" :type="windowFilter === w.id ? 'primary' : 'default'" round size="small" @click="windowFilter = w.id">{{ w.name }}</NButton>
    </div>

    <NEmpty v-if="!filteredCount" description="该分类下没有商品">
      <template #extra><NButton type="primary" round @click="windowFilter = 'all'">查看全部</NButton></template>
    </NEmpty>

    <div v-else>
      <NCard v-for="item in filteredItems" :key="item.id" class="cart-item" style="margin-bottom:12px;border:1px solid var(--color-border);border-radius:var(--radius-md);">
        <div style="display:flex;align-items:center;gap:16px;">
          <NCheckbox :checked="checkedIds.has(item.id)" @update:checked="toggleCheck(item.id)" />
          <NIcon size="28" :component="CartOutline" color="var(--color-primary)" style="width:48px;text-align:center;" />
          <div style="flex:1;">
            <NText strong>{{ item.dishName }}</NText>
            <NText depth="3" style="display:block;font-size:0.85rem;">{{ item.windowName }}</NText>
          </div>
          <div style="display:flex;align-items:center;gap:4px;">
            <NButton size="tiny" circle @click="changeQty(item, -1)" :disabled="item.quantity <= 1"><template #icon><NIcon :component="RemoveOutline" size="12" /></template></NButton>
            <NText style="min-width:24px;text-align:center;font-weight:600;">{{ item.quantity }}</NText>
            <NButton size="tiny" circle @click="changeQty(item, 1)"><template #icon><NIcon :component="AddOutline" size="12" /></template></NButton>
          </div>
          <NText style="font-family:var(--font-display);font-size:1.05rem;color:var(--color-primary);min-width:50px;text-align:right;">¥{{ ((item.dishPrice || 0) * (item.quantity || 0)).toFixed(2) }}</NText>
          <NButton text type="error" size="small" @click="doRemove(item)"><template #icon><NIcon :component="TrashOutline" /></template></NButton>
        </div>
      </NCard>

      <!-- Total -->
      <NCard style="border-radius:var(--radius-lg);margin-top:var(--space-md);" :bordered="true">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <div>
            <NText depth="2">选中合计</NText>
            <p style="font-family:var(--font-display);font-size:2rem;color:var(--color-primary);margin:0;">¥{{ checkedTotal.toFixed(2) }}</p>
            <NText v-if="!allCheckedItems.length" depth="3" style="font-size:0.8rem;">请先勾选要下单的菜品</NText>
          </div>
          <NButton type="primary" size="large" round :disabled="!allCheckedItems.length" @click="goToCheckout">
            <template #icon><NIcon :component="WalletOutline" /></template>
            去下单
          </NButton>
        </div>
      </NCard>
    </div>

    <!-- Payment Modal -->
    <NModal v-model:show="showPayModal" preset="card"
      :title="submitting ? '正在创建订单...' : '确认支付'"
      :mask-closable="!submitting"
      :close-on-esc="!submitting"
      style="width:480px;border-radius:var(--radius-xl);">
      <div style="display:flex;flex-direction:column;gap:20px;">
        <!-- 创建中 -->
        <template v-if="submitting">
          <div style="text-align:center;padding:40px 0;">
            <NSpin size="large" />
            <NText depth="2" style="display:block;margin-top:16px;">正在生成订单，请稍候...</NText>
          </div>
        </template>

        <!-- 订单已生成，逐笔支付 -->
        <template v-else-if="currentPayOrder">
          <!-- 多订单提示：这里只说"这一批共有几笔、先付哪一笔"。
               改造前这里是一排 ✅/💳/⏳ 的进度标签，跟着 payIndex 往前走——
               但真实支付要整页跳走，本组件连同 payIndex 一起销毁，
               在这一页它永远停在 0，留着就是个**只会显示 1/N 的假进度条**。
               "付到第几笔了"由回跳页负责（它读 sessionStorage 里的游标）。 -->
          <div style="text-align:center;padding:4px 0;">
            <NTag :type="createdOrders.length > 1 ? 'warning' : 'default'" size="large" round>
              {{ createdOrders.length > 1 ? `本批共 ${createdOrders.length} 笔，先付这一笔` : '待支付' }}
            </NTag>
          </div>
          <div style="background:var(--color-bg);border-radius:var(--radius-md);padding:16px;display:flex;justify-content:space-between;align-items:center;">
            <div>
              <NText depth="3" style="font-size:0.85rem;display:block;">订单号 {{ currentPayOrder.orderNo }}</NText>
              <NText strong style="font-size:1.05rem;">取餐号 {{ currentPayOrder.pickupNo }}</NText>
              <NText depth="3" style="font-size:0.85rem;display:block;margin-top:2px;">{{ currentPayOrder.windowName }}</NText>
            </div>
            <NText style="font-family:var(--font-display);font-size:1.6rem;color:var(--color-primary);">
              ¥{{ currentPayOrder.totalAmount }}
            </NText>
          </div>
          <div v-if="currentPayOrder.items?.length" style="background:var(--color-bg);border-radius:var(--radius-md);padding:12px 16px;">
            <NText depth="2" style="font-size:0.8rem;display:block;margin-bottom:8px;">菜品明细</NText>
            <div v-for="(it, idx) in currentPayOrder.items" :key="idx" style="display:flex;justify-content:space-between;padding:3px 0;font-size:0.9rem;">
              <span>{{ it.dishName }} × {{ it.quantity }}</span>
              <span style="color:var(--color-primary);">¥{{ it.subtotal }}</span>
            </div>
          </div>
          <NDivider />
          <div>
            <NText depth="2" style="display:block;margin-bottom:8px;">支付方式</NText>
            <!-- 只留支付宝。不做成"选中但禁用"的灰选项——那仍然是"看得见但用不了"，
                 和删掉它的理由（不留"能选但是假的"）是同一条。 -->
            <NText strong>支付宝</NText>
          </div>
          <NDivider />
          <div style="display:flex;align-items:center;justify-content:space-between;">
            <NText depth="2">请确认支付</NText>
            <NButton type="primary" size="large" round :loading="paying" @click="doPayInCart">
              <template #icon><NIcon :component="WalletOutline" /></template>确认支付 ¥{{ currentPayOrder.totalAmount }}
            </NButton>
          </div>
        </template>
      </div>
    </NModal>
  </div>
</template>

<style scoped>
.cart-page {
  padding: var(--space-lg);
  max-width: 1200px;
  margin: 0 auto;
  width: 100%;
}

@media (max-width: 768px) {
  .cart-page {
    padding: var(--space-md);
  }
}

@media (max-width: 480px) {
  .cart-page {
    padding: var(--space-sm);
  }
}
</style>
