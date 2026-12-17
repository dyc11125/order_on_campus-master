<script setup>
import { ref, onMounted, onUnmounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { orderApi } from '@/api/order'
import { evaluationApi } from '@/api/evaluation'
import { complaintApi } from '@/api/complaint'
import { NButton, NIcon, NCard, NTag, NEmpty, NText, NSteps, NStep, NRate, NInput, NModal, NDivider, NSelect, useMessage } from 'naive-ui'
import { ChevronBackOutline, StarOutline, ChatboxOutline, CreateOutline, FastFoodOutline, NotificationsOutline, CheckmarkCircleOutline, WalletOutline, CloseCircleOutline, CashOutline } from '@vicons/ionicons5'
import { startAlipayPay } from '@/utils/alipay'

const route = useRoute()
const router = useRouter()
const msg = useMessage()
const order = ref(null)
const showEval = ref(false)
const showPay = ref(false)
const evalForm = ref({ rating: 5, content: '' })
// 支付方式已收敛到支付宝，不再是用户可选项，所以这里不存 method 字段了
const payForm = ref({ paying: false })
const myEval = ref(null)

// ===== 投诉 =====
const showComplaint = ref(false)
const complaintTypes = [
  { label: '餐品质量', value: 'quality' },
  { label: '食品安全', value: 'food_safety' },
  { label: '出餐超时', value: 'timeout' },
  { label: '服务态度', value: 'service' },
]
const complaintForm = ref({ type: 'quality', content: '', submitting: false })

function openComplaint() {
  complaintForm.value = { type: 'quality', content: '', submitting: false }
  showComplaint.value = true
}

async function submitComplaint() {
  if (!complaintForm.value.content.trim()) {
    msg.warning('请填写投诉内容')
    return
  }
  complaintForm.value.submitting = true
  try {
    await complaintApi.submit({
      orderId: order.value.orderId,
      windowId: order.value.windowInfo?.id,
      type: complaintForm.value.type,
      content: complaintForm.value.content.trim(),
    })
    msg.success('投诉已提交，商户会收到通知')
    showComplaint.value = false
  } catch {
    // 拦截器已提示
  } finally {
    complaintForm.value.submitting = false
  }
}

const statusMap = { 0: '待支付', 1: '待制作', 2: '待取餐', 3: '已取餐', 4: '已取消' }


async function doCancel() {
  try { if (order.value) await orderApi.cancel(order.value.orderId, '用户取消') } catch {}
  router.push('/orders')
}

function openPayModal() { payForm.value = { paying: false }; showPay.value = true }

// 确认支付 → 发起支付宝支付并整页跳到收银台
//
// 改造前这里是【调 pay 接口 → 本地把 status 改成 1、statusText 改成"已支付待制作"
// → 再拉一次详情】——整段都是前端自说自话，后端那个接口收到请求就置 1，钱一分没动。
// 现在状态只能由后端拿支付宝的真实结果来改，前端一行都不许自己下结论；
// 用户回来时落在回跳页，由它向后端反查后展示结果。
async function confirmPay() {
  payForm.value.paying = true
  const id = order.value.orderId

  // 付完这一笔回到本单详情页（这一页只有一个订单，不涉及多单游标）
  const r = await startAlipayPay(id, { orderIds: [id], index: 0, from: `/orders/${id}` })

  // ok 时表单已提交、浏览器正在整页跳走：故意不把 paying 置回 false，挡住重复点击。
  // 失败路径必定走到下面两行，不存在按钮卡在 loading 的风险。
  if (r.ok) return
  // toasted 表示 request.js 的拦截器已经弹过这条错误，别再弹第二条（见 utils/alipay.js 的返回值说明）
  if (!r.toasted) msg.error(r.msg || '发起支付失败')
  payForm.value.paying = false
}

async function submitEval() {
  try {
    if (order.value) {
      await evaluationApi.create({ orderId: order.value.orderId, rating: evalForm.value.rating, content: evalForm.value.content })
      await loadMyEval()
    }
  } catch { /* 拦截器已自动提示 */ }
  showEval.value = false
}

// 拉取本单已提交的评价（含老板回复），无则显示"去评价"
async function loadMyEval() {
  if (!order.value) return
  try {
    const res = await evaluationApi.getByOrder(order.value.orderId)
    myEval.value = res.data || null
  } catch { myEval.value = null }
}

// ========== 倒计时 ==========
const now = ref(Date.now())
let timer = null
const countdown = computed(() => {
  if (!order.value || order.value.status !== 0 || !order.value.payExpireTime) return ''
  const expire = new Date(order.value.payExpireTime).getTime()
  const diff = expire - now.value
  if (diff <= 0) return '已超时'
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
})

onMounted(async () => {
  timer = setInterval(() => { now.value = Date.now() }, 1000)
  const id = route.params.id
  if (!id) return
  try { const res = await orderApi.detail(id); order.value = res.data || null } catch { order.value = null }
  if (order.value && order.value.status === 3) loadMyEval()
})
onUnmounted(() => { if (timer) clearInterval(timer) })
</script>

<template>
  <div style="padding:var(--space-lg);max-width:750px;margin:0 auto;width:100%;" v-if="order">
    <NButton text @click="router.back()" style="margin-bottom:var(--space-md);">
      <template #icon><NIcon :component="ChevronBackOutline" /></template>返回
    </NButton>

    <!-- Status Card -->
    <NCard :bordered="true" style="border-radius:var(--radius-lg);margin-bottom:var(--space-md);text-align:center;padding:8px 0;">
      <NIcon size="48" :component="order.status === 0 ? WalletOutline : order.status === 2 ? NotificationsOutline : order.status === 1 ? FastFoodOutline : order.status === 3 ? CheckmarkCircleOutline : CloseCircleOutline" color="var(--color-primary)" style="margin-bottom:8px;" />
      <h2 style="margin:0;color:var(--color-text);">{{ order.statusText || statusMap[order.status] }}</h2>
      <NText depth="2" style="display:block;margin-top:4px;">取餐号 <strong style="font-size:1.3rem;color:var(--color-primary);">{{ order.pickupNo }}</strong></NText>
      <NText depth="3" style="display:block;font-size:0.85rem;">取餐时段：{{ order.pickupTimeSlot }}</NText>
      <!-- 待支付倒计时 -->
      <div v-if="order.status === 0 && order.payExpireTime" style="margin-top:12px;padding:8px 20px;background:#FDF3E4;border-radius:var(--radius-md);display:inline-block;">
        <NText style="color:#E8A44C;font-size:0.9rem;">⏱ 支付剩余时间</NText>
        <strong style="font-family:'DM Sans',monospace;font-size:1.3rem;color:#E8A44C;margin-left:8px;">{{ countdown }}</strong>
      </div>
    </NCard>

    <!-- Timeline -->
    <NCard title="订单进度" style="border-radius:var(--radius-lg);margin-bottom:var(--space-md);">
      <NSteps vertical>
        <NStep v-for="t in order.timeline" :key="t.time"
          :title="t.action"
          :description="t.time"
          :status="t.status < order.status ? 'finish' : t.status === order.status ? 'process' : 'wait'"
        />
      </NSteps>
    </NCard>

    <!-- Items -->
    <NCard title="菜品详情" style="border-radius:var(--radius-lg);margin-bottom:var(--space-md);">
      <div v-for="(item, idx) in order.items" :key="item.dishId || idx"
        style="display:flex;align-items:center;gap:12px;padding:10px 0;border-bottom:1px solid var(--color-border-light);"
      >
        <NIcon size="28" :component="FastFoodOutline" color="var(--color-primary-soft)" />
        <div style="flex:1;">
          <NText strong>{{ item.dishName }}</NText>
          <NText depth="3" style="display:block;font-size:0.85rem;">¥{{ item.dishPrice }} × {{ item.quantity }}</NText>
        </div>
        <NText style="font-family:var(--font-display);color:var(--color-primary);">¥{{ item.subtotal }}</NText>
      </div>
      <NDivider />
      <div style="display:flex;justify-content:space-between;">
        <NText strong>合计</NText>
        <NText style="font-family:var(--font-display);font-size:1.3rem;color:var(--color-primary);">¥{{ order.totalAmount }}</NText>
      </div>
    </NCard>

    <!-- Info -->
    <NCard title="窗口信息" style="border-radius:var(--radius-lg);margin-bottom:var(--space-md);">
      <NText>{{ order.windowInfo?.name }} · {{ order.windowInfo?.canteenName }}</NText>
      <NText depth="3" style="display:block;font-size:0.85rem;" v-if="order.remark">备注：{{ order.remark }}</NText>
    </NCard>

    <!-- Actions -->
    <!-- 注意：两个按钮各 flex:1 平分一行。第一版给「立即支付」加了 block（width:100%），
         在 flex 行里会把「取消订单」整段挤出卡片右侧（宽屏飘在卡片外、窄屏超viewport被裁） -->
    <div v-if="order.status === 0 && order.payExpireTime && new Date(order.payExpireTime).getTime() > Date.now()" style="display:flex;gap:12px;margin-bottom:var(--space-lg);">
      <NButton type="primary" size="large" round style="flex:1;" @click="openPayModal">立即支付</NButton>
      <NButton size="large" round style="flex:1;" @click="doCancel">取消订单</NButton>
    </div>
    <NText v-if="order.status === 0 && order.payExpireTime && new Date(order.payExpireTime).getTime() <= Date.now()" depth="3" style="text-align:center;display:block;margin-bottom:var(--space-lg);">⏰ 支付已过期</NText>
    <div v-if="order.status === 1" style="margin-bottom:var(--space-lg);">
      <NButton type="default" size="large" round block disabled>已支付</NButton>
    </div>
    <div v-if="order.status === 3" style="margin-bottom:var(--space-lg);text-align:center;">
      <NButton v-if="!myEval" type="primary" size="large" round @click="showEval = true">
        <template #icon><NIcon :component="StarOutline" /></template>去评价
      </NButton>
      <!-- 已评价：展示我的评价与老板回复 -->
      <NCard v-else title="我的评价" style="text-align:left;border-radius:var(--radius-lg);">
        <NRate :value="myEval.rating" readonly size="large" />
        <NText style="display:block;margin-top:8px;">{{ myEval.content || '（未填写文字评价）' }}</NText>
        <NText depth="3" style="display:block;margin-top:4px;font-size:0.85rem;">评价时间：{{ myEval.createTime }}</NText>
        <template v-if="myEval.reply">
          <NDivider style="margin:12px 0;" />
          <div style="background:var(--color-bg);border-radius:var(--radius-md);padding:12px 16px;">
            <NText strong style="display:flex;align-items:center;gap:6px;">
              <NIcon :component="ChatboxOutline" />老板回复
            </NText>
            <NText style="display:block;margin-top:6px;">{{ myEval.reply }}</NText>
            <NText v-if="myEval.replyTime" depth="3" style="display:block;margin-top:4px;font-size:0.85rem;">回复时间：{{ myEval.replyTime }}</NText>
          </div>
        </template>
      </NCard>
    </div>

    <!-- 投诉：已制作完成 / 已取餐可投诉 -->
    <div v-if="order.status === 2 || order.status === 3" style="margin-bottom:var(--space-lg);text-align:center;">
      <NButton size="large" round type="error" ghost @click="openComplaint">
        <template #icon><NIcon :component="NotificationsOutline" /></template>投诉本单
      </NButton>
    </div>

    <!-- Payment Modal -->
    <NModal v-model:show="showPay" preset="card" title="确认支付" style="width:480px;border-radius:var(--radius-xl);">
      <div style="display:flex;flex-direction:column;gap:20px;">
        <div style="background:var(--color-bg);border-radius:var(--radius-md);padding:16px;display:flex;justify-content:space-between;align-items:center;">
          <div>
            <NText depth="3" style="font-size:0.85rem;display:block;">订单号 {{ order.orderNo }}</NText>
            <NText strong style="font-size:1.05rem;">取餐号 {{ order.pickupNo }}</NText>
            <NText depth="3" style="font-size:0.85rem;display:block;margin-top:2px;">{{ order.windowInfo?.name }}</NText>
          </div>
          <NText style="font-family:var(--font-display);font-size:1.6rem;color:var(--color-primary);">¥{{ order.totalAmount }}</NText>
        </div>
        <div v-if="order.items?.length" style="background:var(--color-bg);border-radius:var(--radius-md);padding:12px 16px;">
          <NText depth="2" style="font-size:0.8rem;display:block;margin-bottom:8px;">菜品明细</NText>
          <div v-for="it in order.items" :key="it.dishName" style="display:flex;justify-content:space-between;padding:3px 0;font-size:0.9rem;">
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
          <NButton type="primary" size="large" round :loading="payForm.paying" @click="confirmPay">
            <template #icon><NIcon :component="WalletOutline" /></template>确认支付 ¥{{ order.totalAmount }}
          </NButton>
        </div>
      </div>
    </NModal>

    <!-- Eval Modal -->
    <NModal v-model:show="showEval" preset="card" title="评价" style="width:440px;border-radius:var(--radius-xl);">
      <div style="display:flex;flex-direction:column;gap:16px;">
        <!-- Ordered Items -->
        <div v-if="order.items?.length" style="background:var(--color-bg);border-radius:var(--radius-md);padding:12px 16px;">
          <NText depth="2" style="font-size:0.8rem;display:block;margin-bottom:6px;">订单菜品</NText>
          <div v-for="it in order.items" :key="it.dishName" style="display:flex;justify-content:space-between;padding:2px 0;font-size:0.85rem;">
            <span>{{ it.dishName }} × {{ it.quantity }}</span>
            <span style="color:var(--color-primary);">¥{{ it.subtotal }}</span>
          </div>
        </div>
        <div style="text-align:center;">
          <NText depth="2" style="display:block;margin-bottom:8px;">给个评分吧</NText>
          <NRate v-model:value="evalForm.rating" size="large" />
        </div>
        <NInput v-model:value="evalForm.content" type="textarea" placeholder="说说你的用餐体验..." :autosize="{ minRows: 3 }" />
        <NButton type="primary" size="large" round block @click="submitEval">提交评价</NButton>
      </div>
    </NModal>

    <!-- Complaint Modal -->
    <NModal v-model:show="showComplaint" preset="card" title="投诉本单" style="width:460px;border-radius:var(--radius-xl);">
      <div style="display:flex;flex-direction:column;gap:14px;">
        <NSelect v-model:value="complaintForm.type" :options="complaintTypes" />
        <NInput v-model:value="complaintForm.content" type="textarea" placeholder="请描述遇到的问题..."
                :autosize="{ minRows: 3 }" maxlength="500" show-count />
        <NButton type="error" size="large" round block :loading="complaintForm.submitting" @click="submitComplaint">
          提交投诉
        </NButton>
      </div>
    </NModal>
  </div>
  <NEmpty v-else description="订单未找到" style="margin-top:80px;" />
</template>
