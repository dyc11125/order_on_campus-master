<script setup>
import { ref, computed, onMounted, h } from 'vue'
import { NButton, NIcon, NTag, NInput, NPopconfirm, NCard, useMessage, NText, NInputNumber, NEmpty, NDataTable, NSpace, NSkeleton, NSelect } from 'naive-ui'
import { AddOutline, TrashOutline, ArrowBackOutline, PersonOutline } from '@vicons/ionicons5'
import UploadImage from '@/components/UploadImage.vue'
import { canteenApi, userApi } from '@/api/canteen'

const msg = useMessage()
const canteens = ref([])
const loading = ref(false)
const selectedId = ref(null)
const showUrlInput = ref(false)
const adminList = ref([])
const assigningAdmin = ref(false)

const selected = computed(() => canteens.value.find(c => c.id === selectedId.value))

async function fetchCanteens() {
  loading.value = true
  try {
    const res = await canteenApi.list({})
    const records = res.data?.records || res.data || []
    canteens.value = Array.isArray(records) ? records : []
  } catch (e) {
    msg.error(e.message)
  } finally {
    loading.value = false
  }
}

/** 编辑字段 */
function updateField(key, val) {
  const c = selected.value
  if (c) c[key] = val
}

/** 新增后跳转到详情 */
async function addCanteen() {
  try {
    const res = await canteenApi.create({
      name: '新食堂',
      description: '',
      address: '',
      status: 1,
      sortOrder: canteens.value.length + 1,
    })
    // msg.success('已添加新食堂')
    await fetchCanteens()
    // 选中新建的食堂跳转到详情
    const newId = res.data?.id || (res.data && typeof res.data === 'object' ? res.data.id : null)
    if (newId) {
      selectedId.value = newId
    } else {
      // 若后端返回没带 id，从列表取最后一个
      const last = canteens.value[canteens.value.length - 1]
      if (last) selectedId.value = last.id
    }
  } catch (e) {
    msg.error(e.message)
  }
}

/** 选中食堂进入详情 */
async function selectCanteen(row) {
  selectedId.value = row.id
  showUrlInput.value = false
  // 加载管理员列表
  try {
    const res = await userApi.list({ role: 'canteen_admin' })
    adminList.value = res.data?.records || res.data || []
  } catch { adminList.value = [] }
}

/** 分配管理员 */
async function assignAdmin(adminId) {
  if (!selectedId.value || !adminId) return
  assigningAdmin.value = true
  try {
    await canteenApi.assignAdmin(selectedId.value, adminId)
    selected.value.adminId = adminId
    msg.success('分配成功')
  } catch { msg.error('分配失败') }
  finally { assigningAdmin.value = false }
}

/** 返回列表 */
function backToList() {
  selectedId.value = null
}

/** 删除 */
async function removeCanteen() {
  if (!selected.value) return
  try {
    await canteenApi.remove(selectedId.value)
    // msg.success('已删除')
    selectedId.value = null
    await fetchCanteens()
  } catch (e) {
    msg.error(e.message)
  }
}

/** 切换状态 */
async function toggleStatus() {
  const c = selected.value
  if (!c) return
  const newStatus = c.status === 1 ? 0 : 1
  try {
    await canteenApi.update(c.id, { status: newStatus })
    c.status = newStatus
    // msg.success(newStatus === 1 ? '已开业' : '已歇业')
  } catch (e) {
    msg.error(e.message)
  }
}

/** 保存修改 */
async function saveCanteen() {
  const c = selected.value
  if (!c) return
  try {
    await canteenApi.update(c.id, {
      name: c.name,
      description: c.description,
      address: c.address,
      status: c.status,
      sortOrder: c.sortOrder,
      image: c.image || '',
    })
    backToList()
  } catch (e) {
    msg.error(e.message)
  }
}

function onImageUploaded(result) {
  updateField('image', result.url)
  showUrlInput.value = false
}

const columns = [
  { title: '排序', key: 'sortOrder', width: 70, align: 'center' },
  {
    title: '食堂名称',
    key: 'name',
    ellipsis: { tooltip: true },
  },
  { title: '地址', key: 'address', ellipsis: { tooltip: true } },
  {
    title: '窗口数',
    key: 'windowCount',
    width: 90,
    align: 'center',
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

onMounted(fetchCanteens)
</script>

<template>
  <div class="layout-root">
    <div class="layout-header">
      <div>
        <h1 style="margin:0;">食堂管理</h1>
        <NText depth="2">管理校园内所有食堂 — 点击食堂名称进入编辑</NText>
      </div>
      <NButton v-if="!selectedId" type="primary" size="large" round @click="addCanteen">
        <template #icon><NIcon :component="AddOutline" /></template>新增食堂
      </NButton>
    </div>

    <!-- ===== Table View (no canteen selected) ===== -->
    <template v-if="!selectedId">
      <!-- Loading -->
      <NCard v-if="loading" style="border-radius:var(--radius-lg);">
        <NSkeleton v-for="i in 4" :key="i" style="margin-bottom:12px;" height="48px" />
      </NCard>

      <!-- Empty -->
      <NEmpty v-else-if="!canteens.length" description="暂无食堂，请先添加" style="margin-top:80px;" />

      <!-- Table -->
      <NDataTable
        v-else
        :columns="columns"
        :data="canteens"
        :row-props="(row) => ({ style: 'cursor:pointer;', onClick: () => selectCanteen(row) })"
        :bordered="true"
        :single-line="false"
        :striped="true"
        size="large"
        :pagination="{ pageSize: 20 }"
        style="border-radius:var(--radius-lg);overflow:hidden;"
      />
    </template>

    <!-- ===== Detail View (canteen selected) ===== -->
    <template v-else-if="selected">
      <NCard class="detail-card" :bordered="true" style="max-width:1100px;margin:0 auto;width:100%;">
        <!-- Back Button -->
        <div class="detail-section" style="display:flex;align-items:center;gap:12px;margin-bottom:24px;">
          <NButton text size="large" @click="backToList">
            <template #icon><NIcon :component="ArrowBackOutline" size="22" /></template>
          </NButton>
          <div>
            <NText strong style="font-size:1.2rem;">{{ selected.name }}</NText>
            <NText depth="3" style="display:block;font-size:0.85rem;">食堂详情编辑</NText>
          </div>
        </div>

        <!-- Image -->
        <div class="detail-section">
          <NText depth="3" class="section-label">食堂图片</NText>
          <UploadImage :current-image="selected.image" :on-uploaded="onImageUploaded" @show-url-input="showUrlInput = true" />
          <NInput v-if="showUrlInput" v-model:value="selected.image" placeholder="粘贴图片链接 URL" size="small" clearable style="margin-top:8px;" @keyup.enter="showUrlInput = false" />
        </div>

        <!-- Basic Info -->
        <div class="detail-section">
          <div class="form-row">
            <div class="form-group">
              <NText depth="3" class="section-label">食堂名称</NText>
              <NInput v-model:value="selected.name" size="large" placeholder="食堂名称" />
            </div>
            <div class="form-group" style="max-width:120px;">
              <NText depth="3" class="section-label">排序</NText>
              <NInputNumber v-model:value="selected.sortOrder" size="large" :min="1" style="width:100%;" />
            </div>
          </div>
        </div>

        <!-- Address -->
        <div class="detail-section">
          <NText depth="3" class="section-label">位置 / 地址</NText>
          <NInput v-model:value="selected.address" size="large" placeholder="如：A区1楼" />
        </div>

        <!-- Description -->
        <div class="detail-section">
          <NText depth="3" class="section-label">描述</NText>
          <NInput v-model:value="selected.description" type="textarea" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="食堂简介" />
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

        <!-- Admin Assignment -->
        <div class="detail-section">
          <NText depth="3" class="section-label">食堂管理员</NText>
          <div v-if="adminList.length === 0" style="color:var(--color-text-soft);font-size:0.9rem;">暂无可分配的管理员</div>
          <div v-else style="display:flex;align-items:center;gap:12px;">
            <NSelect v-model:value="selected.adminId" :options="adminList.map(a=>({label:a.realName||a.username,value:a.id}))" placeholder="选择管理员" style="width:240px;" clearable @update:value="assignAdmin" />
            <NButton size="small" round :loading="assigningAdmin" @click="assignAdmin(selected.adminId)">分配</NButton>
          </div>
          <NText v-if="selected.adminId" depth="3" style="margin-top:4px;font-size:0.8rem;">
            当前管理员ID: {{ selected.adminId }}
          </NText>
        </div>

        <!-- Actions -->
        <div class="detail-section" style="padding-top:8px;border-top:1px solid var(--color-border-light);margin-top:8px;">
          <div style="display:flex;gap:12px;justify-content:center;">
            <NButton type="primary" size="large" round style="width:200px;" @click="saveCanteen">
              保存修改
            </NButton>
            <NPopconfirm @positive-click="removeCanteen">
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
.form-row {
  display: flex;
  gap: 12px;
}
.form-group {
  flex: 1;
  display: flex;
  flex-direction: column;
}
</style>
