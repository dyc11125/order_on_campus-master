<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { canteenApi, windowApi } from '@/api/canteen'
import { seckillApi } from '@/api/seckill'
import { NSkeleton, NCard, NIcon, NTag, NEmpty, NText, NButton } from 'naive-ui'
import { LocationOutline, ChevronForwardOutline, ChevronBackOutline, FlashOutline, StarOutline } from '@vicons/ionicons5'

const slides = ['/images/canteen-1.jpg', '/images/canteen-2.jpg', '/images/canteen-3.jpg']
const currentSlide = ref(0)
let slideTimer = null

function startSlideshow() {
  slideTimer = setInterval(() => {
    currentSlide.value = (currentSlide.value + 1) % slides.length
  }, 4500)
}

onMounted(() => startSlideshow())
onUnmounted(() => clearInterval(slideTimer))

const router = useRouter()
const canteens = ref([])
const loading = ref(true)

onMounted(async () => {
  try { const res = await canteenApi.list({ status: 1 }); canteens.value = res.data.records || [] } catch {}
  finally { loading.value = false }
})

// ========== 食堂卡片分数徽标：取所有档口的最新评分，按食堂求均值 ==========
const canteenScores = ref({})

async function fetchCanteenScores() {
  try {
    const res = await windowApi.list({})
    const grouped = {}
    for (const w of res.data || []) {
      if (w.score == null || w.canteenId == null) continue
      const g = grouped[w.canteenId] || (grouped[w.canteenId] = { sum: 0, count: 0 })
      g.sum += Number(w.score)
      g.count++
    }
    const result = {}
    for (const [cid, g] of Object.entries(grouped)) {
      if (g.count > 0) result[cid] = g.sum / g.count
    }
    canteenScores.value = result
  } catch {
    canteenScores.value = {}
  }
}

function canteenScore(id) {
  return canteenScores.value[id] ?? null
}

onMounted(fetchCanteenScores)

// ========== 今日特价秒杀卡片 ==========
const seckill = ref(null)
const now = ref(Date.now())
const clockOffset = ref(0)
const seckilling = ref(false)
let seckillTimer = null

/** 用服务器时间校准后的当前时间（毫秒），倒计时以它为准 */
const serverNow = computed(() => now.value + clockOffset.value)

onMounted(async () => {
  seckillTimer = setInterval(() => { now.value = Date.now() }, 1000)
  try {
    const res = await seckillApi.list({ page: 1, size: 50 })
    const records = res.data?.records || []
    if (records.length) clockOffset.value = records[0].serverTimeMillis - Date.now()
    // 优先展示进行中的活动，其次未开始的
    seckill.value = records.find(a => a.statusText === '进行中')
      || records.find(a => a.statusText === '未开始')
      || null
  } catch { seckill.value = null }
})

onUnmounted(() => { if (seckillTimer) clearInterval(seckillTimer) })

function seckillCountdown() {
  const a = seckill.value
  if (!a) return '--:--:--'
  const target = a.statusText === '进行中' ? a.endTimeMillis : a.startTimeMillis
  const diff = (target || 0) - serverNow.value
  if (diff <= 0) return '00:00:00'
  const h = Math.floor(diff / 3600000)
  const m = Math.floor((diff % 3600000) / 60000)
  const s = Math.floor((diff % 60000) / 1000)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

function btnState() {
  const a = seckill.value
  if (!a) return { text: '立即抢购', disabled: true }
  if (a.statusText === '已结束' || a.statusText === '已停用') return { text: '已结束', disabled: true }
  if (a.statusText === '未开始') return { text: '即将开始', disabled: true }
  if (a.remaining <= 0) return { text: '已抢光', disabled: true }
  return { text: '立即抢购', disabled: false }
}

function isLoggedIn() {
  const t = localStorage.getItem('token')
  return !!t && t !== 'undefined' && t !== 'null'
}

async function seckillNow() {
  const a = seckill.value
  if (!a) return
  if (a.statusText !== '进行中') { router.push('/seckill'); return }
  if (!isLoggedIn()) { router.push('/login'); return }
  seckilling.value = true
  try {
    await seckillApi.seckill(a.id, {})
    router.push('/orders') // 抢购成功 → 去我的订单支付
  } catch { /* 错误提示由全局拦截器统一弹出 */ }
  finally { seckilling.value = false }
}
</script>

<template>
  <div class="canteen-page">
    <div class="hero-banner">
      <div class="hero-slides">
        <img v-for="(img, i) in slides" :key="i" :src="img" class="hero-slide" :class="{ active: currentSlide === i }" alt="食堂轮播" />
      </div>
      <div class="hero-overlay"></div>
      <div class="hero-content">
        <p class="hero-subtitle">ORDER ON CAMPUS</p>
        <h1 class="hero-title">探索美味</h1>
        <p class="hero-desc">选择食堂，开始你的点餐之旅</p>
      </div>
      <button class="hero-arrow left" @click="currentSlide = (currentSlide - 1 + slides.length) % slides.length" aria-label="上一张">
        <NIcon :component="ChevronBackOutline" size="28" />
      </button>
      <button class="hero-arrow right" @click="currentSlide = (currentSlide + 1) % slides.length" aria-label="下一张">
        <NIcon :component="ChevronForwardOutline" size="28" />
      </button>
      <div class="hero-dots">
        <button v-for="(img, i) in slides" :key="i" class="hero-dot" :class="{ active: currentSlide === i }" @click="currentSlide = i" />
      </div>
    </div>

    <!-- 今日特价秒杀卡片 -->
    <div class="content-section">
      <div v-if="seckill" class="seckill-banner" @click="router.push('/seckill')">
        <img :src="seckill.dishImage || '/images/canteen-1.jpg'" :alt="seckill.dishName" class="banner-img"
             loading="lazy" @error="$event.target.src = '/images/canteen-1.jpg'" />
        <div class="banner-info">
          <div class="banner-tag-row">
            <span class="banner-flame">🔥</span>
            <span class="banner-title">今日特价 · {{ seckill.dishName }}</span>
          </div>
          <div class="banner-prices">
            <span class="banner-price">¥{{ seckill.seckillPrice }}</span>
            <span class="banner-origin">原价 ¥{{ seckill.originalPrice }}</span>
            <span class="banner-stock" :class="{ low: seckill.remaining <= 10 }">仅剩 {{ seckill.remaining }} 份</span>
          </div>
        </div>
        <div class="banner-right">
          <div class="banner-countdown">
            <span class="cd-label">{{ seckill.statusText === '进行中' ? '离活动结束还有' : '距开抢' }}</span>
            <span class="cd-num">{{ seckillCountdown() }}</span>
          </div>
          <NButton type="error" size="large" round class="banner-btn"
                   :disabled="btnState().disabled" :loading="seckilling" @click.stop="seckillNow">
            <template #icon><NIcon :component="FlashOutline" /></template>
            {{ btnState().text }}
          </NButton>
        </div>
      </div>
    </div>

    <div class="content-section">
      <div class="section-header">
        <h2 class="section-title">全部食堂</h2>
        <NText depth="3">点击卡片进入菜单浏览</NText>
      </div>

      <div v-if="loading" class="loading-skeleton">
        <NSkeleton v-for="i in 3" :key="i" height="200px" :sharp="false" class="skeleton-card" />
      </div>

      <div v-else-if="canteens.length" class="canteen-grid">
        <NCard v-for="c in canteens" :key="c.id" hoverable class="canteen-card" @click="router.push(`/canteen/${c.id}`)">
          <!-- Full-card background image -->
          <img :src="c.image || `/images/canteen-${(c.id % 3) + 1}.jpg`" :alt="c.name" class="canteen-bg" loading="lazy"
               @error="$event.target.src = `/images/canteen-${(c.id % 3) + 1}.jpg`" />

          <!-- Gradient overlay -->
          <div class="canteen-overlay"></div>

          <!-- Status badge -->
          <div class="canteen-tag">
            <span class="status-badge">营业中</span>
            <span v-if="canteenScore(c.id) != null" class="score-badge" title="该食堂档口平均分">
              <NIcon size="12" :component="StarOutline" /> {{ canteenScore(c.id).toFixed(1) }}
            </span>
          </div>

          <!-- Text content overlaid on image -->
          <div class="canteen-info">
            <div class="canteen-info-top">
              <h3 class="canteen-name">{{ c.name }}</h3>
              <span class="canteen-windows">{{ c.windowCount }} 个窗口</span>
            </div>
            <div class="canteen-info-middle">
              <NText class="canteen-desc">{{ c.description }}</NText>
              <div class="canteen-address">
                <NIcon size="13" color="rgba(255,255,255,0.65)" :component="LocationOutline" />
                <span class="address-text">{{ c.address }}</span>
              </div>
            </div>
            <span class="enter-hint">进入菜单 →</span>
          </div>
        </NCard>
      </div>

      <NEmpty v-else description="暂无食堂数据" style="margin-top:60px;" />
    </div>
  </div>
</template>

<style scoped>
.canteen-page { width: 100%; }

.content-section {
  max-width: 1600px;
  margin: 0 auto;
  padding: 32px 24px 48px;
  width: 100%;
}
.section-header {
  margin: 32px 0 24px;
}
.section-title {
  margin: 0;
  font-size: 1.5rem;
  display: flex;
  align-items: center;
  gap: 8px;
}

.hero-banner{
  position: relative;
  max-width: 99%;
  height: 300px;
  border-radius: 3px;
  margin:10px auto 0;
  overflow: hidden;
}
.hero-slides { position: absolute; inset: 0;}
.hero-slide {
  position: absolute; inset: 0; width: 100%; height: 100%;
  object-fit: cover; opacity: 0;
  transition: opacity 1.2s ease-out;
}
.hero-slide.active { opacity: 1; }
.hero-overlay {
  position: absolute; inset: 0; z-index: 1;
  background: linear-gradient(180deg, rgba(0,0,0,0.30) 0%, rgba(0,0,0,0.55) 100%);
}
.hero-content { position: relative; z-index: 2; text-align: center; padding-top: 70px; }
.hero-subtitle { font-family: monospace; font-size: 0.85rem; letter-spacing: 4px; color: rgba(255,255,255,0.7); margin: 0; text-transform: uppercase; }
.hero-title { font-size: 3.2rem; color: #fff; margin: 8px 0 4px; text-shadow: 0 2px 12px rgba(0,0,0,0.3); }
.hero-desc { font-size: 1.1rem; color: rgba(255,255,255,0.75); margin: 0; }

.hero-dots {
  position: absolute; bottom: 18px; left: 50%; transform: translateX(-50%);
  z-index: 3; display: flex; gap: 10px;
}
.hero-dot {
  width: 10px; height: 10px; border-radius: 50%;
  border: 2px solid rgba(255,255,255,0.6);
  background: transparent; cursor: pointer;
  transition: all .3s ease-out; padding: 0;
}
.hero-dot.active {
  background: #fff; border-color: #fff;
  transform: scale(1.25); box-shadow: 0 0 8px rgba(255,255,255,0.4);
}

.hero-arrow {
  position: absolute; top: 50%; transform: translateY(-50%);
  z-index: 3; width: 44px; height: 44px;
  border: none; border-radius: 50%;
  background: rgba(255,255,255,0.15);
  backdrop-filter: blur(6px);
  color: rgba(255,255,255,0.8);
  cursor: pointer; display: flex; align-items: center; justify-content: center;
  transition: all .25s ease-out;
  padding: 0;
}
.hero-arrow.left { left: 16px; }
.hero-arrow.right { right: 16px; }
.hero-arrow:hover {
  background: rgba(255,255,255,0.35);
  color: #fff;
  transform: translateY(-50%) scale(1.1);
}

.canteen-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(420px, 1fr));
  gap: 12px;
}
.canteen-card {
  position: relative;
  height: 260px;
  padding: 0 !important;
  border-radius: 14px !important;
  overflow: hidden;
  cursor: pointer;
  border: none !important;
  transition: transform .35s ease, box-shadow .35s ease;
}
.canteen-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 32px rgba(0,0,0,0.18) !important;
}

/* Full-card background image */
.canteen-bg {
  position: absolute; inset: 0; width: 100%; height: 100%;
  object-fit: cover;
  transition: transform .5s ease;
}
.canteen-bg-placeholder {
  background: linear-gradient(135deg, #4F8BC9, #5A96D4);
}
.canteen-card:hover .canteen-bg { transform: scale(1.06); }

/* Gradient overlay for text readability */
.canteen-overlay {
  position: absolute; inset: 0; z-index: 1;
  background: linear-gradient(180deg,
    rgba(0,0,0,0.10) 0%,
    rgba(0,0,0,0.15) 40%,
    rgba(0,0,0,0.60) 75%,
    rgba(0,0,0,0.75) 100%
  );
  pointer-events: none;
}

/* Status badge */
.canteen-tag {
  position: absolute; top: 14px; right: 14px; z-index: 2;
  display: flex; align-items: center; gap: 6px;
}
.status-badge {
  font-size: 0.72rem; font-weight: 600; padding: 3px 12px;
  background: rgba(45,139,110,0.88); color: #fff;
  border-radius: 20px;
  backdrop-filter: blur(6px);
}
.score-badge {
  display: flex; align-items: center; gap: 3px;
  font-size: 0.72rem; font-weight: 700; padding: 3px 10px;
  background: rgba(233,162,59,0.9); color: #fff;
  border-radius: 20px;
  backdrop-filter: blur(6px);
}

/* Overlaid text content */
.canteen-info {
  position: absolute; bottom: 0; left: 0; right: 0; z-index: 2;
  padding: 20px 28px 18px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.canteen-info-top {
  display: flex;
  align-items: center;
  gap: 8px;
}
.canteen-name {
  margin: 0;
  font-size: 1.2rem;
  font-weight: 700;
  color: #fff;
  text-shadow: 0 1px 8px rgba(0,0,0,0.25);
}
.canteen-windows {
  font-size: 0.72rem;
  color: rgba(255,255,255,0.75);
  background: rgba(255,255,255,0.15);
  padding: 2px 10px;
  border-radius: 20px;
  font-weight: 500;
  backdrop-filter: blur(4px);
}
.canteen-info-middle {
  display: flex;
  flex-direction: column;
  gap: 3px;
  margin-top: 2px;
}
.canteen-desc {
  font-size: 0.85rem;
  color: rgba(255,255,255,0.78) !important;
  display: block;
  text-shadow: 0 1px 4px rgba(0,0,0,0.2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.canteen-address {
  display: flex;
  align-items: center;
  gap: 5px;
}
.address-text {
  font-size: 0.78rem;
  color: rgba(255,255,255,0.6);
}
.enter-hint {
  position: absolute;
  right: 20px;
  bottom: 20px;
  font-size: 0.78rem;
  color: rgba(255,255,255,0.8);
  font-weight: 600;
  opacity: 0;
  transform: translateX(-6px);
  transition: all .25s ease;
}
.canteen-card:hover .enter-hint {
  opacity: 1;
  transform: translateX(0);
}
.loading-skeleton {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.skeleton-card { border-radius: 12px; }

/* 今日特价秒杀卡片 */
.seckill-banner {
  display: flex; align-items: center; gap: 14px;
  background: var(--color-surface);
  border: 1px solid var(--color-border-light);
  border-radius: 14px; padding: 12px 16px; margin-bottom: 20px;
  cursor: pointer; transition: transform .15s ease, box-shadow .15s ease;
  box-shadow: 0 2px 10px rgba(0,0,0,.05);
}
.seckill-banner:hover { transform: translateY(-2px); box-shadow: 0 6px 18px rgba(0,0,0,.1); }
.banner-img { width: 84px; height: 84px; object-fit: cover; border-radius: 10px; flex-shrink: 0; }
.banner-info { flex: 1; display: flex; flex-direction: column; gap: 6px; min-width: 0; }
.banner-tag-row { display: flex; align-items: center; gap: 6px; }
.banner-flame { font-size: 1.15rem; }
.banner-title { font-weight: 700; color: var(--color-text); font-size: 1.02rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.banner-prices { display: flex; align-items: baseline; gap: 8px; flex-wrap: wrap; }
.banner-price { font-size: 1.35rem; font-weight: 700; color: var(--color-danger); }
.banner-origin { font-size: 0.85rem; color: var(--color-text-muted); text-decoration: line-through; }
.banner-stock { font-size: 0.78rem; color: var(--color-warning); }
.banner-stock.low { color: var(--color-danger); font-weight: 700; }

.banner-right { display: flex; flex-direction: column; align-items: flex-end; gap: 8px; flex-shrink: 0; }
.banner-countdown { display: flex; flex-direction: column; align-items: flex-end; gap: 2px; }
.cd-label { font-size: 0.75rem; color: var(--color-text-muted); }
.cd-num { font-size: 1.15rem; font-weight: 700; color: var(--color-danger); font-variant-numeric: tabular-nums; }

@media (max-width: 640px) {
  .banner-right { flex-direction: row; align-items: center; width: 100%; justify-content: space-between; }
  .seckill-banner { flex-wrap: wrap; }
  .banner-countdown { align-items: flex-start; }
}

@media (max-width: 900px) {
  .canteen-grid { grid-template-columns: 1fr; }
  .hero-title { font-size: 2.4rem; }
  .content-section { padding: 0 16px 32px; }
}
</style>