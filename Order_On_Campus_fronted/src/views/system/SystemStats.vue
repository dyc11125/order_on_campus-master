<script setup>
import { ref, computed } from 'vue'
import { NCard, NGi, NGrid, NText, NTag, NStatistic, NNumberAnimation, NList, NListItem, NSkeleton, NEmpty, NIcon } from 'naive-ui'
import { PeopleOutline, StorefrontOutline, CreateOutline, WalletOutline, StarOutline, BarChartOutline } from '@vicons/ionicons5'
import { statsApi } from '@/api/stats'

const loading = ref(true)
const stats = ref(null)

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

fetchStats()

const maxMonthly = computed(() => {
  const trend = stats.value?.monthlyOrderTrend
  if (!trend || trend.length === 0) return 1
  return Math.max(...trend.map(d => d.count), 1)
})

const hasTrendData = computed(() => {
  const trend = stats.value?.monthlyOrderTrend
  return trend && trend.length > 0 && trend.some(d => d.count > 0)
})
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

      <!-- Monthly Order Trend -->
      <NCard style="border-radius:var(--radius-lg);">
        <template #header><span style="display:flex;align-items:center;gap:6px;"><NIcon size="18" :component="BarChartOutline" /> 月度订单趋势</span></template>
        <template v-if="hasTrendData">
          <div style="display:flex;align-items:flex-end;gap:16px;height:200px;padding-top:16px;">
            <div v-for="d in stats.monthlyOrderTrend" :key="d.date" style="flex:1;display:flex;flex-direction:column;align-items:center;gap:6px;">
              <NText depth="2" style="font-size:0.8rem;">{{ d.count }}</NText>
              <div :style="{ width:'100%', height:`${Math.max((d.count/maxMonthly)*160, d.count > 0 ? 8 : 0)}px`, background:'linear-gradient(180deg, var(--color-primary), var(--color-primary-soft))', borderRadius:'8px 8px 0 0', opacity: d.count > 0 ? 0.7 + 0.3 * (d.count/maxMonthly) : 0.3, transition:'all .3s ease' }"></div>
              <NText depth="3" style="font-size:0.75rem;">{{ d.date }}</NText>
            </div>
          </div>
        </template>
        <NEmpty v-else description="近30天暂无订单数据，产生的订单会自动记录在这里" style="padding:40px 0;" />
      </NCard>
    </template>
  </div>
</template>
