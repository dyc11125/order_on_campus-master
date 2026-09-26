<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { dishApi } from '@/api/dish'
import { windowApi } from '@/api/window'
import { useUserStore } from '@/store/user'
import {
  NButton, NIcon, NTag, NInput, NSelect, NInputNumber,
  NPopconfirm, NCard, NModal, NSwitch, NPagination, useMessage, NText, NEmpty, NSkeleton
} from 'naive-ui'
import { AddOutline, TrashOutline, ArrowBackOutline, RefreshOutline, FastFoodOutline } from '@vicons/ionicons5'
import UploadImage from '@/components/UploadImage.vue'

const msg = useMessage()
const user = useUserStore()

// ========== 列表数据 ==========
const dishes = ref([])
const selectedId = ref(null)
const showUrlInput = ref(false)
const loading = ref(false)
const initLoading = ref(true)  // 首次加载才显示骨架屏
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(10)

// ========== 筛选 ==========
const categoryFilter = ref('all')   // 'all' = 全部
const statusFilter = ref(null)      // null = 全部
const windowFilter = ref('all')     // 'all' = 全部窗口

// ========== 统计（独立API） ==========
const stats = ref({ total: 0, online: 0, lowStock: 0, soldOut: 0 })

// ========== 新增菜品弹窗 ==========
const showAddModal = ref(false)
const addSubmitting = ref(false)
const adminWindows = ref([])
const addForm = reactive({
  windowId: null,
  name: '',
  price: null,
  category: 'main',
  stock: 0,
  status: 1,
  description: '',
  image: '',
})

const windowOptions = computed(() =>
  adminWindows.value.map(w => ({ label: w.name, value: w.id }))
)

const categoryOptions = [
  { label: '全部', value: 'all' },
  { label: '主食', value: 'main' },
  { label: '小吃', value: 'snack' },
  { label: '饮料', value: 'drink' },
]
const statusOptions = [
  { label: '全部', value: null },
  { label: '上架', value: 1 },
  { label: '下架', value: 0 },
]
const catLabel = { main: '主食', snack: '小吃', drink: '饮料' }
const catIcon = { main: FastFoodOutline, snack: FastFoodOutline, drink: FastFoodOutline }

async function fetchAdminWindows() {
  try {
    const res = await windowApi.getMyWindows()
    if (res.data && res.data.length) { adminWindows.value = res.data; return }
  } catch (e) { console.warn('[DishManage] GET /windows/my 失败', e) }
  if (user.managedWindows?.length) { adminWindows.value = user.managedWindows; return }
  const cid = user.managedCanteenId
  if (cid) {
    try {
      const res = await windowApi.getByCanteen(cid)
      if (res.data && res.data.length) { adminWindows.value = res.data.map(w => ({ id: w.id, name: w.name })); return }
    } catch {}
  }
  try { const cached = JSON.parse(localStorage.getItem('managedWindows') || '[]'); if (cached.length) adminWindows.value = cached } catch {}
}

// ========== 拉取菜品列表（分页 + 筛选） ==========
async function fetchDishes() {
  const cid = user.managedCanteenId || (() => { try { return JSON.parse(localStorage.getItem('managedCanteenId') || 'null') } catch { return null } })()
  if (!cid && windowFilter.value === 'all') { loading.value = false; return }
  // 仅首次加载显示骨架屏，切换筛选时静默刷新
  if (initLoading.value) loading.value = true
  try {
    const params = {
      currentPage: currentPage.value,
      pageSize: pageSize.value,
    }
    // 窗口筛选：选了具体窗口就传 windowId，否则传 canteenId
    if (windowFilter.value !== 'all') {
      params.windowId = windowFilter.value
    } else {
      params.canteenId = cid
    }
    if (statusFilter.value !== null) params.status = statusFilter.value
    if (categoryFilter.value !== 'all') params.category = categoryFilter.value
    const res = await dishApi.list(params)
    const pageData = res.data || {}
    const records = pageData.records || []
    // 附上窗口名
    const winMap = new Map(adminWindows.value.map(w => [w.id, w.name]))
    dishes.value = records.map(d => ({ ...d, _windowName: winMap.get(d.windowId) || '' }))
    total.value = pageData.total || 0
  } catch { dishes.value = []; total.value = 0 }
  finally {
    loading.value = false
    initLoading.value = false
  }
}

// ========== 拉取统计（独立API，不分页） ==========
async function fetchStats() {
  const cid = user.managedCanteenId || (() => { try { return JSON.parse(localStorage.getItem('managedCanteenId') || 'null') } catch { return null } })()
  if (!cid) return
  try {
    const res = await dishApi.getStats({ canteenId: cid })
    stats.value = res.data || { total: 0, online: 0, lowStock: 0, soldOut: 0 }
  } catch {}
}

// 筛选条件变化时重置到第1页并重新拉取
watch([statusFilter, categoryFilter, windowFilter], () => { currentPage.value = 1; fetchDishes() })
watch(pageSize, () => { currentPage.value = 1; fetchDishes() })

async function initPage() {
  await fetchAdminWindows()
  await Promise.all([fetchDishes(), fetchStats()])
}
function refresh() { initPage() }
onMounted(initPage)

function selectDish(row) { selectedId.value = row.id; showUrlInput.value = false }
function backToList() { selectedId.value = null }

// ========== 新增菜品 ==========
function openAddModal() {
  addForm.windowId = windowOptions.value[0]?.value || null
  addForm.name = ''; addForm.price = null; addForm.category = 'main'
  addForm.stock = 0; addForm.status = 1; addForm.description = ''; addForm.image = ''
  showAddModal.value = true
}
function onAddImageUploaded(result) { addForm.image = result.url || '' }

async function submitAddDish() {
  if (!addForm.windowId) { msg.warning('请选择窗口'); return }
  if (!addForm.name.trim()) { msg.warning('请输入菜品名称'); return }
  if (addForm.price === null || addForm.price < 0) { msg.warning('请输入有效价格'); return }
  addSubmitting.value = true
  try {
    await dishApi.create({
      windowId: addForm.windowId, name: addForm.name.trim(), price: addForm.price,
      category: addForm.category, stock: addForm.stock, status: addForm.status,
      description: addForm.description, image: addForm.image,
    })
    msg.success('添加成功')
    showAddModal.value = false
    fetchDishes(); fetchStats()
  } catch { msg.error('添加失败') }
  finally { addSubmitting.value = false }
}

function addDish() {
  if (!windowOptions.value.length) { msg.warning('未找到管理窗口'); return }
  openAddModal()
}

async function removeDish() {
  try {
    await dishApi.remove(selectedId.value)
    dishes.value = dishes.value.filter(d => d.id !== selectedId.value)
    selectedId.value = null
    fetchStats()
  } catch { msg.error('删除失败') }
}

async function toggleStatus() {
  const d = selected.value; if (!d) return
  const newStatus = d.status === 1 ? 0 : 1
  try { await dishApi.update(d.id, { status: newStatus }); d.status = newStatus; fetchStats() }
  catch { msg.error('操作失败') }
}

async function saveDish() {
  const d = selected.value; if (!d) return
  try {
    await dishApi.update(d.id, { name: d.name, price: d.price, category: d.category, stock: d.stock, description: d.description, image: d.image })
    backToList()
  } catch { msg.error('保存失败') }
}

function onImageUploaded(result) { if (selected.value) selected.value.image = result.url; showUrlInput.value = false }

const selected = computed(() => dishes.value.find(d => d.id === selectedId.value))
</script>

<template>
  <div class="admin-page">
    <div class="page-header">
      <div>
        <h1 class="page-title">菜品管理</h1>
        <NText depth="2">{{ user.managedCanteenName || '' }} · {{ stats.total }} 个菜品</NText>
      </div>
      <div style="display:flex;align-items:center;gap:8px;">
        <NButton v-if="!selectedId" circle @click="refresh"><template #icon><NIcon :component="RefreshOutline" /></template></NButton>
        <NButton v-if="!selectedId" type="primary" size="large" round @click="addDish">
          <template #icon><NIcon :component="AddOutline" /></template>新增菜品
        </NButton>
      </div>
    </div>

    <!-- List View -->
    <template v-if="!selectedId">
      <!-- Stats -->
      <div class="stats-row">
        <div class="stat-card"><div class="stat-value">{{ stats.total }}</div><div class="stat-label">全部</div></div>
        <div class="stat-card"><div class="stat-value" style="color:var(--color-success)">{{ stats.online }}</div><div class="stat-label">上架</div></div>
        <div class="stat-card"><div class="stat-value" style="color:var(--color-warning)">{{ stats.lowStock }}</div><div class="stat-label">库存紧张</div></div>
        <div class="stat-card"><div class="stat-value" style="color:var(--color-error)">{{ stats.soldOut }}</div><div class="stat-label">售罄</div></div>
      </div>

      <!-- Filters -->
      <div style="margin-bottom:16px;display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
        <NButton :type="windowFilter==='all'?'primary':'default'" round size="small" @click="windowFilter='all'">全部窗口</NButton>
        <NButton v-for="w in adminWindows" :key="w.id" :type="windowFilter===w.id?'primary':'default'" round size="small" @click="windowFilter=w.id">{{ w.name }}</NButton>
        <div style="width:1px;background:var(--color-border-light);margin:0 8px;" />
        <NButton :type="categoryFilter==='all'?'primary':'default'" round size="small" @click="categoryFilter='all'">全部</NButton>
        <NButton v-for="c in categoryOptions.slice(1)" :key="c.value" :type="categoryFilter===c.value?'primary':'default'" round size="small" @click="categoryFilter=c.value">{{ c.label }}</NButton>
        <div style="width:1px;background:var(--color-border-light);margin:0 8px;" />
        <div style="display:flex;align-items:center;gap:6px;">
          <NText depth="3" style="font-size:0.8rem;">状态</NText>
          <NSelect v-model:value="statusFilter" :options="statusOptions" size="small" style="width:120px;" />
        </div>
      </div>

      <!-- Dish Cards -->
      <NSkeleton v-if="loading" v-for="i in 4" :key="i" height="64px" style="margin-bottom:8px;border-radius:var(--radius-md);" />
      <NEmpty v-else-if="!dishes.length" description="暂无菜品" />
      <div v-else class="dish-list">
        <NCard v-for="d in dishes" :key="d.id" hoverable class="dish-card" @click="selectDish(d)">
          <div class="dish-row">
            <NIcon size="28" :component="catIcon[d.category] || FastFoodOutline" color="var(--color-primary)" />
            <div class="dish-img" v-if="d.image" :style="{ backgroundImage: 'url('+d.image+')' }"></div>
            <div style="flex:1;min-width:0;">
              <div style="display:flex;align-items:center;gap:8px;">
                <NText strong>{{ d.name }}</NText>
                <NTag size="tiny" round>{{ catLabel[d.category] }}</NTag>
                <NTag v-if="d.stock <= 0" type="error" size="tiny" round>售罄</NTag>
                <NTag v-else-if="d.stock < 10" type="warning" size="tiny" round>库存{{ d.stock }}</NTag>
              </div>
              <NText depth="3" style="font-size:0.78rem;" v-if="d._windowName">{{ d._windowName }}</NText>
            </div>
            <div style="text-align:right;">
              <NText style="font-family:var(--font-display);font-size:1.2rem;color:var(--color-primary);">¥{{ d.price }}</NText>
              <NText depth="3" style="display:block;font-size:0.75rem;">已售 {{ d.sales }}</NText>
            </div>
            <NTag :type="d.status===1?'success':'default'" size="small" round>{{ d.status===1?'上架':'下架' }}</NTag>
          </div>
        </NCard>
      </div>

      <!-- Pagination -->
      <div style="margin-top:20px;display:flex;justify-content:center;" v-if="total > 0">
        <NPagination
          v-model:page="currentPage"
          v-model:page-size="pageSize"
          :item-count="total"
          :page-sizes="[10, 20, 50]"
          show-size-picker
          show-quick-jumper
          @update:page="fetchDishes"
        />
      </div>
    </template>

    <!-- Detail View -->
    <template v-else-if="selected">
      <NButton text size="large" @click="backToList" style="margin-bottom:30px;">
        <template #icon><NIcon :component="ArrowBackOutline" /></template>返回列表
      </NButton>

      <NCard class="detail-card">
        <div class="detail-top">
          <NIcon size="40" :component="catIcon[selected.category] || FastFoodOutline" color="var(--color-primary)" />
          <div style="flex:1;">
            <NText strong style="font-size:1.3rem;">{{ selected.name }}</NText>
            <NText depth="3" style="display:block;font-size:0.85rem;">{{ selected._windowName }} · {{ catLabel[selected.category] }}</NText>
          </div>
          <NTag :type="selected.status===1?'success':'default'" size="medium" round>{{ selected.status===1?'上架':'下架' }}</NTag>
        </div>

        <div class="form-grid">
          <div class="form-item">
            <label>菜品图片</label>
            <UploadImage :current-image="selected.image" :on-uploaded="onImageUploaded" @show-url-input="showUrlInput = true" />
            <NInput v-if="showUrlInput" v-model:value="selected.image" placeholder="粘贴图片链接" size="small" clearable style="margin-top:6px;" @keyup.enter="showUrlInput = false" />
          </div>
          <div class="form-item">
            <label>名称</label>
            <NInput v-model:value="selected.name" size="large" />
          </div>
        </div>

        <div class="form-grid cols-3">
          <div class="form-item">
            <label>价格</label>
            <NInputNumber v-model:value="selected.price" size="large" :min="0" :step="0.5"><template #prefix>¥</template></NInputNumber>
          </div>
          <div class="form-item">
            <label>分类</label>
            <NSelect v-model:value="selected.category" :options="categoryOptions.slice(1)" size="large" />
          </div>
          <div class="form-item">
            <label>库存</label>
            <NInputNumber v-model:value="selected.stock" size="large" :min="0" />
          </div>
        </div>

        <div class="form-item">
          <label>描述</label>
          <NInput v-model:value="selected.description" type="textarea" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="菜品描述" />
        </div>

        <div class="form-item">
          <label>状态</label>
          <NButton size="small" round @click="toggleStatus">{{ selected.status===1?'设为下架':'设为上架' }}</NButton>
          <NText depth="3" style="margin-left:8px;">已售 {{ selected.sales }} 份</NText>
        </div>

        <div class="actions">
          <NButton type="primary" size="large" round style="min-width:160px;" @click="saveDish">保存修改</NButton>
          <NPopconfirm @positive-click="removeDish">
            <template #trigger>
              <NButton size="large" round type="error" ghost><template #icon><NIcon :component="TrashOutline" /></template>删除</NButton>
            </template>
            确定删除「{{ selected.name }}」？
          </NPopconfirm>
        </div>
      </NCard>
    </template>
    <!-- 新增菜品弹窗（放在主 div 内，确保单根节点） -->
    <NModal v-model:show="showAddModal" preset="card" title="新增菜品" style="max-width:600px;" :mask-closable="false">
      <div class="add-form">
        <div class="form-item">
          <label>菜品图片</label>
          <UploadImage :current-image="addForm.image" :on-uploaded="onAddImageUploaded" />
        </div>
        <div class="form-item">
          <label>所属窗口</label>
          <NSelect v-model:value="addForm.windowId" :options="windowOptions" placeholder="选择窗口" size="large" />
        </div>
        <div class="form-grid">
          <div class="form-item">
            <label>菜品名称</label>
            <NInput v-model:value="addForm.name" placeholder="例如：红烧牛肉面" size="large" />
          </div>
          <div class="form-item">
            <label>价格</label>
            <NInputNumber v-model:value="addForm.price" size="large" :min="0" :step="0.5" placeholder="0.00">
              <template #prefix>¥</template>
            </NInputNumber>
          </div>
        </div>
        <div class="form-grid cols-3">
          <div class="form-item">
            <label>分类</label>
            <NSelect v-model:value="addForm.category" :options="categoryOptions.slice(1)" size="large" />
          </div>
          <div class="form-item">
            <label>库存</label>
            <NInputNumber v-model:value="addForm.stock" size="large" :min="0" placeholder="0" />
          </div>
          <div class="form-item">
            <label>状态</label>
            <div style="display:flex;align-items:center;gap:8px;height:34px;">
              <NSwitch v-model:value="addForm.status" :checked-value="1" :unchecked-value="0" />
              <NText :type="addForm.status === 1 ? 'success' : 'default'">{{ addForm.status === 1 ? '上架' : '下架' }}</NText>
            </div>
          </div>
        </div>
        <div class="form-item">
          <label>描述</label>
          <NInput v-model:value="addForm.description" type="textarea" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="菜品描述（选填）" />
        </div>
      </div>
      <template #footer>
        <div style="display:flex;justify-content:flex-end;gap:12px;">
          <NButton round size="large" @click="showAddModal = false" :disabled="addSubmitting">取消</NButton>
          <NButton type="primary" round size="large" @click="submitAddDish" :loading="addSubmitting">确认添加</NButton>
        </div>
      </template>
    </NModal>
  </div>
</template>

<style scoped>
.admin-page { padding: var(--space-lg); max-width: 1200px; margin: 0 auto; width: 100%; }
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20px; flex-wrap: wrap; gap: 12px; }
.page-title { font-family: var(--font-display); font-size: 1.6rem; margin: 0; }

.stats-row { display: flex; gap: 8px; margin-bottom: 16px; }
.stat-card { flex: 1; background: var(--color-surface); border-radius: var(--radius-md); padding: 12px; text-align: center; border: 1px solid var(--color-border-light); }
.stat-value { font-family: var(--font-display); font-size: 1.3rem; font-weight: 700; }
.stat-label { font-size: 0.75rem; color: var(--color-text-soft); margin-top: 2px; }

.dish-list { display: flex; flex-direction: column; gap: 6px; }
.dish-card { border-radius: var(--radius-md) !important; cursor: pointer; transition: all .15s; }
.dish-card:hover { transform: translateX(3px); border-color: var(--color-primary) !important; }
.dish-row { display: flex; align-items: center; gap: 12px; }
.dish-icon { font-size: 2rem; width: 44px; text-align: center; flex-shrink: 0; }
.dish-icon.large { font-size: 2.8rem; width: 56px; }
.dish-img { width: 44px; height: 44px; border-radius: var(--radius-sm); background-size: cover; background-position: center; flex-shrink: 0; }

.detail-card { border-radius: var(--radius-lg) !important; padding: 8px; }
.detail-top { display: flex; align-items: center; gap: 14px; margin-bottom: 20px; }
.form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 16px; }
.form-grid.cols-3 { grid-template-columns: 1fr 1fr 1fr; }
.form-item { }
.form-item label { display: block; font-size: 0.75rem; color: var(--color-text-soft); text-transform: uppercase; letter-spacing: .5px; margin-bottom: 4px; }
.actions { display: flex; gap: 12px; justify-content: center; margin-top: 20px; padding-top: 16px; border-top: 1px solid var(--color-border-light); }

.add-form { padding: 4px 0; }
.add-form .form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 16px; }
.add-form .form-grid.cols-3 { grid-template-columns: 1fr 1fr 1fr; }
.add-form .form-item { margin-bottom: 16px; }
.add-form .form-item label { display: block; font-size: 0.75rem; color: var(--color-text-soft); text-transform: uppercase; letter-spacing: .5px; margin-bottom: 4px; }
</style>
