<script setup>
import { ref, onMounted } from 'vue'
import { NCard, NSelect, NDatePicker, NButton, NSpin, NAlert, NTag, NEmpty, NText, NGrid, NGi, useMessage } from 'naive-ui'
import { windowApi } from '@/api/canteen'
import { prepApi } from '@/api/prep'
import { useUserStore } from '@/store/user'

const user = useUserStore()
const msg = useMessage()

const windows = ref([])
const windowId = ref(null)
const date = ref(formatDate(new Date()))
const loading = ref(false)
const result = ref(null)
const generated = ref(false)

function formatDate(d) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

async function fetchWindows() {
  try {
    const res = user.isSystemAdmin
      ? await windowApi.list({})
      : await windowApi.my()
    windows.value = (res.data || []).map(w => ({ label: w.name, value: w.id }))
    if (windows.value.length) windowId.value = windows.value[0].value
  } catch {
    windows.value = []
  }
}

async function generate() {
  if (!windowId.value) {
    msg.warning('请先选择窗口')
    return
  }
  loading.value = true
  generated.value = true
  try {
    const res = await prepApi.suggestion({ windowId: windowId.value, date: date.value })
    result.value = res.data || null
  } catch {
    result.value = null
  } finally {
    loading.value = false
  }
}

onMounted(fetchWindows)
</script>

<template>
  <div class="prep-page">
    <div class="page-head">
      <div>
        <h2>备餐建议</h2>
        <p>按近 28 天有效订单的分位数给建议量；模型失败时只返回数值。</p>
      </div>
    </div>

    <NCard size="small" style="margin-bottom:16px;">
      <div class="form-row">
        <NSelect v-model:value="windowId" :options="windows" placeholder="选择窗口" style="width:220px;" />
        <NDatePicker v-model:formatted-value="date" value-format="yyyy-MM-dd" type="date" style="width:170px;" />
        <NButton type="primary" :loading="loading" @click="generate">生成建议</NButton>
      </div>
    </NCard>

    <NSpin :show="loading" style="min-height:240px;">
      <template v-if="result">
        <NAlert v-if="result.samples < 8" type="warning" :show-icon="false" style="margin-bottom:16px;">
          近 28 天只有 {{ result.samples }} 天有效数据（少于 8 天），暂不生成建议。
        </NAlert>
        <NGrid v-else :cols="3" :x-gap="12" style="margin-bottom:16px;">
          <NGi><NCard size="small"><NText depth="3">p50 中位数</NText><div class="metric">{{ result.p50 }} 份</div></NCard></NGi>
          <NGi><NCard size="small"><NText depth="3">p90 分位</NText><div class="metric">{{ result.p90 }} 份</div></NCard></NGi>
          <NGi><NCard size="small"><NText depth="3">建议备餐量</NText><div class="metric accent">{{ result.suggestQty }} 份</div></NCard></NGi>
        </NGrid>
        <div v-if="result.samples >= 8" style="margin-bottom:16px;color:var(--color-text-soft);font-size:0.85rem;">
          样本：{{ result.samples }} 天
          <NTag v-if="result.degraded" type="warning" size="small" style="margin-left:8px;">模型降级：仅数值</NTag>
        </div>
        <NAlert v-if="result.advice" type="success" :show-icon="false">
          {{ result.advice }}
        </NAlert>
      </template>
      <NEmpty v-else-if="generated && !loading" description="没有拿到建议" style="margin-top:60px;" />
      <NText v-else depth="3" style="display:block;text-align:center;margin-top:60px;">
        选择窗口和日期后点击「生成建议」
      </NText>
    </NSpin>
  </div>
</template>

<style scoped>
.prep-page { max-width: 820px; margin: 0 auto; padding: 24px 20px 60px; }
.page-head h2 { margin: 0 0 4px; font-family: var(--font-display); }
.page-head p { margin: 0; color: var(--color-text-soft); font-size: 0.85rem; }
.form-row { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.metric { font-family: var(--font-display); font-size: 1.6rem; font-weight: 700; margin-top: 4px; }
.metric.accent { color: var(--color-primary); }
</style>