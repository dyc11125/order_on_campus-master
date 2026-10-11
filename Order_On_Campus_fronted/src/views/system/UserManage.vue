<script setup>
import { ref, computed, onMounted, watch, h } from 'vue'
import { NButton, NIcon, NTag, NInput, NSelect, NCard, useMessage, NText, NEmpty, NPopconfirm, NDataTable, NSkeleton } from 'naive-ui'
import { AddOutline, TrashOutline, ArrowBackOutline } from '@vicons/ionicons5'
import { authApi } from '@/api/auth'
import { canteenApi } from '@/api/canteen'

const msg = useMessage()
const users = ref([])
const loading = ref(false)
const selectedId = ref(null)
const roleFilter = ref('student')
const canteenList = ref([])

const roleOptions = [
  { label: '普通用户', value: 'student' },
  { label: '食堂管理员', value: 'canteen_admin' },
  { label: '系统管理员', value: 'system_admin' },
]
const roleText = { student: '普通用户', canteen_admin: '食堂管理员', system_admin: '系统管理员' }

const selected = computed(() => users.value.find(u => u.id === selectedId.value))

async function fetchUsers(role) {
  loading.value = true
  try {
    const params = { size: 999 }
    if (role) params.role = role
    const res = await authApi.listUsers(params)
    const records = res.data?.records || res.data || []
    users.value = Array.isArray(records) ? records : []
  } catch (e) {
    msg.error(e.message)
  } finally {
    loading.value = false
  }
}

watch(roleFilter, (val) => {
  fetchUsers(val)
})

async function selectUser(row) {
  selectedId.value = row.id
  // 加载食堂列表供分配
  try {
    const res = await canteenApi.all()
    canteenList.value = res.data || []
  } catch { canteenList.value = [] }
}

async function changeCanteen(canteenId) {
  if (!selectedId.value) return
  try {
    await canteenApi.assignAdmin(canteenId, selectedId.value)
    selected.value.canteenId = canteenId
    selected.value.canteenName = canteenList.value.find(c => c.id === canteenId)?.name || ''
    msg.success('已更新负责食堂')
    // 刷新用户列表
    await fetchUsers(roleFilter.value)
  } catch { msg.error('更新失败') }
}

function backToList() {
  selectedId.value = null
}

function addUser() {
  msg.info('请前往登录页注册新账号')
}

function removeUser() {
  msg.info('功能开发中')
}

async function toggleUserStatus() {
  const u = selected.value
  if (!u) return
  const newStatus = u.status === 1 ? 0 : 1
  try {
    await authApi.updateStatus(u.id, newStatus)
    u.status = newStatus
    msg.success(newStatus === 1 ? '已启用账号' : '已禁用账号并强制下线')
    await fetchUsers(roleFilter.value)
  } catch (e) {
    msg.error(e.message)
  }
}

/** 踢人下线：强制退出登录并禁用账号（会话在 Redis，即时全局生效且无法重新登录） */
async function kickUser(row) {
  try {
    await authApi.kickout(row.id)
    row.status = 0
    if (selected.value && selected.value.id === row.id) selected.value.status = 0
    msg.success(`已强制「${row.realName || row.username}」下线并禁用账号`)
  } catch (e) {
    msg.error(e.message)
  }
}

async function saveUser() {
  const u = selected.value
  if (!u) return
  try {
    await authApi.updateUser(u.id, {
      userId: u.userId,
      username: u.username,
      realName: u.realName,
      phone: u.phone,
      email: u.email,
      role: u.role,
      status: u.status,
    })
    msg.success('已保存')
    backToList()
    await fetchUsers(roleFilter.value === 'all' ? null : roleFilter.value)
  } catch { msg.error('保存失败') }
}

const userRoleOptions = computed(() => roleOptions)

const columns = computed(() => {
  const cols = [
    { title: '姓名', key: 'realName', ellipsis: { tooltip: true },
      render(row) {
        return h('span', null, [
          h('span', { style: 'display:inline-block;width:28px;height:28px;line-height:28px;text-align:center;border-radius:50%;background:linear-gradient(135deg,var(--color-primary),var(--color-primary-hover));color:#fff;font-size:0.75rem;font-weight:700;margin-right:8px;' }, row.realName?.[0] || '?'),
          row.realName,
        ])
      },
    },
    { title: '学号/工号', key: 'userId', width: 130 },
    { title: '用户名', key: 'username', ellipsis: { tooltip: true }, width: 120 },
    { title: '角色', key: 'role', width: 120, align: 'center',
      render(row) {
        const typeMap = { student: 'success', canteen_admin: 'warning', system_admin: 'error' }
        return h(NTag, { type: typeMap[row.role] || 'default', size: 'small', round: true }, { default: () => roleText[row.role] || row.role })
      },
    },
  ]
  // 只有食堂管理员才显示"负责食堂"列
  if (roleFilter.value === 'canteen_admin' || roleFilter.value === 'all') {
    cols.push({
      title: '负责食堂', key: 'canteenName', width: 160, ellipsis: { tooltip: true },
      render(row) {
        return row.canteenName ? h(NTag, { type: 'info', size: 'small', round: true }, { default: () => row.canteenName })
                               : h(NText, { depth: '3' }, { default: () => '-' })
      },
    })
  }
  cols.push(
    { title: '手机号', key: 'phone', width: 130 },
    { title: '状态', key: 'status', width: 90, align: 'center',
      render(row) {
        return h(NTag, { type: row.status === 1 ? 'success' : 'error', size: 'small', round: true }, { default: () => row.status === 1 ? '正常' : '禁用' })
      },
    },
    { title: '操作', key: 'actions', width: 110, align: 'center',
      render(row) {
        // 已被踢（禁用）的账号显示置灰"已踢"，重新启用后恢复可踢
        if (row.status === 0) {
          return h(NButton, {
            size: 'small', round: true, disabled: true,
            onClick: (e) => e.stopPropagation(),
          }, { default: () => '已踢' })
        }
        return h(NPopconfirm, { onPositiveClick: () => kickUser(row) }, {
          trigger: () => h(NButton, {
            size: 'small', round: true, type: 'warning', tertiary: true,
            onClick: (e) => e.stopPropagation(),
          }, { default: () => '踢下线' }),
          default: () => `确定强制「${row.realName || row.username}」下线？其所有登录会话将立即失效且无法再登录`,
        })
      },
    },
  )
  return cols
})

onMounted(() => fetchUsers(roleFilter.value))
</script>

<template>
  <div class="layout-root">
    <div class="layout-header">
      <div>
        <h1 style="margin:0;">用户管理</h1>
        <NText depth="2">管理平台所有用户账号 — 点击用户名称进入编辑</NText>
      </div>
    </div>

    <!-- ===== Table View ===== -->
    <template v-if="!selectedId">
      <!-- Filter Tabs -->
      <div class="tabs-bar">
        <button v-for="o in roleOptions" :key="o.value" class="tab-btn" :class="{ active: roleFilter === o.value }" @click="roleFilter = o.value">
          {{ o.label }}
        </button>
      </div>

      <!-- Loading -->
      <NCard v-if="loading" style="border-radius:var(--radius-lg);margin-top:var(--space-md);">
        <NSkeleton v-for="i in 4" :key="i" style="margin-bottom:12px;" height="48px" />
      </NCard>

      <!-- Empty -->
      <NEmpty v-else-if="!users.length" description="暂无用户" style="margin-top:80px;" />

      <!-- Table -->
      <NDataTable
        v-else
        :columns="columns"
        :data="users"
        :row-props="(row) => ({ style: 'cursor:pointer;', onClick: () => selectUser(row) })"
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
            <NText strong style="font-size:1.2rem;">{{ selected.realName }}</NText>
            <NText depth="3" style="display:block;font-size:0.85rem;">用户详情编辑</NText>
          </div>
        </div>

        <!-- Avatar -->
        <div class="detail-section" style="text-align:center;">
          <div class="big-avatar">{{ selected.realName ? selected.realName[0] : '?' }}</div>
          <NText depth="3" class="section-label" style="margin-top:8px;">{{ selected.userId }}</NText>
        </div>

        <!-- RealName -->
        <div class="detail-section">
          <NText depth="3" class="section-label">真实姓名</NText>
          <NInput v-model:value="selected.realName" size="large" placeholder="姓名" />
        </div>

        <!-- StudentId + Username -->
        <div class="detail-section">
          <div class="form-row">
            <div class="form-group">
              <NText depth="3" class="section-label">学号/工号</NText>
              <NInput v-model:value="selected.userId" size="large" placeholder="学号" />
            </div>
            <div class="form-group">
              <NText depth="3" class="section-label">用户名</NText>
              <NInput v-model:value="selected.username" size="large" placeholder="用户名" />
            </div>
          </div>
        </div>

        <!-- Role + Canteen -->
        <div class="detail-section">
          <div class="form-row">
            <div class="form-group">
              <NText depth="3" class="section-label">角色</NText>
              <NSelect v-model:value="selected.role" :options="userRoleOptions" size="large" />
            </div>
            <div class="form-group" v-if="selected.role === 'canteen_admin'">
              <NText depth="3" class="section-label">负责食堂</NText>
              <NSelect v-model:value="selected.canteenId" :options="canteenList.map(c=>({label:c.name,value:c.id}))" placeholder="选择食堂" size="large" clearable @update:value="changeCanteen" />
            </div>
          </div>
        </div>

        <!-- Phone + Email -->
        <div class="detail-section">
          <div class="form-row">
            <div class="form-group">
              <NText depth="3" class="section-label">手机号</NText>
              <NInput v-model:value="selected.phone" size="large" placeholder="手机号" />
            </div>
            <div class="form-group">
              <NText depth="3" class="section-label">邮箱</NText>
              <NInput v-model:value="selected.email" size="large" placeholder="邮箱" />
            </div>
          </div>
        </div>

        <!-- Status -->
        <div class="detail-section">
          <NText depth="3" class="section-label">账号状态</NText>
          <div style="display:flex;align-items:center;gap:12px;">
            <NTag :type="selected.status === 1 ? 'success' : 'error'" size="medium" round>
              {{ selected.status === 1 ? '正常' : '已禁用' }}
            </NTag>
            <NButton size="small" round @click="toggleUserStatus">
              {{ selected.status === 1 ? '禁用账号' : '启用账号' }}
            </NButton>
            <NButton v-if="selected.status === 0" size="small" round disabled>已踢</NButton>
            <NPopconfirm v-else @positive-click="kickUser(selected)">
              <template #trigger>
                <NButton size="small" round type="warning" tertiary>踢下线</NButton>
              </template>
              确定强制「{{ selected.realName }}」下线？其所有登录会话将立即失效且无法再登录
            </NPopconfirm>
          </div>
        </div>

        <!-- Actions -->
        <div class="detail-section" style="padding-top:8px;border-top:1px solid var(--color-border-light);margin-top:8px;">
          <div style="display:flex;gap:12px;justify-content:center;">
            <NButton type="primary" size="large" round style="width:200px;" @click="saveUser">
              保存修改
            </NButton>
            <NPopconfirm @positive-click="removeUser">
              <template #trigger>
                <NButton size="large" round type="error" ghost>
                  <template #icon><NIcon :component="TrashOutline" /></template>删除
                </NButton>
              </template>
              确定删除「{{ selected.realName }}」？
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
/* Tabs */
.tabs-bar { display: flex; gap: 4px; margin-bottom: 16px; }
.tab-btn {
  display: flex; align-items: center; gap: 4px;
  padding: 10px 18px; border: 1px solid var(--color-border-light); border-radius: var(--radius-full);
  background: var(--color-surface); font-size: 0.88rem; font-weight: 500;
  color: var(--color-text-soft); cursor: pointer; transition: all .18s;
  font-family: inherit;
}
.tab-btn.active { background: var(--color-primary); color: #fff; border-color: var(--color-primary); font-weight: 600; }
.tab-btn:hover:not(.active) { border-color: var(--color-primary); }
.filter-bar { margin-bottom: var(--space-sm); }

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
.big-avatar {
  width: 80px; height: 80px; border-radius: 50%; margin: 0 auto;
  background: linear-gradient(135deg, var(--color-primary), var(--color-primary-hover));
  color: #fff; display: flex; align-items: center; justify-content: center;
  font-weight: 700; font-size: 2rem;
}
</style>
