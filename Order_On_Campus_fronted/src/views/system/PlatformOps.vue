<script setup>
import { ref } from 'vue'
import { NCard, NButton, NAlert, NText, useMessage } from 'naive-ui'
import { platformApi } from '@/api/platform'

const msg = useMessage()
const recalcLoading = ref(false)
const rebuildLoading = ref(false)
const lastAction = ref('')

function today() {
  const d = new Date()
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

async function recalc() {
  recalcLoading.value = true
  try {
    const res = await platformApi.recalcScores()
    lastAction.value = `评分重算完成：${res.data?.windows ?? 0} 个档口（${res.data?.date || today()}）`
  } catch {
    lastAction.value = '评分重算失败'
  } finally {
    recalcLoading.value = false
  }
}

async function rebuild() {
  rebuildLoading.value = true
  try {
    const res = await platformApi.rebuildRanking(today())
    lastAction.value = `榜单重建完成：${res.data?.periodKey || ''}，${res.data?.rows ?? 0} 行`
  } catch {
    lastAction.value = '榜单重建失败'
  } finally {
    rebuildLoading.value = false
  }
}
</script>

<template>
  <div class="ops-page">
    <h2>平台运维</h2>
    <p class="desc">评分快照每日 03:10 自动重算；榜单每周一 03:00 生成。这里用于演示和补跑。</p>

    <NCard size="small" style="margin-bottom:16px;">
      <div class="ops-row">
        <div>
          <div class="ops-title">重算今日评分</div>
          <div class="ops-sub">评价 / 投诉处理后，需要重算才会反映到档口分数。</div>
        </div>
        <NButton type="primary" :loading="recalcLoading" @click="recalc">立即重算</NButton>
      </div>
    </NCard>

    <NCard size="small" style="margin-bottom:16px;">
      <div class="ops-row">
        <div>
          <div class="ops-title">重建本周榜单</div>
          <div class="ops-sub">分数变化后，重建才会更新 /rankings 的周快照。</div>
        </div>
        <NButton type="primary" :loading="rebuildLoading" @click="rebuild">重建榜单</NButton>
      </div>
    </NCard>

    <NAlert v-if="lastAction" type="success" :show-icon="false">{{ lastAction }}</NAlert>
    <NText depth="3" style="display:block;margin-top:16px;font-size:0.82rem;">
      说明：重算只更新分数快照；榜单是周快照，需要单独重建。
    </NText>
  </div>
</template>

<style scoped>
.ops-page { max-width: 760px; margin: 0 auto; padding: 24px 20px 60px; }
.ops-page h2 { margin: 0 0 4px; font-family: var(--font-display); }
.desc { margin: 0 0 18px; color: var(--color-text-soft); font-size: 0.85rem; }
.ops-row { display: flex; align-items: center; justify-content: space-between; gap: 16px; }
.ops-title { font-weight: 600; }
.ops-sub { color: var(--color-text-soft); font-size: 0.8rem; margin-top: 2px; }
</style>