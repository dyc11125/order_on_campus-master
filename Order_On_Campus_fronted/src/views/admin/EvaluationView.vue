<script setup>
import { ref, computed, onMounted, h } from 'vue'
import { evaluationApi } from '@/api/evaluation'
import { useUserStore } from '@/store/user'
import {
  NButton, NIcon, NRate, NTag, NInput, NCard, useMessage, NText, NEmpty,
  NSelect, NBadge, NAvatar
} from 'naive-ui'
import { ChatboxOutline, ArrowBackOutline, StarOutline, RefreshOutline, CartOutline } from '@vicons/ionicons5'

const msg = useMessage()
const user = useUserStore()
const evals = ref([])
const loading = ref(false)
const ratingFilter = ref(0)
const windowFilter = ref('all')
const replyFilter = ref(false) // 仅待回复
const selectedId = ref(null)
const replyText = ref('')

const ratingOptions = [
  { label: '全部评分', value: 0 },
  { label: '⭐⭐⭐⭐⭐', value: 5 },
  { label: '⭐⭐⭐⭐', value: 4 },
  { label: '⭐⭐⭐', value: 3 },
  { label: '⭐⭐', value: 2 },
  { label: '⭐', value: 1 },
]

// 从数据中提取窗口列表
const evalWindows = computed(() => {
  const set = new Set()
  evals.value.forEach(e => { if (e._windowName) set.add(e._windowName) })
  return Array.from(set)
})

const filteredList = computed(() => {
  let list = [...evals.value]
  if (windowFilter.value !== 'all') list = list.filter(e => e._windowName === windowFilter.value)
  if (ratingFilter.value !== 0) list = list.filter(e => e.rating === ratingFilter.value)
  if (replyFilter.value) list = list.filter(e => !e.reply)
  return list
})

const selected = computed(() => evals.value.find(e => e.id === selectedId.value))

const baseEvals = computed(() => windowFilter.value === 'all' ? evals.value : evals.value.filter(e => e._windowName === windowFilter.value))

const avgRating = computed(() => {
  const list = baseEvals.value
  if (!list.length) return 0
  return (list.reduce((s, e) => s + e.rating, 0) / list.length).toFixed(1)
})

const distribution = computed(() => {
  const dist = { 5: 0, 4: 0, 3: 0, 2: 0, 1: 0 }
  baseEvals.value.forEach(e => { if (dist[e.rating] !== undefined) dist[e.rating]++ })
  return dist
})

async function fetchEvals() {
  const mw = (() => { try { return JSON.parse(localStorage.getItem('managedWindows') || '[]') } catch { return [] } })()
  const mwid = (() => { try { return JSON.parse(localStorage.getItem('managedWindowId') || 'null') } catch { return null } })()
  const windows = user.managedWindows?.length ? user.managedWindows
    : mw.length ? mw : mwid ? [{ id: mwid }] : []
  if (!windows.length) { console.warn('EvaluationView: no windows'); return }
  loading.value = true
  try {
    let all = []
    for (const w of windows) {
      const res = await evaluationApi.list({ windowId: w.id })
      const records = (res.data?.records || []).map(r => ({ ...r, _windowName: w.name || ('窗口'+w.id) }))
      all.push(...records)
    }
    evals.value = all
  } catch { evals.value = [] }
  finally { loading.value = false }
}
function refresh() { fetchEvals() }
onMounted(fetchEvals)

async function fetchData(windowId) {
  loading.value = true
  try {
    const res = await evaluationApi.list({ windowId })
    evals.value = res.data?.records || res.data || []
  } catch { evals.value = [] }
  finally { loading.value = false }
}

function selectEval(row) {
  selectedId.value = row.id
  replyText.value = evals.value.find(e => e.id === row.id)?.reply || ''
}

function backToList() { selectedId.value = null }

async function doReply() {
  if (!replyText.value.trim()) { msg.warning('请先输入回复内容'); return }
  try {
    await evaluationApi.reply(selectedId.value, replyText.value)
    msg.success('回复成功')
    await fetchData()
    backToList()
  } catch { msg.error('回复失败') }
}
</script>

<template>
  <div class="admin-page">
    <!-- Header -->
    <div class="page-header">
      <div>
        <h1 class="page-title">评价管理</h1>
        <NText depth="2">{{ user.managedWindowName }} · 平均 {{ avgRating }} 分 · {{ evals.length }} 条评价</NText>
      </div>
      <NButton v-if="!selectedId" circle @click="refresh"><template #icon><NIcon :component="RefreshOutline" /></template></NButton>
    </div>

    <!-- List View -->
    <template v-if="!selectedId">
      <!-- Stats Row -->
      <div class="stats-row" v-if="evals.length">
        <div class="stat-card">
          <div class="stat-value">{{ avgRating }}</div>
          <div class="stat-label">平均评分</div>
        </div>
        <div class="stat-card">
          <div class="stat-value">{{ evals.length }}</div>
          <div class="stat-label">总评价数</div>
        </div>
        <div class="stat-card">
          <div class="stat-value">{{ evals.filter(e=>!e.reply).length }}</div>
          <div class="stat-label">待回复</div>
        </div>
      </div>

      <!-- Filters -->
      <div style="margin-bottom:16px;display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
        <NButton :type="windowFilter==='all'?'primary':'default'" round size="small" @click="windowFilter='all'">全部窗口</NButton>
        <NButton v-for="w in evalWindows" :key="w" :type="windowFilter===w?'primary':'default'" round size="small" @click="windowFilter=w">{{ w }}</NButton>
        <div style="width:1px;background:var(--color-border-light);height:20px;margin:0 4px;" />
        <NButton :type="replyFilter?'warning':'default'" round size="small" @click="replyFilter=!replyFilter">
          {{ replyFilter ? '仅看待回复' : '待回复' }}
        </NButton>
        <NSelect v-model:value="ratingFilter" :options="ratingOptions" size="small" style="width:150px;" />
      </div>

      <!-- Review Cards -->
      <NEmpty v-if="!loading && !filteredList.length" description="暂无评价" />
      <div v-else class="review-list">
        <NCard v-for="e in filteredList" :key="e.id" hoverable class="review-card" @click="selectEval(e)">
          <div class="review-top">
            <NAvatar round size="small" :style="{ background: 'var(--color-primary)' }">{{ (e.userName||'?')[0] }}</NAvatar>
            <NText strong>{{ e.userName }}</NText>
            <NRate :value="e.rating" readonly size="small" />
            <div style="flex:1;" />
            <NBadge v-if="!e.reply" dot type="warning" />
            <NTag :type="e.reply ? 'success' : 'warning'" size="small" round>{{ e.reply ? '已回复' : '待回复' }}</NTag>
          </div>
          <div v-if="e.orderItems && e.orderItems.length" style="margin:4px 0;font-size:0.78rem;color:var(--color-text-soft);"><NIcon size="12" :component="CartOutline" style="margin-right:2px;vertical-align:middle;" /> {{ e.orderItems.join('、') }}</div>
          <NText depth="2" style="margin:4px 0;display:block;">{{ e.content || '无文字评价' }}</NText>
          <NText depth="3" style="font-size:0.75rem;">{{ e.createTime }}</NText>
        </NCard>
      </div>
    </template>

    <!-- Detail / Reply View -->
    <template v-else-if="selected">
      <NButton text size="large" @click="backToList" style="margin-bottom:16px;">
        <template #icon><NIcon :component="ArrowBackOutline" /></template>返回列表
      </NButton>

      <NCard class="detail-card">
        <!-- Review Info -->
        <div class="detail-header">
          <NAvatar round size="large" :style="{ background: 'var(--color-primary)' }">{{ (selected.userName||'?')[0] }}</NAvatar>
          <div>
            <NText strong style="font-size:1.2rem;">{{ selected.userName }}</NText>
            <div style="display:flex;align-items:center;gap:8px;">
              <NRate :value="selected.rating" readonly size="small" />
              <NText depth="3" style="font-size:0.8rem;">{{ selected.createTime }}</NText>
            </div>
          </div>
        </div>

        <!-- Order Info -->
        <div v-if="selected.orderItems && selected.orderItems.length" style="margin-bottom:16px;">
          <NText depth="3" class="section-label">关联订单</NText>
          <div style="background:var(--color-bg);padding:12px 16px;border-radius:var(--radius-md);display:flex;align-items:center;gap:8px;">
            <NText depth="2" style="font-size:0.85rem;">{{ selected.orderNo || '订单' }}</NText>
            <NText style="color:var(--color-text-soft);"><NIcon size="12" :component="CartOutline" style="margin-right:2px;vertical-align:middle;" /> {{ selected.orderItems.join('、') }}</NText>
          </div>
        </div>

        <!-- Content -->
        <div class="content-block">
          <NText>{{ selected.content || '无文字评价' }}</NText>
        </div>

        <!-- Existing Reply -->
        <div v-if="selected.reply" class="reply-block">
          <NText depth="3" style="font-size:0.75rem;margin-bottom:4px;display:block;">当前回复</NText>
          <NText>{{ selected.reply }}</NText>
        </div>

        <!-- Reply Input -->
        <div style="margin-top:20px;">
          <NText depth="3" style="display:block;margin-bottom:8px;">{{ selected.reply ? '修改回复' : '输入回复' }}</NText>
          <NInput v-model:value="replyText" type="textarea" :autosize="{ minRows: 3, maxRows: 6 }"
            placeholder="回复顾客的评价..." />
          <NButton type="primary" size="large" round block style="margin-top:12px;" @click="doReply">
            <template #icon><NIcon :component="ChatboxOutline" /></template>
            {{ selected.reply ? '更新回复' : '提交回复' }}
          </NButton>
        </div>
      </NCard>
    </template>
  </div>
</template>

<style scoped>
.admin-page { padding: var(--space-lg); max-width: 1200px; margin: 0 auto; width: 100%; }
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 24px; }
.page-title { font-family: var(--font-display); font-size: 1.6rem; margin: 0; }

.stats-row { display: flex; gap: 12px; margin-bottom: 20px; }
.stat-card { flex: 1; background: var(--color-surface); border-radius: var(--radius-md); padding: 16px; text-align: center; border: 1px solid var(--color-border-light); }
.stat-value { font-family: var(--font-display); font-size: 1.5rem; color: var(--color-primary); font-weight: 700; }
.stat-label { font-size: 0.8rem; color: var(--color-text-soft); margin-top: 4px; }

.review-list { display: flex; flex-direction: column; gap: 8px; }
.review-card { border-radius: var(--radius-md) !important; cursor: pointer; transition: all .15s; }
.review-card:hover { transform: translateX(3px); border-color: var(--color-primary) !important; }
.review-top { display: flex; align-items: center; gap: 10px; }

.detail-card { border-radius: var(--radius-lg) !important; padding: 8px; }
.detail-header { display: flex; align-items: center; gap: 14px; margin-bottom: 20px; }
.content-block { background: var(--color-bg); padding: 16px; border-radius: var(--radius-md); line-height: 1.7; margin-bottom: 16px; }
.reply-block { background: var(--color-accent-soft); border-left: 3px solid var(--color-accent); padding: 14px; border-radius: 0 var(--radius-sm) var(--radius-sm) 0; }
</style>
