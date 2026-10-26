<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { NButton, NIcon, NCard, NTag, NText, NSpin, NResult, NAlert } from 'naive-ui'
import { payApi } from '@/api/pay'
import { orderApi } from '@/api/order'
import { readPayContext, clearPayContext, startAlipayPay } from '@/utils/alipay'
import {
  CheckmarkCircleOutline, CloseCircleOutline, TimeOutline,
  RefreshOutline, ArrowBackOutline, WalletOutline
} from '@vicons/ionicons5'

/**
 * 支付宝支付回跳页（alipay.return_url 的落点）
 *
 * 页面职责：用户在支付宝收银台付完款后，浏览器带着一串 URL 参数 302 回这里。
 * 本页**不接受 URL 参数给出的支付结论**，而是拿它定位「是哪一单」，然后调后端
 * /pay/alipay/{id}/sync 反向去问支付宝真实状态。
 *
 * 为什么必须这么做（这是整个前端改造最该讲清的一点）：
 * URL 参数出现在地址栏里，用户手敲一个 `/pay/result?out_trade_no=xxx` 就能伪造；
 * 同步返回只能当「受理结果」，**最终结果永远由服务端反查 + 异步通知决定**。
 *
 * 页面状态机：
 *   loading   正在向支付宝核实
 *   paid      已支付
 *   unpaid    尚未查到这笔支付（收银台没付完 / 支付宝侧还没生效）
 *   unknown   定位不到是哪一单（上下文丢了，URL 里也没有订单号）
 *   mismatch  上下文指向的订单，与本次跳转带回的订单号对不上
 *   error     查询本身失败（支付宝未配置 / 网络 / 接口报错）
 */
const route = useRoute()
const router = useRouter()

const phase = ref('loading')
const errMsg = ref('')
const busy = ref(false)

const ctx = ref(null)        // 支付上下文，可能为 null
const orderId = ref(null)
const vo = ref(null)         // PaySyncVO：{ orderId, orderNo, paid, orderStatus }
const detail = ref(null)     // 订单详情，仅用于把取餐号/窗口/金额展示得好看一点

const STATUS_TEXT = { 0: '待支付', 1: '待制作', 2: '待取餐', 3: '已取餐', 4: '已取消' }

/** 支付宝 302 回来时带的订单号（= 我们的 order_no）。可能没有，也可能是数组 */
const urlOrderNo = computed(() => {
  const v = route.query.out_trade_no
  return Array.isArray(v) ? v[0] : (v || null)
})

/** 这一批还剩几笔没付 */
const remaining = computed(() => (ctx.value ? ctx.value.orderIds.length - ctx.value.index - 1 : 0))
/** 下一笔要付的订单 */
const nextOrderId = computed(() =>
  (ctx.value && remaining.value > 0 ? ctx.value.orderIds[ctx.value.index + 1] : null))
/** 全部付完后回到哪 */
const backTo = computed(() => ctx.value?.from || '/orders')

const statusText = computed(() => STATUS_TEXT[vo.value?.orderStatus] ?? '')

const paidDesc = computed(() => {
  const parts = []
  if (detail.value?.pickupNo) parts.push(`取餐号 ${detail.value.pickupNo}`)
  if (detail.value?.windowInfo?.name) parts.push(detail.value.windowInfo.name)
  if (detail.value?.totalAmount != null) parts.push(`¥${detail.value.totalAmount}`)
  return parts.length ? parts.join(' · ') : '订单已进入待制作'
})

// ==================================================================
//  定位订单
// ==================================================================

/**
 * 找出本次要核实的订单ID
 * 优先用支付上下文；上下文丢了（换了标签页 / 手敲地址 / 超过 2 小时过期）才退回用
 * URL 上的订单号去订单列表里精确匹配。
 *
 * 注意兜底只把 out_trade_no 当**查找用的钥匙**，绝不拿它判断"付没付"——
 * 真正的结论一律来自下面的 sync 接口。
 * orderApi.list 走的是后端的 listByStudent（只返回本人订单），所以拿别人的订单号也越不了权。
 */
async function locateOrder () {
  if (ctx.value) return ctx.value.orderIds[ctx.value.index]

  if (!urlOrderNo.value) return null

  const res = await orderApi.list({ page: 1, size: 50 })
  const records = res.data?.records || []
  const hit = records.find(r => r.orderNo === urlOrderNo.value)
  return hit ? hit.orderId : null
}

// ==================================================================
//  核实支付结果
// ==================================================================

async function loadDetail (id) {
  // 只是锦上添花：拿不到详情不影响"支付成功"这个结论
  try {
    const res = await orderApi.detail(id)
    if (res.data) detail.value = res.data
  } catch { /* 忽略 */ }
}

async function doSync () {
  phase.value = 'loading'
  errMsg.value = ''

  try {
    const id = await locateOrder()
    if (!id) {
      phase.value = 'unknown'
      return
    }
    orderId.value = id

    const res = await payApi.sync(id)
    if (res.code !== 200) {
      // 含「支付宝未配置」这类业务失败——照实说，不假装查过了
      errMsg.value = res.msg || '查询支付结果失败'
      phase.value = 'error'
      return
    }

    vo.value = res.data || {}

    // 对账式核对：上下文指向的订单，和本次跳转带回的订单号不是同一单。
    // 典型场景是用户按了浏览器后退键、回到上一笔的回跳地址——这时顺着上下文报
    // "支付成功"就会指错订单。宁可让用户去订单列表自己看一眼。
    if (urlOrderNo.value && vo.value.orderNo && vo.value.orderNo !== urlOrderNo.value) {
      phase.value = 'mismatch'
      return
    }

    if (vo.value.paid) {
      phase.value = 'paid'
    } else {
      phase.value = 'unpaid'
    }
    loadDetail(id)
  } catch (e) {
    errMsg.value = e?.message || '查询支付结果失败'
    phase.value = 'error'
  }
}

// ==================================================================
//  用户动作
// ==================================================================

/** 重新拉起这一笔的收银台 */
async function payAgain () {
  if (!orderId.value) return
  busy.value = true
  const r = await startAlipayPay(orderId.value, ctx.value || undefined)
  busy.value = false
  if (!r.ok) {
    // 请求的确失败了（网络/未配置），留在本页；上下文按设计会保留，游标不丢
    ctx.value = readPayContext()
    errMsg.value = r.msg || '发起支付失败'
  }
  // r.ok 时页面正在跳走，什么都不用做
}

/** 继续支付这一批里的下一笔 */
async function payNext () {
  if (!nextOrderId.value) return
  busy.value = true
  // 游标推到下一笔。必须在跳走之前交给 sessionStorage —— 跳走后本组件就没了
  const next = { ...ctx.value, index: ctx.value.index + 1 }
  const r = await startAlipayPay(nextOrderId.value, next)
  busy.value = false
  if (!r.ok) {
    ctx.value = readPayContext()
    errMsg.value = r.msg || '发起支付失败'
  }
}

/** 用户明确表示结束：这才是清上下文的时机之一（另一个是 2 小时过期） */
function finish () {
  clearPayContext()
  router.push(backTo.value)
}

onMounted(() => {
  ctx.value = readPayContext()
  doSync()
})
</script>

<template>
  <div class="pay-result-page">
    <NCard class="panel" :bordered="false">
      <!-- ========== 核实中 ========== -->
      <div v-if="phase === 'loading'" class="center">
        <NSpin size="large" />
        <div class="tip">正在向支付宝核实支付结果…</div>
      </div>

      <!-- ========== 支付成功 ========== -->
      <NResult
        v-else-if="phase === 'paid'"
        status="success"
        title="支付成功"
        :description="paidDesc"
      >
        <template #icon>
          <NIcon :component="CheckmarkCircleOutline" />
        </template>
        <template #footer>
          <div class="meta">
            <NTag v-if="vo?.orderNo" size="small" :bordered="false">订单号 {{ vo.orderNo }}</NTag>
            <NTag v-if="statusText" size="small" type="success">{{ statusText }}</NTag>
          </div>
          <div class="actions">
            <NButton v-if="nextOrderId" type="primary" size="large" round :loading="busy" @click="payNext">
              继续支付下一笔（还剩 {{ remaining }} 笔）
            </NButton>
            <NButton v-else type="primary" size="large" round @click="finish">
              查看我的订单
            </NButton>
            <NButton v-if="nextOrderId" size="large" round quaternary @click="finish">
              剩下的稍后再说
            </NButton>
          </div>
        </template>
      </NResult>

      <!-- ========== 尚未查到支付 ========== -->
      <NResult
        v-else-if="phase === 'unpaid'"
        status="warning"
        title="还没有查到这笔支付"
        description="如果你刚刚已经付款，支付宝侧有时要几秒钟才同步过来"
      >
        <template #icon>
          <NIcon :component="TimeOutline" />
        </template>
        <template #footer>
          <div class="meta">
            <NTag v-if="vo?.orderNo" size="small" :bordered="false">订单号 {{ vo.orderNo }}</NTag>
            <NTag v-if="statusText" size="small" type="warning">{{ statusText }}</NTag>
          </div>
          <div class="actions">
            <NButton type="primary" size="large" round @click="doSync">
              <template #icon><NIcon :component="RefreshOutline" /></template>
              再查一次
            </NButton>
            <NButton size="large" round :loading="busy" @click="payAgain">
              <template #icon><NIcon :component="WalletOutline" /></template>
              重新支付这笔
            </NButton>
            <NButton size="large" round quaternary @click="finish">先去订单列表</NButton>
          </div>
        </template>
      </NResult>

      <!-- ========== 定位不到订单 ========== -->
      <NResult
        v-else-if="phase === 'unknown'"
        status="info"
        title="没能确定这笔支付对应哪个订单"
        description="本页的支付记录只在一个标签页内有效。如果刚才确实付过款，订单状态也会由后端自动补齐，不必担心"
      >
        <template #footer>
          <div class="actions">
            <NButton type="primary" size="large" round @click="finish">去订单列表确认</NButton>
          </div>
        </template>
      </NResult>

      <!-- ========== 与本次跳转对不上 ========== -->
      <NResult
        v-else-if="phase === 'mismatch'"
        status="warning"
        title="本次回跳与记录的待付订单不是同一笔"
        description="可能是你返回到了之前那一笔的支付页。为避免看错订单，请到订单列表确认实际状态"
      >
        <template #footer>
          <div class="actions">
            <NButton type="primary" size="large" round @click="finish">去订单列表确认</NButton>
          </div>
        </template>
      </NResult>

      <!-- ========== 查询失败 ========== -->
      <NResult
        v-else
        status="error"
        title="查询支付结果失败"
        :description="errMsg"
      >
        <template #icon>
          <NIcon :component="CloseCircleOutline" />
        </template>
        <template #footer>
          <div class="actions">
            <NButton type="primary" size="large" round @click="doSync">
              <template #icon><NIcon :component="RefreshOutline" /></template>
              重试
            </NButton>
            <NButton size="large" round quaternary @click="finish">去订单列表</NButton>
          </div>
        </template>
      </NResult>

      <!-- 查询失败时补一句"别慌"：钱的事最怕用户以为丢了 -->
      <NAlert v-if="phase === 'error'" class="note" type="info" :bordered="false">
        查询失败不代表支付失败。如果你已经在支付宝完成付款，订单状态会由后端自动补齐。
      </NAlert>
      <NAlert v-else-if="phase === 'unpaid'" class="note" type="info" :bordered="false">
        没有查到支付 ≠ 支付失败。付完款但没跳回来、或者网络中断时，后端超时检查会主动去
        支付宝确认这一单到底付没付，付过了就自动补成已支付，不会丢单。
      </NAlert>
    </NCard>

    <div class="back">
      <NButton text @click="router.push(backTo)">
        <template #icon><NIcon :component="ArrowBackOutline" /></template>
        <NText depth="3">返回</NText>
      </NButton>
    </div>
  </div>
</template>

<style scoped>
.pay-result-page {
  min-height: 70vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 24px 16px;
}
.panel {
  width: 100%;
  max-width: 620px;
  border-radius: 16px;
  padding: 8px 4px 4px;
}
.center {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  padding: 56px 0;
}
.tip {
  color: var(--text-color-3, #888);
  font-size: 14px;
}
.meta {
  display: flex;
  gap: 8px;
  justify-content: center;
  flex-wrap: wrap;
  margin-bottom: 20px;
}
.actions {
  display: flex;
  gap: 12px;
  justify-content: center;
  flex-wrap: wrap;
}
.note {
  margin: 8px 20px 20px;
  border-radius: 10px;
}
.back {
  margin-top: 16px;
}
</style>