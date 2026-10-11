<script setup>
import { ref, computed, onMounted, h } from 'vue'
import { NButton, NIcon, NTag, NInput, NInputNumber, NPopconfirm, NCard, NDataTable, NSpace, NModal, NSelect, NEmpty, NSkeleton, useMessage, NText } from 'naive-ui'
import { AddOutline, RefreshOutline, FlashOutline, BanOutline, CreateOutline, TrashOutline } from '@vicons/ionicons5'
import { seckillApi } from '@/api/seckill'
import { dishApi } from '@/api/dish'

const msg = useMessage()
const activities = ref([])
const loading = ref(false)
const dishes = ref([])
const showModal = ref(false)
const saving = ref(false)
const editId = ref(null)
/** 编辑进行中的活动：仅可改名称（后端同样只取 name） */
const editingStarted = ref(false)

const form = ref({ name: '', dishId: null, seckillPrice: null, seckillStock: null, startTime: '', endTime: '' })

async function fetchActivities() {
  loading.value = true
  try {
    const res = await seckillApi.list({ page: 1, size: 100 })
    activities.value = res.data?.records || []
  } catch (e) { msg.error(e.message) }
  finally { loading.value = false }
}

async function fetchDishes() {
  try {
    const res = await dishApi.list({ status: 1, currentPage: 1, pageSize: 100 })
    dishes.value = (res.data?.records || []).map(d => ({
      label: `${d.name}（¥${d.price}）`, value: d.id,
    }))
  } catch { dishes.value = [] }
}

function openCreate() {
  editId.value = null
  editingStarted.value = false
  form.value = { name: '', dishId: null, seckillPrice: null, seckillStock: null, startTime: '', endTime: '' }
  showModal.value = true
  fetchDishes()
}

function openEdit(row) {
  editId.value = row.id
  editingStarted.value = row.statusText === '进行中'
  form.value = {
    name: row.name,
    dishId: row.dishId,
    seckillPrice: Number(row.seckillPrice),
    seckillStock: row.seckillStock,
    startTime: toLocalInput(row.startTime),
    endTime: toLocalInput(row.endTime),
  }
  showModal.value = true
  fetchDishes()
}

/** ISO 时间串（yyyy-MM-ddTHH:mm:ss）→ datetime-local 输入框值（yyyy-MM-ddTHH:mm） */
function toLocalInput(iso) {
  if (!iso) return ''
  const t = String(iso).replace(' ', 'T')
  return t.length >= 16 ? t.slice(0, 16) : t
}

/** datetime-local 值 → 后端 LocalDateTime 可解析的 ISO 串 */
function toIso(v) {
  if (!v) return null
  return v.length === 16 ? v + ':00' : v
}

async function saveActivity() {
  if (!form.value.name?.trim()) { msg.error('请填写活动名称'); return }
  if (!form.value.dishId) { msg.error('请选择关联菜品'); return }
  if (!form.value.seckillPrice || Number(form.value.seckillPrice) <= 0) { msg.error('请填写秒杀价'); return }
  if (!form.value.seckillStock || Number(form.value.seckillStock) <= 0) { msg.error('请填写秒杀库存'); return }
  if (!form.value.startTime || !form.value.endTime) { msg.error('请选择活动时间'); return }
  if (form.value.startTime >= form.value.endTime) { msg.error('结束时间必须晚于开抢时间'); return }
  saving.value = true
  try {
    const payload = {
      name: form.value.name.trim(),
      dishId: form.value.dishId,
      seckillPrice: Number(form.value.seckillPrice),
      seckillStock: Number(form.value.seckillStock),
      startTime: toIso(form.value.startTime),
      endTime: toIso(form.value.endTime),
    }
    // 注意：拦截器对业务错误（code!=200）只弹错误提示、不抛异常，
    // 必须显式判断 code，否则失败也会走进"成功"分支
    const res = editId.value ? await seckillApi.update(editId.value, payload) : await seckillApi.create(payload)
    if (res.code !== 200 && res.code !== 201) return
    showModal.value = false
    await fetchActivities()
  } catch (e) { msg.error(e.message) }
  finally { saving.value = false }
}

async function disableActivity(row) {
  try {
    const res = await seckillApi.disable(row.id)
    if (res.code !== 200 && res.code !== 201) return
    await fetchActivities()
  } catch (e) { msg.error(e.message) }
}

async function preheatActivity(row) {
  try {
    const res = await seckillApi.preheat(row.id)
    if (res.code !== 200 && res.code !== 201) return
    await fetchActivities()
  } catch (e) { msg.error(e.message) }
}

/** 删除活动（仅已结束/已停用；历史订单保留） */
async function deleteActivity(row) {
  try {
    const res = await seckillApi.remove(row.id)
    if (res.code !== 200 && res.code !== 201) return
    await fetchActivities()
  } catch (e) { msg.error(e.message) }
}

const statusType = (t) => t === '进行中' ? 'error' : t === '未开始' ? 'warning' : 'default'

const columns = computed(() => [
  { title: 'ID', key: 'id', width: 60 },
  { title: '活动名称', key: 'name', minWidth: 160 },
  { title: '菜品', key: 'dishName', width: 140 },
  {
    title: '价格', key: 'price', width: 130,
    render: (row) => h(NSpace, { size: 6 }, {
      default: () => [
        h(NText, { type: 'error', strong: true }, { default: () => `¥${row.seckillPrice}` }),
        h(NText, { depth: 3, style: 'text-decoration:line-through;font-size:0.8rem;' }, { default: () => `¥${row.originalPrice}` }),
      ],
    }),
  },
  {
    title: '已售/库存', key: 'stock', width: 110,
    render: (row) => h(NText, { depth: 2 }, { default: () => `${row.sold} / ${row.seckillStock}` }),
  },
  {
    title: '剩余', key: 'remaining', width: 80,
    render: (row) => h(NText, { type: row.remaining > 0 ? 'success' : 'default', strong: true }, { default: () => String(row.remaining) }),
  },
  {
    title: '活动时间', key: 'time', minWidth: 210,
    render: (row) => h(NText, { depth: 3, style: 'font-size:0.78rem;' }, {
      default: () => `${fmt(row.startTime)} ~ ${fmt(row.endTime)}`,
    }),
  },
  {
    title: '状态', key: 'statusText', width: 90,
    render: (row) => h(NTag, { type: statusType(row.statusText), size: 'small', round: true, bordered: false }, { default: () => row.statusText }),
  },
  {
    title: '操作', key: 'actions', width: 240, fixed: 'right',
    render: (row) => {
      // 预热仅在活动生命周期内有意义；已预热（Redis key 存在）置灰，一次即可
      const alive = row.statusText === '未开始' || row.statusText === '进行中'
      return h(NSpace, { size: 4 }, {
        default: () => [
          alive ? h(NButton, {
            size: 'tiny', quaternary: true, disabled: !!row.preheated,
            onClick: () => preheatActivity(row),
          }, { icon: () => h(NIcon, { component: FlashOutline }), default: () => row.preheated ? '已预热' : '预热' }) : null,
          row.status !== 0 ? h(NPopconfirm, { onPositiveClick: () => disableActivity(row) }, {
            trigger: () => h(NButton, {
              size: 'tiny', quaternary: true, type: 'error',
            }, { icon: () => h(NIcon, { component: BanOutline }), default: () => '下架' }),
            default: () => '下架后立即失效并清空 Redis 库存，确定？',
          }) : null,
          alive ? h(NButton, {
            size: 'tiny', type: 'primary',
            onClick: () => openEdit(row),
          }, { icon: () => h(NIcon, { component: CreateOutline }), default: () => '修改' }) : null,
          // 删除仅在「已结束/已停用」出现：进行中/未开始必须先下架（后端同样校验，按钮隐藏只是体验层）
          (row.status === 0 || row.statusText === '已结束') ? h(NPopconfirm, { onPositiveClick: () => deleteActivity(row) }, {
            trigger: () => h(NButton, {
              size: 'tiny', quaternary: true, type: 'error',
            }, { icon: () => h(NIcon, { component: TrashOutline }), default: () => '删除' }),
            default: () => `是否确定删除「${row.name}」？`,
          }) : null,
        ],
      })
    },
  },
])

function fmt(iso) {
  if (!iso) return ''
  return String(iso).replace('T', ' ').slice(0, 16)
}

onMounted(fetchActivities)
</script>

<template>
  <div class="seckill-manage">
    <NCard :bordered="true" class="page-card">
      <div class="page-head">
        <div>
          <h2 class="page-title">秒杀活动管理</h2>
          <NText depth="3" style="font-size:0.82rem;">
            开抢前 60 秒由定时任务自动预热库存到 Redis；已开始的活动仅可改名，防止库存账对不上
          </NText>
        </div>
        <NSpace>
          <NButton quaternary @click="fetchActivities">
            <template #icon><NIcon :component="RefreshOutline" /></template>
            刷新
          </NButton>
          <NButton type="primary" @click="openCreate">
            <template #icon><NIcon :component="AddOutline" /></template>
            新建活动
          </NButton>
        </NSpace>
      </div>

      <NSkeleton v-if="loading" text :repeat="4" style="margin-top:12px;" />
      <NEmpty v-else-if="!activities.length" description="暂无秒杀活动" style="padding:60px 0;" />
      <NDataTable v-else :columns="columns" :data="activities" :bordered="false" size="small"
                  :row-key="(r) => r.id" style="margin-top:12px;" />
    </NCard>

    <NModal v-model:show="showModal" preset="card" :title="editId ? '编辑活动' : '新建秒杀活动'"
            style="max-width:520px;" :mask-closable="false">
      <div class="form-grid">
        <NText v-if="editingStarted" type="warning" style="font-size:0.82rem;">
          活动已开始，仅可修改活动名称（改价/改库存/改时间会导致 Redis 与 DB 库存账对不上）
        </NText>
        <div class="form-item">
          <label>活动名称</label>
          <NInput v-model:value="form.name" placeholder="如：限时特价：冒菜套餐 5 折" />
        </div>
        <div class="form-item">
          <label>关联菜品（套餐）</label>
          <NSelect v-model:value="form.dishId" :options="dishes" placeholder="选择菜品" filterable :disabled="editingStarted" />
        </div>
        <div class="form-row">
          <div class="form-item">
            <label>秒杀价（元）</label>
            <NInputNumber v-model:value="form.seckillPrice" :min="0.01" :precision="2" style="width:100%;" placeholder="如 9.00" :disabled="editingStarted" />
          </div>
          <div class="form-item">
            <label>秒杀库存（份）</label>
            <NInputNumber v-model:value="form.seckillStock" :min="1" :precision="0" style="width:100%;" placeholder="如 50" :disabled="editingStarted" />
          </div>
        </div>
        <div class="form-item">
          <label>开抢时间</label>
          <input v-model="form.startTime" type="datetime-local" class="time-input" :disabled="editingStarted" />
        </div>
        <div class="form-item">
          <label>结束时间</label>
          <input v-model="form.endTime" type="datetime-local" class="time-input" :disabled="editingStarted" />
        </div>
      </div>
      <template #footer>
        <NSpace justify="end">
          <NButton @click="showModal = false">取消</NButton>
          <NButton type="primary" :loading="saving" @click="saveActivity">保存</NButton>
        </NSpace>
      </template>
    </NModal>
  </div>
</template>

<style scoped>
.seckill-manage { padding: 8px; }
.page-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; margin-bottom: 4px; }
.page-title { margin: 0 0 4px; font-size: 1.15rem; color: var(--color-text); }

.form-grid { display: flex; flex-direction: column; gap: 14px; padding-top: 8px; }
.form-row { display: flex; gap: 12px; }
.form-row .form-item { flex: 1; }
.form-item { display: flex; flex-direction: column; gap: 5px; }
.form-item label { font-size: 0.82rem; color: var(--color-text-soft); }

.time-input {
  height: 34px; padding: 0 10px; border-radius: 8px;
  border: 1px solid var(--color-border); background: var(--color-surface);
  color: var(--color-text); font-size: 0.88rem; outline: none;
}
.time-input:focus { border-color: var(--color-primary); }
</style>
