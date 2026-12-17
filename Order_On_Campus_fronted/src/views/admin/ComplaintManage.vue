<script setup>
import { ref, watch, onMounted } from 'vue'
import { NCard, NTag, NButton, NSelect, NInput, NModal, NEmpty, NSpin, NText, NAlert, useMessage } from 'naive-ui'
import { complaintApi } from '@/api/complaint'
import { useUserStore } from '@/store/user'

const user = useUserStore()
const msg = useMessage()

const complaints = ref([])
const loading = ref(true)
const statusFilter = ref('')
const showHandle = ref(false)
const handling = ref(null)
const submitting = ref(false)
const handleForm = ref({ status: 2, handleResult: '' })

const statusOptions = [
  { label: '全部', value: '' },
  { label: '待处理', value: 0 },
  { label: '处理中', value: 1 },
  { label: '成立', value: 2 },
  { label: '不成立', value: 3 },
  { label: '已关闭', value: 4 },
]
const handleStatusOptions = [
  { label: '成立', value: 2 },
  { label: '不成立', value: 3 },
  { label: '关闭', value: 4 },
]
const typeLabels = {
  food_safety: '食品安全',
  quality: '餐品质量',
  timeout: '出餐超时',
  service: '服务态度',
}
const statusLabels = { 0: '待处理', 1: '处理中', 2: '成立', 3: '不成立', 4: '已关闭' }
const statusTagTypes = { 0: 'warning', 1: 'info', 2: 'error', 3: 'success', 4: 'default' }

async function fetchList() {
  loading.value = true
  try {
    const params = statusFilter.value === '' ? {} : { status: statusFilter.value }
    const res = await complaintApi.list(params)
    complaints.value = res.data || []
  } catch {
    complaints.value = []
  } finally {
    loading.value = false
  }
}

watch(statusFilter, fetchList)
onMounted(fetchList)

function openHandle(c) {
  if (c.status >= 2) return
  handling.value = c
  handleForm.value = { status: 2, handleResult: '' }
  showHandle.value = true
}

async function submitHandle() {
  if (!handling.value) return
  submitting.value = true
  try {
    const res = await complaintApi.handle(handling.value.id, { ...handleForm.value })
    // 403 不会在拦截器里登出；成功才刷新
    if (res.code === 200) {
      showHandle.value = false
      fetchList()
    }
  } catch {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

function formatTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 16) : ''
}
</script>

<template>
  <div class="complaint-page">
    <div class="page-head">
      <div>
        <h2>投诉工单</h2>
        <p>食品安全类投诉只能由平台判定；商户可处理质量 / 超时 / 服务类。</p>
      </div>
      <NSelect v-model:value="statusFilter" :options="statusOptions" style="width:140px;" />
    </div>

    <NSpin :show="loading" style="min-height:300px;">
      <div v-if="complaints.length" class="complaint-list">
        <NCard v-for="c in complaints" :key="c.id" size="small" class="complaint-item">
          <div class="item-top">
            <NTag :type="c.type === 'food_safety' ? 'error' : 'info'" size="small">
              {{ typeLabels[c.type] || c.type }}
            </NTag>
            <NTag :type="statusTagTypes[c.status] || 'default'" size="small">
              {{ statusLabels[c.status] || c.status }}
            </NTag>
            <span class="window-name">{{ c.windowName || ('窗口 ' + c.windowId) }}</span>
            <span class="time">{{ formatTime(c.createTime) }}</span>
          </div>
          <div class="content">{{ c.content }}</div>
          <div v-if="c.handleResult" class="result">处理结果：{{ c.handleResult }}</div>
          <div class="item-actions">
            <NText v-if="c.type === 'food_safety' && !user.isSystemAdmin" depth="3" style="font-size:0.8rem;">
              食安类仅平台可判定
            </NText>
            <NButton v-if="c.status < 2" size="small" type="primary" @click="openHandle(c)">处理</NButton>
            <NText v-else depth="3" style="font-size:0.8rem;">已处理</NText>
          </div>
        </NCard>
      </div>
      <NEmpty v-else-if="!loading" description="暂无投诉工单" style="margin-top:80px;" />
    </NSpin>

    <NModal v-model:show="showHandle" preset="card" title="处理投诉" style="width:480px;border-radius:var(--radius-xl);">
      <div v-if="handling" class="handle-body">
        <NAlert v-if="handling.type === 'food_safety' && !user.isSystemAdmin" type="warning" :show-icon="false" style="margin-bottom:12px;">
          食品安全类投诉仅平台可判定，提交会被拒绝（业务码 403）。
        </NAlert>
        <div class="handle-meta">
          <NTag :type="handling.type === 'food_safety' ? 'error' : 'info'" size="small">
            {{ typeLabels[handling.type] || handling.type }}
          </NTag>
          <span>{{ handling.windowName }}</span>
        </div>
        <p class="handle-content">{{ handling.content }}</p>
        <NSelect v-model:value="handleForm.status" :options="handleStatusOptions" style="margin-bottom:12px;" />
        <NInput v-model:value="handleForm.handleResult" type="textarea" placeholder="处理说明（可选）"
                :autosize="{ minRows: 3 }" maxlength="500" show-count />
      </div>
      <template #footer>
        <div style="display:flex;justify-content:flex-end;gap:8px;">
          <NButton @click="showHandle = false">取消</NButton>
          <NButton type="primary" :loading="submitting" @click="submitHandle">提交处理</NButton>
        </div>
      </template>
    </NModal>
  </div>
</template>

<style scoped>
.complaint-page { max-width: 900px; margin: 0 auto; padding: 24px 20px 60px; }
.page-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; margin-bottom: 16px; }
.page-head h2 { margin: 0 0 4px; font-family: var(--font-display); }
.page-head p { margin: 0; color: var(--color-text-soft); font-size: 0.85rem; }
.complaint-list { display: flex; flex-direction: column; gap: 12px; }
.item-top { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.window-name { font-weight: 600; color: var(--color-text); }
.time { margin-left: auto; font-size: 0.78rem; color: var(--color-text-soft); }
.content { margin-top: 10px; color: var(--color-text); white-space: pre-wrap; }
.result { margin-top: 8px; padding: 8px 12px; background: var(--color-bg); border-radius: var(--radius-md); font-size: 0.85rem; color: var(--color-text-soft); }
.item-actions { margin-top: 10px; display: flex; align-items: center; justify-content: flex-end; gap: 12px; }
.handle-meta { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; }
.handle-content { margin: 0 0 12px; color: var(--color-text-soft); white-space: pre-wrap; }
</style>