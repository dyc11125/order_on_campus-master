<script setup>
import { ref, computed, onMounted } from 'vue'
import { NCard, NGi, NGrid, NText, NTag, NStatistic, NNumberAnimation, NList, NListItem, NProgress, NEmpty, NSpin, NButton, NIcon } from 'naive-ui'
import { RefreshOutline, CreateOutline, WalletOutline, StarOutline, TimeOutline, BarChartOutline, FastFoodOutline } from '@vicons/ionicons5'
import { statsApi } from '@/api/stats'
import { useUserStore } from '@/store/user'

const user = useUserStore()
const loading = ref(true)

const windowStats = ref(null)

const topDishes = computed(() => windowStats.value?.topDishes || [])
const timeSlots = computed(() => windowStats.value?.timeSlotDistribution || [])
const weeklyTrend = computed(() => windowStats.value?.weeklyTrend || [])

const maxWeekly = computed(() => {
  const t = weeklyTrend.value
  return t.length ? Math.max(...t.map(d => d.count), 1) : 1
})

const hasWeeklyTrend = computed(() => weeklyTrend.value.some(d => d.count > 0))

async function fetchStats() {
  const mw = (() => { try { return JSON.parse(localStorage.getItem('managedWindows') || '[]') } catch { return [] } })()
  const wid = user.managedWindows?.[0]?.id || (mw[0]?.id) || user.managedWindowId || (() => { try { return JSON.parse(localStorage.getItem('managedWindowId') || 'null') } catch { return null } })()
  if (!wid) { loading.value = false; console.warn('StatsView: no window'); return }
  loading.value = true
  try {
    const res = await statsApi.window(wid)
    windowStats.value = res.data
  } catch { windowStats.value = null }
  finally { loading.value = false }
}
function refresh() { fetchStats() }
onMounted(fetchStats)
</script>

<template>
  <NSpin :show="loading" style="min-height:400px;">
    <div style="padding:var(--space-lg);max-width:1200px;margin:0 auto;width:100%;">
      <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:var(--space-lg);">
        <h1 style="margin:0;">数据统计</h1>
        <NButton circle @click="refresh"><template #icon><NIcon :component="RefreshOutline" /></template></NButton>
      </div>

      <NEmpty v-if="!loading && !windowStats" description="暂无统计数据" style="padding:80px 0;" />

      <template v-if="windowStats">
        <!-- Key Metrics -->
        <NGrid cols="4" :x-gap="12" :y-gap="12" responsive="screen" style="margin-bottom:var(--space-xl);">
          <NGi span="1 s:2 xs:4">
            <NCard style="border-radius:var(--radius-lg);text-align:center;">
              <NIcon size="28" :component="CreateOutline" color="var(--color-primary)" style="margin-bottom:4px;" />
              <NStatistic label="今日订单">
                <NNumberAnimation :from="0" :to="windowStats.todayOrderCount ?? 0" />
              </NStatistic>
            </NCard>
          </NGi>
          <NGi span="1 s:2 xs:4">
            <NCard style="border-radius:var(--radius-lg);text-align:center;">
              <NIcon size="28" :component="WalletOutline" color="var(--color-warning)" style="margin-bottom:4px;" />
              <NStatistic label="今日营业额">
                <NNumberAnimation :from="0" :to="windowStats.todayTotalAmount ?? 0" :precision="2" prefix="¥" />
              </NStatistic>
            </NCard>
          </NGi>
          <NGi span="1 s:2 xs:4">
            <NCard style="border-radius:var(--radius-lg);text-align:center;">
              <NIcon size="28" :component="StarOutline" color="var(--color-gold)" style="margin-bottom:4px;" />
              <NStatistic label="平均评分">
                <NNumberAnimation :from="0" :to="windowStats.avgRating ?? 0" :precision="1" />
              </NStatistic>
            </NCard>
          </NGi>
          <NGi span="1 s:2 xs:4">
            <NCard style="border-radius:var(--radius-lg);text-align:center;">
              <NIcon size="28" :component="TimeOutline" color="var(--color-accent)" style="margin-bottom:4px;" />
              <NStatistic label="待处理订单">
                <NNumberAnimation :from="0" :to="windowStats.pendingOrders ?? 0" />
              </NStatistic>
            </NCard>
          </NGi>
        </NGrid>

        <!-- Top Dishes + Time Distribution -->
        <NGrid cols="2" :x-gap="16" :y-gap="16" responsive="screen" style="margin-bottom:var(--space-lg);">
          <NGi span="1 s:2">
            <NCard style="border-radius:var(--radius-lg);">
              <template #header><span style="display:flex;align-items:center;gap:6px;"><NIcon size="18" :component="FastFoodOutline" /> 热门菜品</span></template>
              <NList v-if="topDishes.length">
                <NListItem v-for="(d, idx) in topDishes" :key="idx">
                  <div style="display:flex;align-items:center;gap:12px;width:100%;">
                    <NTag :type="idx < 3 ? 'warning' : 'default'" size="small" round>{{ idx + 1 }}</NTag>
                    <NText style="flex:1;">{{ d.name }}</NText>
                    <NText depth="2">{{ d.sales }} 单</NText>
                  </div>
                </NListItem>
              </NList>
              <NEmpty v-else description="暂无热门菜品数据" />
            </NCard>
          </NGi>
          <NGi span="1 s:2">
            <NCard style="border-radius:var(--radius-lg);">
              <template #header><span style="display:flex;align-items:center;gap:6px;"><NIcon size="18" :component="TimeOutline" /> 时段分布</span></template>
              <div v-if="timeSlots.length">
                <div v-for="t in timeSlots" :key="t.slot" style="margin-bottom:12px;">
                  <div style="display:flex;justify-content:space-between;margin-bottom:4px;">
                    <NText depth="2" style="font-size:0.9rem;">{{ t.slot }}</NText>
                    <NText style="font-size:0.9rem;">{{ t.count }} 单</NText>
                  </div>
                  <NProgress :percentage="Math.round((t.count / Math.max(...timeSlots.map(x=>x.count), 1)) * 100)" :height="8" :border-radius="4" />
                </div>
              </div>
              <NEmpty v-else description="暂无时段数据" />
            </NCard>
          </NGi>
        </NGrid>

        <!-- Weekly Trend -->
        <NCard style="border-radius:var(--radius-lg);">
          <template #header><span style="display:flex;align-items:center;gap:6px;"><NIcon size="18" :component="BarChartOutline" /> 本周订单趋势</span></template>
          <template v-if="hasWeeklyTrend">
            <div style="display:flex;align-items:flex-end;gap:12px;height:180px;padding-top:16px;">
              <div v-for="d in weeklyTrend" :key="d.date" style="flex:1;display:flex;flex-direction:column;align-items:center;gap:6px;">
                <NText depth="2" style="font-size:0.8rem;">{{ d.count }}</NText>
                <div :style="{
                  width:'100%',
                  height:`${Math.max((d.count/maxWeekly)*140, d.count > 0 ? 8 : 0)}px`,
                  background:'linear-gradient(180deg, var(--color-primary), var(--color-primary-soft))',
                  borderRadius:'8px 8px 0 0',
                  opacity: d.count > 0 ? 0.7 + 0.3 * (d.count/maxWeekly) : 0.3,
                  transition:'all .3s ease'
                }"></div>
                <NText depth="3" style="font-size:0.75rem;">{{ d.date }}</NText>
              </div>
            </div>
          </template>
          <NEmpty v-else description="暂无本周订单数据，产生的订单会自动统计" style="padding:40px 0;" />
        </NCard>
      </template>
    </div>
  </NSpin>
</template>
