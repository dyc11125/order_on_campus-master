<script setup>
import { ref, computed, onMounted, watch, h } from 'vue'
import { NButton, NIcon, NTag, NInput, NSelect, NPopconfirm, NCard, useMessage, NText, NEmpty, NDataTable, NSkeleton } from 'naive-ui'
import { AddOutline, TrashOutline, ArrowBackOutline } from '@vicons/ionicons5'
import UploadImage from '@/components/UploadImage.vue'
import { windowApi, canteenApi } from '@/api/canteen'

const msg = useMessage()
const windows = ref([])
const canteenList = ref([])
const loading = ref(false)
const selectedId = ref(null)
const showUrlInput = ref(false)
const canteenFilter = ref(0)

const canteenOptions = computed(() => [
  { label: '全部食堂', value: 0 },
  ...canteenList.value.map(c => ({ label: c.name, value: c.id })),
])

const selected = computed(() => windows.value.find(w => w.id === selectedId.value))
const filteredList = computed(() => windows.value)

async function fetchCanteens() {
  try {
    const res = await canteenApi.list({})
    const records = res.data?.records || res.data || []
    canteenList.value = Array.isArray(records) ? records : []
  } catch (e) {
    msg.error(e.message)
  }
}

async function fetchWindows(canteenId) {
  loading.value = true
  try {
    const params = {}
    if (canteenId) params.canteenId = canteenId
    const res = await windowApi.list(params)
    const records = res.data?.records || res.data || []
    windows.value = Array.isArray(records) ? records : []
  } catch (e) {
    msg.error(e.message)
  } finally {
    loading.value = false
  }
}

watch(canteenFilter, (val) => {
  fetchWindows(val || undefined)
})

function selectWindow(row) {
  selectedId.value = row.id
  showUrlInput.value = false
}

function backToList() {
  selectedId.value = null
}

async function addWindow() {
  try {
    const canteenId = canteenFilter.value || (canteenList.value[0]?.id || 0)
    const res = await windowApi.create({
      canteenId,
      name: '新窗口',
      description: '',
      adminName: '',
      status: 1,
      sortOrder: windows.value.length + 1,
    })
    msg.success('已添加新窗口')
    await fetchWindows(canteenFilter.value || undefined)
    const newId = res.data?.id
    if (newId) {
      selectedId.value = newId
    } else {
      const last = windows.value[windows.value.length - 1]
      if (last) selectedId.value = last.id
    }
  } catch (e) {
    msg.error(e.message)
  }
}

async function removeWindow() {
  if (!selected.value) return
  try {
    await windowApi.remove(selectedId.value)
    // msg.success('已删除')
    selectedId.value = null
    await fetchWindows(canteenFilter.value || undefined)
  } catch (e) {
    msg.error(e.message)
  }
}

async function toggleStatus() {
  const w = selected.value
  if (!w) return
  const newStatus = w.status === 1 ? 0 : 1
  try {
    await windowApi.update(w.id, { status: newStatus })
    w.status = newStatus
    msg.success(newStatus === 1 ? '已开业' : '已歇业')
  } catch (e) {
    msg.error(e.message)
  }
}

async function saveWindow() {
  const w = selected.value
  if (!w) return
  try {
    await windowApi.update(w.id, {
      name: w.name,
      description: w.description,
      canteenId: w.canteenId,
      adminName: w.adminName || '',
      status: w.status,
      sortOrder: w.sortOrder,
      image: w.image || '',
    })

    backToList()
  } catch (e) {
    msg.error(e.message)
  }
}

function onImageUploaded(result) {
  if (selected.value) selected.value.image = result.url
  showUrlInput.value = false
}

const columns = [
  { title: '窗口名称', key: 'name', ellipsis: { tooltip: true } },
  {
    title: '所属食堂',
    key: 'canteenId',
    ellipsis: { tooltip: true },
    render(row) {
      const c = canteenList.value.find(c => c.id === row.canteenId)
      return h(NTag, { size: 'small', round: true }, { default: () => c?.name || '未知' })
    },
  },
  {
    title: '管理员',
    key: 'adminName',
    width: 120,
    align: 'center',
    render(row) {
      return row.adminName
        ? h(NTag, { type: 'info', size: 'small', round: true }, { default: () => row.adminName })
        : h(NText, { depth: '3' }, { default: () => '未分配' })
    },
  },
  {
    title: '状态',
    key: 'status',
    width: 100,
    align: 'center',
    render(row) {
      return h(NTag, { type: row.status === 1 ? 'success' : 'default', size: 'small', round: true }, {
        default: () => row.status === 1 ? '营业中' : '歇业',
      })
    },
  },
]

onMounted(async () => {
  await fetchCanteens()
  await fetchWindows()
})
</script>

<template>
  <div class="layout-root">
    <div class="layout-header">
      <div>
        <h1 style="margin:0;">窗口管理</h1>
        <NText depth="2">管理各食堂下的窗口及管理员分配 — 点击窗口名称进入编辑</NText>
      </div>
      <NButton v-if="!selectedId" type="primary" size="large" round @click="addWindow">
        <template #icon><NIcon :component="AddOutline" /></template>新增窗口
      </NButton>
    </div>

    <!-- ===== Table View ===== -->
    <template v-if="!selectedId">
      <!-- Filter -->
      <div class="filter-bar" v-if="canteenOptions.length > 1">
        <NSelect v-model:value="canteenFilter" :options="canteenOptions" size="large" style="max-width:280px;" />
      </div>

      <!-- Loading -->
      <NCard v-if="loading" style="border-radius:var(--radius-lg);margin-top:var(--space-md);">
        <NSkeleton v-for="i in 4" :key="i" style="margin-bottom:12px;" height="48px" />
      </NCard>

      <!-- Empty -->
      <NEmpty v-else-if="!filteredList.length" description="暂无窗口，请先添加" style="margin-top:80px;" />

      <!-- Table -->
      <NDataTable
        v-else
        :columns="columns"
        :data="filteredList"
        :row-props="(row) => ({ style: 'cursor:pointer;', onClick: () => selectWindow(row) })"
        :bordered="true"
        :single-line="false"
        :striped="true"
        size="large"
        :pagination="{ pageSize: 20 }"
        style="border-radius:var(--radius-lg);overflow:hidden;margin-top:var(--space-md);"
      />
    </template>

    <!-- ===== Detail View ===== -->
    <template v-else-if="selected">
      <NCard class="detail-card" :bordered="true" style="max-width:1100px;margin:0 auto;width:100%;">
        <!-- Back -->
        <div class="detail-section" style="display:flex;align-items:center;gap:12px;margin-bottom:24px;">
          <NButton text size="large" @click="backToList">
            <template #icon><NIcon :component="ArrowBackOutline" size="22" /></template>
          </NButton>
          <div>
            <NText strong style="font-size:1.2rem;">{{ selected.name }}</NText>
            <NText depth="3" style="display:block;font-size:0.85rem;">窗口详情编辑</NText>
          </div>
        </div>

        <!-- Image -->
        <div class="detail-section">
          <NText depth="3" class="section-label">窗口图片</NText>
          <UploadImage :current-image="selected.image" :on-uploaded="onImageUploaded" @show-url-input="showUrlInput = true" />
          <NInput v-if="showUrlInput" v-model:value="selected.image" placeholder="粘贴图片链接 URL" size="small" clearable style="margin-top:8px;" @keyup.enter="showUrlInput = false" />
        </div>

        <!-- Name -->
        <div class="detail-section">
          <NText depth="3" class="section-label">窗口名称</NText>
          <NInput v-model:value="selected.name" size="large" placeholder="窗口名称" />
        </div>

        <!-- Canteen + Admin -->
        <div class="detail-section">
          <NText depth="3" class="section-label">所属食堂</NText>
          <NSelect v-model:value="selected.canteenId" :options="canteenOptions.slice(1)" size="large" />
        </div>

        <div class="detail-section">
          <NText depth="3" class="section-label">管理员</NText>
          <div style="display:flex;align-items:center;gap:12px;">
            <NInput v-model:value="selected.adminName" size="large" placeholder="管理员姓名" style="max-width:200px;" />
            <NTag v-if="!selected.adminName" type="warning" size="small" round>未分配</NTag>
            <NTag v-else type="success" size="small" round>已分配</NTag>
          </div>
        </div>

        <!-- Description -->
        <div class="detail-section">
          <NText depth="3" class="section-label">描述</NText>
          <NInput v-model:value="selected.description" type="textarea" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="窗口描述" />
        </div>

        <!-- Status -->
        <div class="detail-section">
          <NText depth="3" class="section-label">营业状态</NText>
          <div style="display:flex;align-items:center;gap:12px;">
            <NTag :type="selected.status === 1 ? 'success' : 'default'" size="medium" round>
              {{ selected.status === 1 ? '营业中' : '歇业' }}
            </NTag>
            <NButton size="small" round @click="toggleStatus">
              {{ selected.status === 1 ? '设为歇业' : '设为营业' }}
            </NButton>
          </div>
        </div>

        <!-- Actions -->
        <div class="detail-section" style="padding-top:8px;border-top:1px solid var(--color-border-light);margin-top:8px;">
          <div style="display:flex;gap:12px;justify-content:center;">
            <NButton type="primary" size="large" round style="width:200px;" @click="saveWindow">
              保存修改
            </NButton>
            <NPopconfirm @positive-click="removeWindow">
              <template #trigger>
                <NButton size="large" round type="error" ghost>
                  <template #icon><NIcon :component="TrashOutline" /></template>删除
                </NButton>
              </template>
              确定删除「{{ selected.name }}」？
            </NPopconfirm>
          </div>
        </div>
      </NCard>
    </template>
  </div>
</template>

<style scoped>
.layout-root {
  padding: var(--space-lg);
  max-width: 1300px;
  margin: 0 auto;
  width: 100%;
  min-height: calc(100vh - 100px);
  display: flex;
  flex-direction: column;
}
.layout-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--space-md);
  flex-shrink: 0;
}
.filter-bar {
  margin-bottom: var(--space-sm);
}

/* ===== Detail Card ===== */
.detail-card {
  border-radius: var(--radius-lg) !important;
  padding: 20px 32px !important;
}
.detail-section {
  margin-bottom: 20px;
}
.section-label {
  display: block;
  font-size: 0.78rem;
  margin-bottom: 6px;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}
</style>
