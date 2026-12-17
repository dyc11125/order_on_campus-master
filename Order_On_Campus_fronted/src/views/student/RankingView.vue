<script setup>
import { ref, onMounted } from 'vue'
import { canteenApi } from '@/api/canteen'
import { rankingApi } from '@/api/ranking'
import { NTabs, NTabPane, NSpin, NEmpty, NIcon } from 'naive-ui'
import { TrophyOutline } from '@vicons/ionicons5'

const canteens = ref([])
const activeTab = ref('global')
const items = ref([])
const loading = ref(true)

async function fetchCanteens() {
  try {
    const res = await canteenApi.list({ status: 1 })
    canteens.value = res.data.records || []
  } catch {
    canteens.value = []
  }
}

async function fetchRanking() {
  loading.value = true
  try {
    const params = activeTab.value === 'global'
      ? { scope: 'global' }
      : { scope: 'canteen', canteenId: activeTab.value }
    const res = await rankingApi.list(params)
    items.value = res.data || []
  } catch {
    items.value = []
  } finally {
    loading.value = false
  }
}

function switchTab(key) {
  activeTab.value = key
  fetchRanking()
}

onMounted(async () => {
  await fetchCanteens()
  await fetchRanking()
})
</script>

<template>
  <div class="ranking-page">
    <div class="ranking-header">
      <h2 class="ranking-title">
        <NIcon :component="TrophyOutline" size="24" />
        本周榜单
      </h2>
      <p class="ranking-desc">前 3 名固定展示，第 4–10 名每周轮换；分数来自评价与投诉。</p>
    </div>

    <NTabs :value="activeTab" type="line" @update:value="switchTab">
      <NTabPane name="global" tab="全站榜" />
      <NTabPane v-for="c in canteens" :key="c.id" :name="String(c.id)" :tab="c.name" />
    </NTabs>

    <NSpin :show="loading">
      <div v-if="items.length" class="ranking-list">
        <div
          v-for="item in items"
          :key="item.windowId"
          class="ranking-item"
          :class="{ top: item.rankNo <= 3 }"
        >
          <div class="rank-position">{{ item.displayOrder }}</div>
          <div class="rank-main">
            <div class="rank-name">{{ item.windowName }}</div>
            <div class="rank-sub">{{ item.canteenName }} · 第 {{ item.rankNo }} 名</div>
          </div>
          <div class="rank-score">{{ Number(item.score).toFixed(2) }}</div>
        </div>
      </div>
      <NEmpty v-else-if="!loading" description="本周榜单尚未生成" style="margin-top:60px;" />
    </NSpin>
  </div>
</template>

<style scoped>
.ranking-page {
  max-width: 900px;
  margin: 0 auto;
  padding: 28px 20px 60px;
}
.ranking-header { margin-bottom: 8px; }
.ranking-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-family: var(--font-display);
  font-size: 1.5rem;
  margin: 0 0 6px;
  color: var(--color-text);
}
.ranking-desc { margin: 0 0 12px; color: var(--color-text-soft); font-size: 0.88rem; }
.ranking-list { display: flex; flex-direction: column; gap: 10px; margin-top: 18px; }
.ranking-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 18px;
  border-radius: var(--radius-md);
  background: var(--color-card);
  border: 1px solid var(--color-border);
  transition: transform .18s ease, box-shadow .18s ease;
}
.ranking-item:hover { transform: translateY(-1px); box-shadow: 0 6px 18px rgba(0,0,0,.06); }
.ranking-item.top {
  border-color: rgba(240, 173, 78, .55);
  background: linear-gradient(90deg, rgba(240, 173, 78, .10), var(--color-card) 55%);
}
.rank-position {
  width: 34px;
  height: 34px;
  flex: 0 0 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--color-fill);
  font-weight: 700;
  font-size: 0.95rem;
  color: var(--color-text-soft);
}
.ranking-item.top .rank-position {
  background: linear-gradient(135deg, #f6c96b, #e9a23b);
  color: #fff;
}
.rank-main { flex: 1; min-width: 0; }
.rank-name { font-weight: 600; color: var(--color-text); }
.rank-sub { font-size: 0.8rem; color: var(--color-text-soft); margin-top: 2px; }
.rank-score {
  font-family: var(--font-display);
  font-size: 1.15rem;
  font-weight: 700;
  color: var(--color-warning, #e9a23b);
}
</style>