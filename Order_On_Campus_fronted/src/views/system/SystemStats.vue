<script setup>
import { ref, computed } from 'vue'
import { NCard, NButton, NGi, NGrid, NText, NTag, NStatistic, NNumberAnimation, NList, NListItem, NSkeleton, NEmpty, NIcon } from 'naive-ui'
import { PeopleOutline, StorefrontOutline, CreateOutline, WalletOutline, StarOutline, BarChartOutline, TrendingUpOutline } from '@vicons/ionicons5'
import { statsApi } from '@/api/stats'

const loading = ref(true)
const stats = ref(null)

const now = new Date()
const viewYear = ref(now.getFullYear())
const viewMonth = ref(now.getMonth() + 1)
const revenueData = ref([])
// 默认定位到今天所在的周（每月按 1-7/8-14/15-21/22-月底 分 4 周）
const weekIndex = ref(Math.min(Math.floor((now.getDate() - 1) / 7) + 1, 4))
const hoverIdx = ref(null)

async function fetchStats() {
  loading.value = true
  try {
    const res = await statsApi.overview()
    stats.value = res.data
  } catch {
    // 后端数据暂不可用时静默降级
    stats.value = null
  } finally {
    loading.value = false
  }
}

async function fetchRevenue() {
  try {
    const res = await statsApi.dailyRevenue({ year: viewYear.value, month: viewMonth.value })
    revenueData.value = Array.isArray(res.data) ? res.data : []
  } catch {
    revenueData.value = []
  }
}

fetchStats()
fetchRevenue()

// ========== 按周切片 ==========
const weeks = computed(() => {
  const out = []
  for (let w = 1; w <= 4; w++) {
    const start = (w - 1) * 7
    const days = revenueData.value.slice(start, start + 7)
    if (!days.length) break
    out.push({ w, days, range: `${days[0].date} ~ ${days[days.length - 1].date}` })
  }
  return out
})

const currentWeek = computed(() => weeks.value.find(wk => wk.w === weekIndex.value) || weeks.value[0] || null)

const weekLabel = computed(() => `${viewYear.value}年${String(viewMonth.value).padStart(2, '0')}月第${weekIndex.value}周`)

// 当前月里，起始日期晚于今天的周不可跳转（未来周）
function isFutureWeek(wk) {
  if (viewYear.value !== now.getFullYear() || viewMonth.value !== now.getMonth() + 1) return false
  const todayKey = `${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
  return wk.days[0].date > todayKey
}

// ========== 图表几何 ==========
const W = 600, H = 260, PL = 52, PR = 12, PT = 28, PB = 36
const plotW = W - PL - PR
const plotH = H - PT - PB
const baseline = PT + plotH

function niceScale(v) {
  if (v <= 0) return 100
  const pow = Math.pow(10, Math.floor(Math.log10(v)))
  const norm = v / pow
  const nice = norm <= 1 ? 1 : norm <= 2 ? 2 : norm <= 5 ? 5 : 10
  return nice * pow
}

function fmtMoney(v) {
  const n = Number(v)
  return Number.isInteger(n) ? String(n) : n.toFixed(2)
}

// 顶部圆角、底部锚定基线的柱形路径
function barPath(x, y, w, h, r) {
  if (h <= 0) return ''
  const r2 = Math.min(r, h, w / 2)
  const x0 = x, x1 = x + w, yTop = y
  return `M ${x0} ${baseline} L ${x0} ${yTop + r2} Q ${x0} ${yTop} ${x0 + r2} ${yTop} L ${x1 - r2} ${yTop} Q ${x1} ${yTop} ${x1} ${yTop + r2} L ${x1} ${baseline} Z`
}

const chart = computed(() => {
  const days = currentWeek.value?.days || []
  const maxRev = Math.max(...days.map(d => +d.revenue), 0)
  const niceMax = niceScale(maxRev)
  const slot = plotW / Math.max(days.length, 1)
  const xs = days.map((_, i) => PL + slot * i + slot / 2)
  const yOf = v => PT + plotH - (v / niceMax) * plotH
  const ticks = [0, 1, 2, 3, 4].map(i => ({ v: (niceMax / 4) * i, y: yOf((niceMax / 4) * i) }))
  const barW = Math.min(46, slot * 0.62)
  const bars = days.map((d, i) => {
    const v = +d.revenue
    return { x: xs[i] - barW / 2, y: yOf(v), w: barW, h: baseline - yOf(v), v }
  })
  const pts = days.map((d, i) => ({ x: xs[i], y: yOf(+d.revenue), v: +d.revenue, date: d.date }))
  const areaPath = pts.length
    ? `M ${pts[0].x} ${baseline} L ${pts.map(p => `${p.x} ${p.y}`).join(' L ')} L ${pts[pts.length - 1].x} ${baseline} Z`
    : ''
  const linePath = pts.map((p, i) => `${i === 0 ? 'M' : 'L'} ${p.x} ${p.y}`).join(' ')
  return { days, xs, ticks, bars, pts, areaPath, linePath, barW, slot, niceMax }
})

function tipStyle(i) {
  const pct = (chart.value.xs[i] / W) * 100
  return { left: pct + '%', transform: 'translateX(-50%)' }
}

const hoverDay = computed(() => chart.value.pts[hoverIdx.value] || null)
</script>

<template>
  <div style="padding:var(--space-lg);max-width:1100px;margin:0 auto;width:100%;">
    <h1 style="margin-bottom:var(--space-lg);">全局数据统计</h1>

    <!-- Loading State -->
    <template v-if="loading">
      <NGrid cols="4" :x-gap="12" :y-gap="12" responsive="screen" style="margin-bottom:var(--space-xl);">
        <NGi span="1 s:2 xs:4"><NCard style="border-radius:var(--radius-lg);"><NSkeleton height="100px" /></NCard></NGi>
        <NGi span="1 s:2 xs:4"><NCard style="border-radius:var(--radius-lg);"><NSkeleton height="100px" /></NCard></NGi>
        <NGi span="1 s:2 xs:4"><NCard style="border-radius:var(--radius-lg);"><NSkeleton height="100px" /></NCard></NGi>
        <NGi span="1 s:2 xs:4"><NCard style="border-radius:var(--radius-lg);"><NSkeleton height="100px" /></NCard></NGi>
      </NGrid>
      <NCard style="border-radius:var(--radius-lg);margin-bottom:var(--space-lg);"><NSkeleton height="200px" /></NCard>
      <NCard style="border-radius:var(--radius-lg);"><NSkeleton height="220px" /></NCard>
    </template>

    <!-- Empty State -->
    <template v-else-if="!stats">
      <NEmpty description="暂无统计数据，请稍后再试" style="margin-top:80px;" />
    </template>

    <!-- Data from Backend -->
    <template v-else>
      <!-- Key Metrics -->
      <NGrid cols="4" :x-gap="12" :y-gap="12" responsive="screen" style="margin-bottom:var(--space-xl);">
        <NGi span="1 s:2 xs:4"><NCard style="border-radius:var(--radius-lg);text-align:center;"><NIcon size="28" :component="PeopleOutline" color="var(--color-primary)" style="margin-bottom:4px;" /><NStatistic label="总用户数"><NNumberAnimation :from="0" :to="stats.totalUsers" /></NStatistic></NCard></NGi>
        <NGi span="1 s:2 xs:4"><NCard style="border-radius:var(--radius-lg);text-align:center;"><NIcon size="28" :component="StorefrontOutline" color="var(--color-accent)" style="margin-bottom:4px;" /><NStatistic label="食堂数"><NNumberAnimation :from="0" :to="stats.totalCanteens" /></NStatistic></NCard></NGi>
        <NGi span="1 s:2 xs:4"><NCard style="border-radius:var(--radius-lg);text-align:center;"><NIcon size="28" :component="CreateOutline" color="var(--color-warning)" style="margin-bottom:4px;" /><NStatistic label="今日订单"><NNumberAnimation :from="0" :to="stats.todayOrders" /></NStatistic></NCard></NGi>
        <NGi span="1 s:2 xs:4"><NCard style="border-radius:var(--radius-lg);text-align:center;"><NIcon size="28" :component="WalletOutline" color="var(--color-text)" style="margin-bottom:4px;" /><NStatistic label="客单价"><NNumberAnimation :from="0" :to="stats.avgOrderAmount" :precision="2" prefix="¥" /></NStatistic></NCard></NGi>
      </NGrid>

      <!-- Window Rating Ranking -->
      <NCard v-if="stats.windowRatingRanking && stats.windowRatingRanking.length" style="border-radius:var(--radius-lg);margin-bottom:var(--space-lg);">
        <template #header><span style="display:flex;align-items:center;gap:6px;"><NIcon size="18" :component="StarOutline" /> 窗口评分排行榜</span></template>
        <NList>
          <NListItem v-for="(w, idx) in stats.windowRatingRanking" :key="idx">
            <div style="display:flex;align-items:center;gap:12px;width:100%;">
              <NTag :type="idx < 3 ? 'warning' : 'default'" size="medium" round>{{ idx + 1 }}</NTag>
              <NText strong style="flex:1;">{{ w.windowName }}</NText>
              <NText depth="2" style="margin-right:16px;">{{ w.orderCount }} 单</NText>
              <NTag :type="w.avgRating >= 4.5 ? 'success' : 'info'" round><NIcon size="14" :component="StarOutline" style="margin-right:2px;" /> {{ w.avgRating }}</NTag>
            </div>
          </NListItem>
        </NList>
      </NCard>

      <!-- Daily Revenue by Week -->
      <NCard style="border-radius:var(--radius-lg);">
        <template #header><span style="display:flex;align-items:center;gap:6px;"><NIcon size="18" :component="TrendingUpOutline" /> 每日营业额统计</span></template>

        <template v-if="currentWeek">
          <div class="chart-grid">
            <!-- Bar chart -->
            <div class="chart-panel">
              <NText depth="3" class="chart-title"><NIcon size="14" :component="BarChartOutline" style="margin-right:4px;" />柱状图</NText>
              <div class="chart-box" @mouseleave="hoverIdx = null">
                <svg :viewBox="`0 0 ${W} ${H}`" style="width:100%;display:block;">
                  <defs>
                    <linearGradient id="revArea" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stop-color="var(--color-primary)" stop-opacity="0.18" />
                      <stop offset="100%" stop-color="var(--color-primary)" stop-opacity="0" />
                    </linearGradient>
                  </defs>
                  <!-- grid -->
                  <line v-for="t in chart.ticks" :key="'g'+t.y" :x1="PL" :x2="W-PR" :y1="t.y" :y2="t.y" stroke="var(--color-border)" stroke-width="1" />
                  <line :x1="PL" :x2="W-PR" :y1="baseline" :y2="baseline" stroke="var(--color-text-soft)" stroke-width="1" />
                  <!-- y labels -->
                  <text v-for="t in chart.ticks" :key="'t'+t.y" :x="PL-8" :y="t.y+4" text-anchor="end" font-size="11" fill="var(--color-text-soft)">¥{{ fmtMoney(t.v) }}</text>
                  <!-- x labels -->
                  <text v-for="(p, i) in chart.pts" :key="'x'+i" :x="p.x" :y="H-10" text-anchor="middle" font-size="11" fill="var(--color-text-soft)">{{ p.date }}</text>
                  <!-- bars -->
                  <path v-for="(b, i) in chart.bars" :key="'b'+i" :d="barPath(b.x, b.y, b.w, b.h, 4)" fill="var(--color-primary)" :opacity="hoverIdx === i ? 1 : 0.85" style="transition:opacity .15s ease;" />
                  <!-- value labels (只标有营业额的柱) -->
                  <text v-for="(b, i) in chart.bars" v-show="b.v > 0" :key="'v'+i" :x="b.x + b.w/2" :y="b.y - 6" text-anchor="middle" font-size="11" fill="var(--color-text)">¥{{ fmtMoney(b.v) }}</text>
                  <!-- hover hit areas -->
                  <rect v-for="(b, i) in chart.bars" :key="'h'+i" :x="b.x - (chart.slot - b.w)/2" :y="PT" :width="chart.slot" :height="plotH" fill="transparent" @mousemove="hoverIdx = i" />
                </svg>
                <div v-if="hoverDay" class="chart-tip" :style="tipStyle(hoverIdx)">{{ hoverDay.date }} · 营业额 ¥{{ fmtMoney(hoverDay.v) }}</div>
              </div>
            </div>

            <!-- Line chart -->
            <div class="chart-panel">
              <NText depth="3" class="chart-title"><NIcon size="14" :component="TrendingUpOutline" style="margin-right:4px;" />折线图</NText>
              <div class="chart-box" @mouseleave="hoverIdx = null">
                <svg :viewBox="`0 0 ${W} ${H}`" style="width:100%;display:block;">
                  <!-- grid -->
                  <line v-for="t in chart.ticks" :key="'g'+t.y" :x1="PL" :x2="W-PR" :y1="t.y" :y2="t.y" stroke="var(--color-border)" stroke-width="1" />
                  <line :x1="PL" :x2="W-PR" :y1="baseline" :y2="baseline" stroke="var(--color-text-soft)" stroke-width="1" />
                  <!-- y labels -->
                  <text v-for="t in chart.ticks" :key="'t'+t.y" :x="PL-8" :y="t.y+4" text-anchor="end" font-size="11" fill="var(--color-text-soft)">¥{{ fmtMoney(t.v) }}</text>
                  <!-- x labels -->
                  <text v-for="(p, i) in chart.pts" :key="'x'+i" :x="p.x" :y="H-10" text-anchor="middle" font-size="11" fill="var(--color-text-soft)">{{ p.date }}</text>
                  <!-- area + line -->
                  <path v-if="chart.areaPath" :d="chart.areaPath" fill="url(#revArea)" />
                  <path v-if="chart.linePath" :d="chart.linePath" fill="none" stroke="var(--color-primary)" stroke-width="2" stroke-linejoin="round" stroke-linecap="round" />
                  <!-- crosshair -->
                  <line v-if="hoverIdx !== null" :x1="chart.pts[hoverIdx].x" :x2="chart.pts[hoverIdx].x" :y1="PT" :y2="baseline" stroke="var(--color-text-soft)" stroke-width="1" stroke-dasharray="4 4" />
                  <!-- points -->
                  <circle v-for="(p, i) in chart.pts" :key="'p'+i" :cx="p.x" :cy="p.y" r="4" fill="var(--color-primary)" />
                  <!-- hover hit areas -->
                  <rect v-for="(b, i) in chart.bars" :key="'h'+i" :x="b.x - (chart.slot - b.w)/2" :y="PT" :width="chart.slot" :height="plotH" fill="transparent" @mousemove="hoverIdx = i" />
                </svg>
                <div v-if="hoverDay" class="chart-tip" :style="tipStyle(hoverIdx)">{{ hoverDay.date }} · 营业额 ¥{{ fmtMoney(hoverDay.v) }}</div>
              </div>
            </div>
          </div>

          <!-- Week navigation -->
          <div class="week-nav">
            <NText depth="3" style="font-size:0.85rem;">{{ weekLabel }}（{{ currentWeek.range }}）</NText>
            <div style="display:flex;gap:8px;flex-wrap:wrap;justify-content:center;">
              <NButton v-for="wk in weeks" :key="wk.w" size="small" round
                :type="wk.w === weekIndex ? 'primary' : 'default'"
                :disabled="isFutureWeek(wk)"
                @click="weekIndex = wk.w">
                {{ viewYear }}年{{ String(viewMonth).padStart(2, '0') }}月第{{ wk.w }}周
              </NButton>
            </div>
          </div>

          <!-- Week table -->
          <div class="revenue-table">
            <div v-for="d in currentWeek.days" :key="d.date" class="revenue-row">
              <NText depth="3" style="font-size:0.9rem;">{{ d.date }}</NText>
              <NText strong style="font-family:var(--font-display);">¥{{ fmtMoney(d.revenue) }}</NText>
            </div>
          </div>
        </template>
        <NEmpty v-else description="本月暂无营业额数据" style="padding:40px 0;" />
      </NCard>
    </template>
  </div>
</template>

<style scoped>
.chart-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--space-md);
}
@media (max-width: 820px) {
  .chart-grid { grid-template-columns: 1fr; }
}
.chart-panel {
  background: var(--color-bg);
  border-radius: var(--radius-md);
  padding: 12px 16px;
}
.chart-title {
  display: flex;
  align-items: center;
  font-size: 0.85rem;
  margin-bottom: 8px;
}
.chart-box { position: relative; }
.chart-tip {
  position: absolute;
  top: 4px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  box-shadow: 0 4px 12px rgba(0,0,0,0.08);
  padding: 4px 10px;
  font-size: 0.8rem;
  color: var(--color-text);
  pointer-events: none;
  white-space: nowrap;
  z-index: 10;
}
.week-nav {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  margin-top: var(--space-lg);
}
.revenue-table {
  margin-top: var(--space-md);
  border-top: 1px solid var(--color-border-light);
}
.revenue-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 12px;
  border-bottom: 1px solid var(--color-border-light);
}
</style>
