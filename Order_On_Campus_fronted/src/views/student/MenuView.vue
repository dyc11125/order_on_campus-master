<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { dishApi } from '@/api/dish'
import { windowApi } from '@/api/canteen'
import { evaluationApi } from '@/api/evaluation'
import { useCartStore } from '@/store/cart'
import { useUserStore } from '@/store/user'
import {
  NSkeleton, NCard, NButton, NTag, NIcon, NInput, NEmpty, NBackTop,
  NBadge, NSpace, NScrollbar, NRate, NDivider, NModal, NPopover, useMessage
} from 'naive-ui'
import { SearchOutline, AddOutline, CartOutline, StarOutline, ArrowBackOutline, ChatbubbleOutline, CreateOutline, CheckmarkCircleOutline, FastFoodOutline } from '@vicons/ionicons5'

const route = useRoute()
const router = useRouter()
const cart = useCartStore()
const user = useUserStore()
const msg = useMessage()

const canteenId = computed(() => route.params.id)
const windows = ref([])
const allDishes = ref([])
const activeWindow = ref(null)
const category = ref('all')
const keyword = ref('')
const loading = ref(true)
const switching = ref(false)
const showReviews = ref(false)
const reviews = ref({ records: [], avgRating: 0, totalCount: 0, ratingDistribution: {} })
const showWriteReview = ref(false)
const reviewForm = ref({ rating: 5, content: '', orderId: null })
const myOrders = ref([])
const loadingOrders = ref(false)
const showOrderSelector = ref(false)
const currentWindowId = computed(() => activeWindow.value?.id || windows.value[0]?.id)
const trust = ref({})

async function fetchTrust() {
  const wid = currentWindowId.value
  if (!wid) return
  try {
    const res = await windowApi.trust(wid)
    trust.value = res.data || {}
  } catch {
    trust.value = {}
  }
}

async function fetchReviews() {
  const wid = currentWindowId.value
  if (!wid) return
  try {
    const res = await evaluationApi.list({ windowId: wid, page: 1, size: 50 })
    reviews.value = res.data || { records: [], avgRating: 0, totalCount: 0, ratingDistribution: {} }
  } catch { reviews.value = { records: [], avgRating: 0, totalCount: 0, ratingDistribution: {} } }
}

function toggleReviews() {
  showReviews.value = !showReviews.value
  if (showReviews.value) fetchReviews()
}

async function openWriteReview() {
  reviewForm.value = { rating: 5, content: '', orderId: null }
  showOrderSelector.value = false
  showWriteReview.value = true
  // 加载可评价的订单
  loadingOrders.value = true
  try {
    const res = await evaluationApi.myOrders(currentWindowId.value)
    myOrders.value = res.data || []
  } catch { myOrders.value = [] }
  finally { loadingOrders.value = false }
}

async function submitReview() {
  const body = { windowId: currentWindowId.value, rating: reviewForm.value.rating, content: reviewForm.value.content }
  if (reviewForm.value.orderId) body.orderId = reviewForm.value.orderId
  try {
    await evaluationApi.create(body)
    showWriteReview.value = false
    fetchReviews()
  } catch { /* 拦截器已自动提示 */ }
}

const canteenImages = { 1: '/images/canteen-1.jpg', 2: '/images/canteen-2.jpg', 3: '/images/canteen-3.jpg' }
const canteenNames = { 1: '第一食堂', 2: '第二食堂', 3: '教职工餐厅' }

const categories = [
  { key: 'all', label: '全部' },
  { key: 'main', label: '主食' },
  { key: 'snack', label: '小吃' },
  { key: 'drink', label: '饮料' },
]

// 第一食堂主食类菜品已并入小吃：隐藏"主食"按钮
const visibleCategories = computed(() =>
  canteenId.value === '1' ? categories.filter(c => c.key !== 'main') : categories
)


const windowDishes = computed(() => {
  const wid = activeWindow.value?.id || windows.value[0]?.id
  let list = allDishes.value.filter(d => d.windowId === wid)
  if (category.value !== 'all') list = list.filter(d => d.category === category.value)
  if (keyword.value) list = list.filter(d => d.name.includes(keyword.value))
  return list
})

onMounted(async () => {
  try {
    const res = await windowApi.list({ canteenId: canteenId.value })
    windows.value = res.data || []
    for (const w of windows.value) {
      try { const dr = await dishApi.list({ windowId: w.id, status: 1, pageSize: 100 }); allDishes.value.push(...(dr.data.records || []).map(d => ({ ...d, _windowName: w.name }))) } catch {}
    }
  } catch {}
  activeWindow.value = windows.value[0]
  loading.value = false
})

function switchWindow(w) {
  if (activeWindow.value?.id === w.id) return
  switching.value = true
  setTimeout(() => { activeWindow.value = w; switching.value = false; category.value = 'all'; keyword.value = '' }, 150)
}

// Watch window change to refresh reviews
import { watch as vueWatch, ref as vueRef } from 'vue'
vueWatch(activeWindow, () => {
  if (showReviews.value) fetchReviews()
})

const cartBtnRef = vueRef(null)

function flyToCart(fromEl) {
  const btnEl = cartBtnRef.value?.$el
  if (!btnEl || !fromEl) return
  const from = fromEl.getBoundingClientRect()
  const to = btnEl.getBoundingClientRect()

  const dot = document.createElement('div')
  dot.className = 'fly-dot'
  dot.style.left = from.left + from.width / 2 - 6 + 'px'
  dot.style.top = from.top + from.height / 2 - 6 + 'px'
  document.body.appendChild(dot)

  requestAnimationFrame(() => {
    dot.style.transform = `translate(${to.left + to.width/2 - 6 - parseFloat(dot.style.left)}px, ${to.top + to.height/2 - 6 - parseFloat(dot.style.top)}px) scale(0.6)`
    dot.style.opacity = '0.8'
  })

  setTimeout(() => {
    dot.remove()
    btnEl.style.transform = 'scale(1.15)'
    setTimeout(() => { btnEl.style.transform = '' }, 200)
  }, 380)
}

async function addToCart(dish, event) {
  if (dish.stock <= 0) return
  if (!user.isLoggedIn) {
    msg.warning('请先登录后再添加菜品')
    router.push('/login')
    return
  }
  const btn = event?.currentTarget
  if (btn) flyToCart(btn)
  try {
    await cart.add(dish.id, 1)
    // msg.success('已加入购物车')‘、、、、、、、、、、、、、、、、、、、、、、、

  } catch {
    cart.items.push({ id: Date.now(), dishId: dish.id, dishName: dish.name, dishPrice: dish.price, windowId: dish.windowId, windowName: dish._windowName, quantity: 1, subtotal: dish.price })
    // msg.success('已加入购物车')
  }
}
</script>

<template>
  <div class="menu-page">
    <!-- Hero -->
    <div class="menu-hero">
      <div class="menu-hero-overlay"></div>
      <img :src="canteenImages[canteenId] || canteenImages[1]" class="menu-hero-img" />
      <div class="menu-hero-content">
        <h1 class="menu-hero-title">{{ canteenNames[canteenId] || '第'+canteenId+'食堂' }}</h1>
        <p style="color:rgba(255,255,255,0.75);margin:0;">{{ windows.length }} 个窗口 · 在线点餐</p>
      </div>
    </div>

    <!-- Single column centered layout -->
    <div class="menu-body" v-if="!loading">
      <div class="menu-main">
        <!-- Category Filter -->
        <div class="category-bar">
          <NButton @click="router.push('/')" size="small" round style="margin-right:4px;">
            <template #icon><NIcon :component="ArrowBackOutline" /></template>退出
          </NButton>
          <NButton v-for="c in visibleCategories" :key="c.key"
            :type="category === c.key ? 'primary' : 'default'" round size="small"
            @click="category = c.key"
          >
            {{ c.label }}</NButton>
        </div>

        <!-- Search -->
        <NInput v-model:value="keyword" placeholder="搜索菜品..." size="small" round clearable style="margin-bottom:16px;max-width:320px;">
          <template #prefix><NIcon :component="SearchOutline" /></template>
        </NInput>

        <!-- Window Buttons (horizontal, below search) -->
        <div class="window-strip">
          <button
            v-for="w in windows" :key="w.id"
            class="window-chip"
            :class="{ active: (activeWindow || windows[0]).id === w.id }"
            @click="switchWindow(w)"
          >
            <div class="wc-name">{{ w.name }}</div>
            <div class="wc-sub">{{ w.subtitle || w.description?.slice(0,8) }}</div>
            <div class="wc-rating">
              <NIcon size="11" :component="StarOutline" />
              {{ w.score != null ? Number(w.score).toFixed(1) : '暂无评分' }}
            </div>
          </button>
        </div>

        <!-- Window Title -->
        <div class="window-title-bar">
          <h3 class="window-title">{{ (activeWindow || windows[0])?.name }} · {{ (activeWindow || windows[0])?.subtitle || '' }}</h3>
          <NTag v-if="(activeWindow || windows[0])?.score != null" size="small" round type="warning">
            <NIcon size="12" :component="StarOutline" style="margin-right:2px;" />
            {{ Number((activeWindow || windows[0]).score).toFixed(1) }}
            <span v-if="(activeWindow || windows[0])?.ratingCount">（{{ (activeWindow || windows[0]).ratingCount }} 条评价）</span>
          </NTag>
          <NTag v-else size="small" round>暂无评分</NTag>
          <span style="color:var(--color-text-soft);font-size:0.85rem;">{{ windowDishes.length }} 个菜品</span>
          <NPopover trigger="click" placement="bottom-start" @update:show="v => v && fetchTrust()">
            <template #trigger>
              <NButton size="small" round>信任卡</NButton>
            </template>
            <div style="width:280px;font-size:0.85rem;line-height:1.9;">
              <div style="font-weight:600;margin-bottom:4px;">档口信任卡</div>
              <div>评分：{{ trust.score != null ? Number(trust.score).toFixed(2) : '暂无数据' }}<span v-if="trust.ratingCount != null">（{{ trust.ratingCount }} 条评价）</span></div>
              <div>准时率：{{ trust.ontimeRate != null ? (Number(trust.ontimeRate) * 100).toFixed(0) + '%' : '暂无数据' }}</div>
              <div>近 30 天成立投诉：{{ trust.complaints30d ?? '暂无数据' }}</div>
              <div>平均处理时长：{{ trust.avgHandleHours != null ? trust.avgHandleHours + ' 小时' : '暂无数据' }}</div>
              <div>食品经营许可：{{ trust.license?.no || '暂无数据' }}</div>
              <div v-if="trust.license">有效期：{{ trust.license.expireDate || '暂无数据' }} · {{ trust.license.verified ? '已核验' : '未核验' }}</div>
            </div>
          </NPopover>
          <NButton size="small" round @click="toggleReviews" :type="showReviews ? 'primary' : 'default'">
            <template #icon><NIcon :component="ChatbubbleOutline" /></template>评论{{ reviews.totalCount ? '('+reviews.totalCount+')' : '' }}
          </NButton>
        </div>

        <!-- Reviews Panel -->
        <div v-if="showReviews" class="reviews-panel">
          <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:12px;">
            <NText strong style="font-size:1.1rem;">评价详情</NText>
            <NButton size="small" round type="primary" @click="openWriteReview">
              <template #icon><NIcon :component="CreateOutline" /></template>写评价
            </NButton>
          </div>
          <NCard style="border-radius:var(--radius-lg);margin-bottom:16px;">
            <div style="display:flex;align-items:center;gap:16px;flex-wrap:wrap;">
              <div style="text-align:center;">
                <div style="font-size:2rem;font-family:var(--font-display);color:var(--color-primary);">{{ reviews.avgRating }}</div>
                <NRate :value="Math.round(reviews.avgRating)" readonly size="small" />
                <NText depth="3" style="display:block;font-size:0.8rem;">{{ reviews.totalCount }} 条评价</NText>
              </div>
              <NDivider vertical style="height:50px;" />
              <div v-for="(v, k) in reviews.ratingDistribution" :key="k" style="font-size:0.8rem;text-align:center;">
                <div>{{ k.replace('star','星') }}</div>
                <div style="width:40px;height:6px;background:var(--color-border-light);border-radius:3px;margin:2px auto;overflow:hidden;">
                  <div :style="{ width: reviews.totalCount ? (v/reviews.totalCount*100)+'%' : '0%', height:'100%', background:'var(--color-warning)' }"></div>
                </div>
                <NText depth="3">{{ v }}</NText>
              </div>
            </div>
          </NCard>
          <NEmpty v-if="!reviews.records.length" description="暂无评价" style="margin:16px 0;" />
          <NCard v-for="r in reviews.records" :key="r.id" style="border-radius:var(--radius-md);margin-bottom:8px;">
            <div style="display:flex;align-items:center;gap:8px;margin-bottom:2px;">
              <NText strong>{{ r.userName }}</NText>
              <NRate :value="r.rating" readonly size="small" />
              <NText depth="3" style="font-size:0.75rem;">{{ r.createTime }}</NText>
            </div>
            <div v-if="r.orderItems && r.orderItems.length" style="margin-bottom:6px;font-size:0.8rem;color:var(--color-text-soft);">
              <NIcon size="14" :component="CartOutline" style="margin-right:2px;vertical-align:middle;" /> {{ r.orderItems.join('、') }}
            </div>
            <NText v-if="r.content">{{ r.content }}</NText>
            <div v-if="r.reply" style="margin-top:8px;padding:8px 12px;background:var(--color-accent-soft);border-left:3px solid var(--color-accent);border-radius:0 var(--radius-sm) var(--radius-sm) 0;font-size:0.9rem;">
              <NText depth="2" style="font-size:0.75rem;">商家回复：</NText>
              <NText>{{ r.reply }}</NText>
            </div>
          </NCard>
        </div>

        <!-- Write Review Modal -->
        <NModal v-model:show="showWriteReview" preset="card" title="写评价" style="width:460px;border-radius:var(--radius-xl);">
          <div style="display:flex;flex-direction:column;gap:16px;">
            <div style="text-align:center;">
              <NText depth="2" style="display:block;margin-bottom:8px;">给「{{ (activeWindow || windows[0])?.name }}」评分</NText>
              <NRate v-model:value="reviewForm.rating" size="large" />
            </div>
            <!-- Order selector toggle -->
            <div v-if="myOrders.length > 0">
              <NButton size="small" round dashed @click="showOrderSelector = !showOrderSelector">
                {{ showOrderSelector ? '收起' : '选择关联订单' }}{{ reviewForm.orderId ? ' (已选)' : '' }}
              </NButton>
              <div v-if="showOrderSelector" style="max-height:160px;overflow-y:auto;margin-top:8px;">
                <NCard v-for="o in myOrders" :key="o.orderId" size="small"
                  :style="{ marginBottom:'6px', cursor:'pointer', border: reviewForm.orderId === o.orderId ? '2px solid var(--color-primary)' : '1px solid var(--color-border-light)' }"
                  @click="reviewForm.orderId = reviewForm.orderId === o.orderId ? null : o.orderId">
                  <div style="display:flex;justify-content:space-between;align-items:center;">
                    <div>
                      <NText depth="3" style="font-size:0.75rem;">{{ o.orderNo }}</NText>
                      <NText style="display:block;font-size:0.85rem;">{{ (o.items||[]).join('、') }}</NText>
                    </div>
                    <NTag size="small">¥{{ o.totalAmount }}</NTag>
                    <NIcon v-if="reviewForm.orderId === o.orderId" size="18" color="var(--color-primary)" :component="CheckmarkCircleOutline" />
                  </div>
                </NCard>
              </div>
            </div>
            <NText v-else-if="!loadingOrders" depth="3" style="font-size:0.8rem;">暂无该窗口的已完成订单</NText>
            <NInput v-model:value="reviewForm.content" type="textarea" placeholder="说说你的用餐感受..." :autosize="{ minRows: 3 }" />
            <NButton type="primary" size="large" round block @click="submitReview">提交评价</NButton>
          </div>
        </NModal>

        <!-- Dish List (hide when reviews shown) -->
        <template v-if="!showReviews">
        <!-- Dish List with Transition -->
        <transition name="dish-switch" mode="out-in">
          <div :key="(activeWindow || windows[0])?.id" class="dish-list">
            <NEmpty v-if="!windowDishes.length" description="该分类下暂无菜品" />
            <NCard v-for="d in windowDishes" :key="d.id" hoverable class="dish-card" :class="[d.stock <= 0 ? 'sold-out' : '']" style="border:1px solid var(--color-border);border-radius:var(--radius-md);">
              <div class="dish-content">
                <div class="dish-img-wrap">
                  <img :src="d.image" :alt="d.name" class="dish-img" v-if="d.image" />
                  <NIcon v-else size="28" :component="FastFoodOutline" color="var(--color-primary)" />
                </div>
                <div class="dish-info">
                  <div style="display:flex;align-items:center;gap:8px;">
                    <NText strong style="font-size:1.02rem;font-family:var(--font-display);">{{ d.name }}</NText>
                    <NTag v-if="d.stock <= 0" type="error" size="small" round>售罄</NTag>
                    <NTag v-else-if="d.stock < 10" type="warning" size="small" round>库存紧张</NTag>
                  </div>
                  <NText depth="3" style="font-size:0.82rem;" v-if="d.description">{{ d.description }}</NText>
                  <div style="display:flex;align-items:center;justify-content:space-between;margin-top:4px;">
                    <span class="dish-price">¥{{ d.price }}</span>
                    <NSpace>
                      <NText depth="3" style="font-size:0.78rem;">已售 {{ d.sales }}</NText>
                      <NButton type="primary" size="tiny" round :disabled="d.stock <= 0" @click="addToCart(d, $event)">
                        <template #icon><NIcon :component="AddOutline" /></template>
                      </NButton>
                    </NSpace>
                  </div>
                </div>
              </div>
            </NCard>
          </div>
        </transition>
        </template>
      </div>
    </div>

    <!-- Skeleton -->
    <div v-else style="padding:var(--space-lg);max-width:960px;margin:0 auto;">
      <NSkeleton v-for="i in 6" :key="i" height="80px" :sharp="false" style="border-radius:var(--radius-md);margin-bottom:12px;" />
    </div>

    <!-- Floating Cart -->
    <NButton ref="cartBtnRef" type="primary" circle size="large" class="float-cart" @click="router.push('/cart')">
      <template #icon>
        <NBadge :value="cart.itemCount" :show="cart.itemCount > 0" type="error">
          <NIcon size="24" :component="CartOutline" />
        </NBadge>
      </template>
    </NButton>
  </div>
</template>

<style scoped>
/* ====== Layout ====== */
.menu-page { min-height: 100vh; background: var(--color-bg); position: relative; }
.menu-body { max-width: 1200px; margin: 0 auto; padding: 0 var(--space-lg) var(--space-3xl); }

/* ====== Hero ====== */
.menu-hero { position: relative; width: 100%; height: 200px; overflow: hidden; }
.menu-hero-img { width: 100%; height: 100%; object-fit: cover; position: absolute; inset: 0; }
.menu-hero-overlay { position: absolute; inset: 0; z-index: 1; background: linear-gradient(0deg, rgba(0,0,0,0.55) 0%, rgba(0,0,0,0.1) 60%); }
.menu-hero-content { position: relative; z-index: 2; padding: 24px var(--space-lg); display: flex; flex-direction: column; justify-content: flex-end; height: 100%; }
.menu-hero-title { font-size: 2.2rem; color: #fff; margin: 4px 0; }

/* ====== Window Strip (horizontal) ====== */
.window-strip {
  display: flex; gap: 8px; margin-bottom: 20px; overflow-x: auto;
  padding-bottom: 4px;
}
.window-chip {
  flex-shrink: 0; display: flex; flex-direction: column; align-items: center;
  gap: 2px; padding: 12px 20px; border: 1px solid var(--color-border-light);
  border-radius: var(--radius-lg); background: var(--color-surface);
  cursor: pointer; font-family: var(--font-body); text-align: center;
  transition: all .2s var(--ease-out); min-width: 100px;
}
.window-chip:hover { border-color: var(--color-primary); box-shadow: var(--shadow-sm); }
.window-chip.active {
  border-color: var(--color-primary); background: var(--color-primary-soft);
  box-shadow: 0 0 0 2px var(--color-primary-soft);
}
.wc-name { font-size: 0.92rem; font-weight: 600; color: var(--color-text); }
.wc-sub { font-size: 0.72rem; color: var(--color-text-soft); }
.wc-rating { font-size: 0.75rem; color: var(--color-warning); display: flex; align-items: center; gap: 3px; }

/* ====== Main ====== */
.menu-main { padding: 20px 0 0; }
.category-bar { display: flex; gap: 6px; margin-bottom: 14px; flex-wrap: wrap; align-items: center; }
.cat-icon { flex-shrink: 0; vertical-align: middle; }
.window-title-bar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; }
.window-title { font-family: var(--font-display); font-size: 1.25rem; margin: 0; }

/* ====== Dish Cards ====== */
.dish-list { display: flex; flex-direction: column; gap: 8px; }
.dish-card { border-radius: var(--radius-md) !important; transition: all .2s var(--ease-out); }
.dish-card:hover { transform: translateX(4px); }
.dish-card.sold-out { opacity: 0.5; }
.dish-content { display: flex; align-items: center; gap: 14px; }
.dish-img-wrap { width: 64px; height: 64px; border-radius: var(--radius-sm); overflow: hidden; flex-shrink: 0; background: var(--color-bg); }
.dish-img { width: 100%; height: 100%; object-fit: cover; }
.dish-emoji { font-size: 1.8rem; width: 64px; height: 64px; border-radius: var(--radius-sm); background: var(--color-bg); display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.dish-info { flex: 1; min-width: 0; }
.dish-price { font-family: var(--font-display); font-size: 1.15rem; color: var(--color-primary); font-weight: 700; }

/* ====== Switch Transition ====== */
.dish-switch-enter-active { animation: switch-in .25s var(--ease-out); }
.dish-switch-leave-active { animation: switch-out .15s var(--ease-out); }
@keyframes switch-in { from { opacity: 0; transform: translateY(16px); } to { opacity: 1; transform: translateY(0); } }
@keyframes switch-out { to { opacity: 0; transform: translateY(-10px); } }

/* ====== Floating Cart ====== */
.float-cart {
  position: fixed; bottom: 28px; right: 28px; z-index: 50;
  width: 56px; height: 56px; box-shadow: 0 4px 20px rgba(79,139,201,0.4) !important;
  transition: transform .2s var(--ease-spring) !important;
}

/* Fly-to-cart dot (global) */
:global(.fly-dot) {
  position: fixed;
  width: 12px; height: 12px;
  border-radius: 50%;
  background: var(--color-primary);
  z-index: 9999;
  pointer-events: none;
  transition: all .38s cubic-bezier(0.34, 1.56, 0.64, 1);
  opacity: 1;
}
</style>
