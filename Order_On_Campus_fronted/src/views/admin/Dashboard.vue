<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { NIcon, NCard, NGi, NGrid, NText, NTag, NStatistic, NNumberAnimation, NSkeleton, NEmpty } from 'naive-ui'
import { FastFoodOutline, CartOutline, PeopleOutline, BarChartOutline, ArrowForwardOutline, RefreshOutline, CreateOutline, NotificationsOutline, WalletOutline } from '@vicons/ionicons5'
import { statsApi } from '@/api/stats'

const router = useRouter()
const user = useUserStore()

const loading = ref(true)
const stats = ref(null)

async function fetchStats() {
  loading.value = true
  try {
    const mw = (() => { try { return JSON.parse(localStorage.getItem('managedWindows') || '[]') } catch { return [] } })()
    const wid = user.managedWindows?.[0]?.id || (mw[0]?.id) || user.managedWindowId || (() => { try { return JSON.parse(localStorage.getItem('managedWindowId') || 'null') } catch { return null } })()
    if (!wid) { console.warn('Dashboard: no window'); return }
    const res = await statsApi.window(wid, {})
    stats.value = res.data
  } catch {
    stats.value = null
  } finally {
    loading.value = false
  }
}

fetchStats()

const statCards = computed(() => {
  if (!stats.value) return []
  return [
    { label: '今日订单', value: stats.value.todayOrderCount || 0, icon: CreateOutline, color: 'var(--color-primary)' },
    { label: '待处理', value: stats.value.pendingOrders || 0, icon: NotificationsOutline, color: 'var(--color-warning)' },
    { label: '在线菜品', value: stats.value.onlineDishCount || 0, icon: FastFoodOutline, color: 'var(--color-accent)' },
    { label: '今日收入', value: stats.value.todayTotalAmount || 0, icon: WalletOutline, color: 'var(--color-text)', isMoney: true },
  ]
})

const quickActions = [
  { label: '菜品管理', desc: '添加/编辑/下架菜品', icon: FastFoodOutline, path: '/admin/dishes' },
  { label: '订单处理', desc: '查看和处理新订单', icon: CartOutline, path: '/admin/orders' },
  { label: '查看评价', desc: '查看和回复学生评价', icon: PeopleOutline, path: '/admin/evaluations' },
  { label: '数据报表', desc: '查看营业数据分析', icon: BarChartOutline, path: '/admin/stats' },
]
</script>

<template>
  <div style="padding:var(--space-xl) var(--space-lg);max-width:1200px;margin:0 auto;width:100%;">
    <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:var(--space-xl);">
      <div>
        <h1 style="margin:0;display:flex;align-items:center;gap:8px;"><NIcon :component="FastFoodOutline" size="28" /> 工作台</h1>
        <NText depth="2">欢迎回来，{{ user.profile?.realName || '管理员' }}</NText>
      </div>
      <div style="display:flex;align-items:center;gap:12px;">
        <NButton circle @click="fetchStats"><template #icon><NIcon :component="RefreshOutline" /></template></NButton>
        <NTag type="success" size="large" round>营业中</NTag>
      </div>
    </div>

    <!-- Loading State -->
    <template v-if="loading">
      <NGrid cols="4" :x-gap="16" :y-gap="16" responsive="screen" style="margin-bottom:var(--space-xl);">
        <NGi v-for="i in 4" :key="i" span="1 s:2 xs:4">
          <NCard style="text-align:center;"><NSkeleton height="80px" /></NCard>
        </NGi>
      </NGrid>
    </template>

    <!-- Stats from Backend -->
    <template v-else-if="stats">
      <NGrid cols="4" :x-gap="16" :y-gap="16" responsive="screen" style="margin-bottom:var(--space-xl);">
        <NGi v-for="s in statCards" :key="s.label" span="1 s:2 xs:4">
          <NCard style="text-align:center;border:1px solid var(--color-border);border-radius:var(--radius-md);">
            <NIcon size="32" :component="s.icon" :color="s.color" style="margin-bottom:2px;" />
            <NStatistic :label="s.label" style="margin-top:4px;">
              <NNumberAnimation :from="0" :to="s.value" :precision="s.isMoney ? 2 : 0" />
            </NStatistic>
          </NCard>
        </NGi>
      </NGrid>
    </template>

    <!-- Empty State (no data from backend yet) -->
    <template v-else>
      <NEmpty description="暂无统计数据，等待后端数据接入后自动显示" style="margin-bottom:var(--space-xl);margin-top:20px;" />
    </template>

    <!-- Quick Actions (always shown) -->
    <h3 style="margin-bottom:var(--space-md);">快捷操作</h3>
    <div style="display:flex;flex-direction:column;gap:12px;">
      <NCard
        v-for="a in quickActions" :key="a.label"
        hoverable style="cursor:pointer;border:1px solid var(--color-border);border-radius:var(--radius-md);"
        @click="router.push(a.path)"
      >
        <div style="display:flex;align-items:center;gap:16px;">
          <div style="width:48px;height:48px;border-radius:var(--radius-sm);background:var(--color-primary-soft);display:flex;align-items:center;justify-content:center;">
            <NIcon size="24" color="var(--color-primary)" :component="a.icon" />
          </div>
          <div style="flex:1;">
            <NText strong>{{ a.label }}</NText>
            <NText depth="3" style="display:block;font-size:0.85rem;">{{ a.desc }}</NText>
          </div>
          <NIcon :component="ArrowForwardOutline" color="var(--color-text-soft)" />
        </div>
      </NCard>
    </div>
  </div>
</template>
