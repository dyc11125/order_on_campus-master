<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { seckillApi } from '@/api/seckill'
import { NButton, NCard, NIcon, NTag, NEmpty, NText, NSkeleton } from 'naive-ui'
import { FlashOutline, TimeOutline, FlameOutline } from '@vicons/ionicons5'

const router = useRouter()
const activities = ref([])
const loading = ref(true)
/** 客户端时钟与服务器时钟的偏移量（毫秒），倒计时用它校准 */
const clockOffset = ref(0)
const now = ref(Date.now())
let timer = null

onMounted(async () => {
  timer = setInterval(() => { now.value = Date.now() }, 1000)
  try {
    const res = await seckillApi.list({ page: 1, size: 50 })
    const records = res.data?.records || []
    activities.value = records
    // 用服务器时间校准本地时钟（取第一条的 serverTimeMillis）
    const serverNow = records.length ? records[0].serverTimeMillis : null
    if (serverNow) clockOffset.value = serverNow - Date.now()
  } catch {}
  finally { loading.value = false }
})

onUnmounted(() => { if (timer) clearInterval(timer) })

/** 服务器校准后的当前时间 */
const serverNow = computed(() => now.value + clockOffset.value)

/** 进行中优先 → 未开始 → 已结束/停用 */
const sorted = computed(() => {
  const rank = { '进行中': 0, '未开始': 1, '已结束': 2, '已停用': 2 }
  return [...activities.value].sort((a, b) => (rank[a.statusText] ?? 3) - (rank[b.statusText] ?? 3))
})

function countdownText(a) {
  const target = a.statusText === '进行中' ? a.endTimeMillis : a.startTimeMillis
  if (!target) return ''
  const diff = target - serverNow.value
  if (diff <= 0) return '00:00:00'
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

const isLoggedIn = () => {
  const t = localStorage.getItem('token')
  return !!t && t !== 'undefined' && t !== 'null'
}

function btnState(a) {
  if (a.statusText === '已结束') return { text: '已结束', disabled: true }
  if (a.statusText === '已停用') return { text: '已停用', disabled: true }
  if (a.statusText === '未开始') return { text: '未开始', disabled: true }
  // 已抢过（后端 joined：查 Redis 一人一单占位 key）→ 置灰，不用等点了才报错
  if (a.joined) return { text: '已抢购', disabled: true }
  if (a.remaining <= 0) return { text: '已抢光', disabled: true }
  if (!isLoggedIn()) return { text: '登录后抢购', disabled: false }
  return { text: '立即抢购', disabled: false }
}

const seckilling = ref({})
async function doSeckill(a) {
  if (a.statusText !== '进行中' || a.remaining <= 0) return
  if (!isLoggedIn()) { router.push('/login'); return }
  seckilling.value[a.id] = true
  try {
    const res = await seckillApi.seckill(a.id, {})
    // 拦截器对业务错误（code!=200）不抛异常，必须显式判断，否则失败也会扣减展示库存
    if (res.code !== 200 && res.code !== 201) return
    // 抢购成功：即时扣减前端展示的剩余库存 + 标记已抢（按钮立刻变「已抢购」）
    a.remaining = Math.max(a.remaining - 1, 0)
    if (a.sold !== undefined && a.sold !== null) a.sold += 1
    a.joined = true
  } catch { /* 错误提示由全局拦截器统一弹出 */ }
  finally { seckilling.value[a.id] = false }
}

/** 折扣展示：如 5折 / 7.5折 */
function discountText(a) {
  if (!a.originalPrice || !a.seckillPrice || Number(a.originalPrice) <= 0) return ''
  const d = (Number(a.seckillPrice) / Number(a.originalPrice) * 10).toFixed(1)
  return d.replace(/\.0$/, '') + '折'
}
</script>

<template>
  <div class="seckill-page">
    <div class="seckill-hero">
      <div class="hero-left">
        <NIcon :component="FlameOutline" size="26" class="hero-icon" />
        <div>
          <h1 class="hero-title">每日特价 · 限时秒杀</h1>
          <p class="hero-sub">食堂特价套餐限量抢，手慢无！</p>
        </div>
      </div>
      <div class="hero-rule">
        <NIcon :component="TimeOutline" size="14" />
        <span>每人限抢一份 · 抢到后请到「我的订单」完成支付</span>
      </div>
    </div>

    <div v-if="loading" class="seckill-grid">
      <NSkeleton v-for="i in 3" :key="i" height="220px" :sharp="false" />
    </div>

    <NEmpty v-else-if="!sorted.length" description="暂无秒杀活动，敬请期待" style="padding:80px 0;" />

    <div v-else class="seckill-grid">
      <NCard v-for="a in sorted" :key="a.id" hoverable class="seckill-card"
             :class="{ dim: a.statusText === '已结束' || a.statusText === '已停用' }">
        <div class="card-top">
          <img :src="a.dishImage || '/images/canteen-1.jpg'" :alt="a.dishName" class="dish-img"
               @error="$event.target.src = '/images/canteen-1.jpg'" loading="lazy" />
          <div class="card-tags">
            <NTag v-if="a.statusText === '进行中'" type="error" size="small" round :bordered="false">进行中</NTag>
            <NTag v-else-if="a.statusText === '未开始'" type="warning" size="small" round :bordered="false">未开始</NTag>
            <NTag v-else type="default" size="small" round :bordered="false">{{ a.statusText }}</NTag>
            <NTag v-if="discountText(a)" type="error" size="small" round :bordered="false"
                  class="discount-tag">{{ discountText(a) }}</NTag>
          </div>
        </div>

        <div class="card-body">
          <div class="dish-name">{{ a.dishName }}</div>
          <div class="price-row">
            <span class="seckill-price">¥{{ a.seckillPrice }}</span>
            <span class="original-price">¥{{ a.originalPrice }}</span>
          </div>

          <div class="countdown-row">
            <NIcon :component="TimeOutline" size="13" />
            <span class="countdown-label">{{ a.statusText === '进行中' ? '距结束' : '距开抢' }}</span>
            <span class="countdown-num">{{ countdownText(a) }}</span>
          </div>

          <div class="stock-row">
            <span class="stock-text">剩余 {{ a.remaining }} / {{ a.seckillStock }}</span>
            <div class="stock-bar">
              <div class="stock-bar-inner"
                   :style="{ width: Math.min((a.remaining / (a.seckillStock || 1)) * 100, 100) + '%' }" />
            </div>
          </div>

          <NButton type="primary" block size="large" class="seckill-btn"
                   :disabled="btnState(a).disabled" :loading="seckilling[a.id]"
                   @click="doSeckill(a)">
            <template #icon><NIcon :component="FlashOutline" /></template>
            {{ btnState(a).text }}
          </NButton>
        </div>
      </NCard>
    </div>

    <div class="seckill-tip">
      <NText depth="3">温馨提示：抢购成功后订单在 1~2 秒内生成，请前往「我的订单」完成支付；超时未支付的名额会退回奖池。</NText>
    </div>
  </div>
</template>

<style scoped>
.seckill-page { max-width: 1100px; margin: 0 auto; padding: 24px 16px 60px; }

.seckill-hero {
  display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 12px;
  background: linear-gradient(135deg, var(--color-primary-soft), var(--color-accent-soft));
  border: 1px solid var(--color-border-light);
  border-radius: 14px; padding: 20px 24px; margin-bottom: 20px;
}
.hero-left { display: flex; align-items: center; gap: 12px; }
.hero-icon { color: var(--color-danger); }
.hero-title { margin: 0; font-size: 1.25rem; color: var(--color-text); }
.hero-sub { margin: 2px 0 0; font-size: 0.85rem; color: var(--color-text-muted); }
.hero-rule { display: flex; align-items: center; gap: 6px; font-size: 0.8rem; color: var(--color-text-muted); }

.seckill-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 16px; }

.seckill-card { border-radius: 14px; overflow: hidden; transition: opacity .2s; }
.seckill-card.dim { opacity: .55; }

.card-top { position: relative; }
.dish-img { width: 100%; height: 140px; object-fit: cover; display: block; }
.card-tags { position: absolute; top: 8px; left: 8px; display: flex; gap: 6px; }
.discount-tag { margin-left: 0; }

.card-body { padding: 12px 14px 14px; }
.dish-name { font-size: 1rem; font-weight: 600; color: var(--color-text); margin-bottom: 6px; }
.price-row { display: flex; align-items: baseline; gap: 8px; }
.seckill-price { font-size: 1.4rem; font-weight: 700; color: var(--color-danger); }
.original-price { font-size: 0.85rem; color: var(--color-text-muted); text-decoration: line-through; }

.countdown-row { display: flex; align-items: center; gap: 5px; margin-top: 8px; color: var(--color-text-soft); }
.countdown-label { font-size: 0.78rem; }
.countdown-num { font-size: 0.85rem; font-weight: 600; color: var(--color-danger); font-variant-numeric: tabular-nums; }

.stock-row { margin: 8px 0 12px; }
.stock-text { font-size: 0.78rem; color: var(--color-text-muted); }
.stock-bar { height: 5px; background: var(--color-border-light); border-radius: 3px; margin-top: 4px; overflow: hidden; }
.stock-bar-inner { height: 100%; background: linear-gradient(90deg, var(--color-warning), var(--color-danger)); border-radius: 3px; transition: width .3s; }

.seckill-tip { text-align: center; margin-top: 28px; }
</style>
