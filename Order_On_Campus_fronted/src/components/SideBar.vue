<script setup>
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/store/user'
import { useCartStore } from '@/store/cart'
import { NButton, NBadge, NIcon, NTag, NText, NPopconfirm } from 'naive-ui'
import {
  HomeOutline, CartOutline, FastFoodOutline, BarChartOutline,
  NotificationsOutline, LogOutOutline, SunnyOutline, MoonOutline,
  StorefrontOutline, GridOutline, PeopleOutline, SettingsOutline,
  FlashOutline
} from '@vicons/ionicons5'

const router = useRouter()
const route = useRoute()
const user = useUserStore()
const cart = useCartStore()

const emit = defineEmits(['toggleTheme', 'closeSidebar'])
const props = defineProps({
  isDark: Boolean,
  sidebarOpen: Boolean,
})

const studentMenu = [
  { label: '食堂浏览', key: '/', icon: HomeOutline },
  { label: '秒杀专场', key: '/seckill', icon: FlashOutline },
  { label: '购物车', key: '/cart', icon: CartOutline, badge: () => cart.itemCount },
  { label: '我的订单', key: '/orders', icon: FastFoodOutline },
]
const adminMenu = [
  { label: '工作台', key: '/admin', icon: BarChartOutline },
  { label: '菜品管理', key: '/admin/dishes', icon: FastFoodOutline },
  { label: '订单管理', key: '/admin/orders', icon: CartOutline },
  { label: '评价管理', key: '/admin/evaluations', icon: PeopleOutline },
  { label: '投诉工单', key: '/admin/complaints', icon: NotificationsOutline },
  { label: '备餐建议', key: '/admin/prep', icon: FastFoodOutline },
  { label: '数据统计', key: '/admin/stats', icon: BarChartOutline },
]
const systemMenu = [
  { label: '食堂管理', key: '/system/canteens', icon: StorefrontOutline },
  { label: '窗口管理', key: '/system/windows', icon: GridOutline },
  { label: '秒杀管理', key: '/system/seckill', icon: FlashOutline },
  { label: '用户管理', key: '/system/users', icon: PeopleOutline },
  { label: '投诉工单', key: '/system/complaints', icon: NotificationsOutline },
  { label: '备餐建议', key: '/system/prep', icon: FastFoodOutline },
  { label: '平台运维', key: '/system/ops', icon: SettingsOutline },
  { label: '全局统计', key: '/system/stats', icon: BarChartOutline },
]

const currentMenu = () => {
  if (user.isSystemAdmin) return systemMenu
  if (user.isCanteenAdmin) return adminMenu
  return studentMenu
}

function isActive(key) {
  if (user.isSystemAdmin) return route.path.startsWith(key)
  return route.path === key
}

function navTo(key) {
  router.push(key)
  emit('closeSidebar')
}

async function handleLogout() {
  await user.logout()
  router.replace('/')
}
</script>

<template>
  <aside class="sidebar" :class="{ open: sidebarOpen }">
    <!-- Logo -->
    <div class="sidebar-header">
      <div class="logo-wrap" @click="navTo(user.isSystemAdmin ? '/system/canteens' : user.isCanteenAdmin ? '/admin' : '/')" >
        <div class="logo-mark">
          <svg viewBox="0 0 1024 1024" width="28" height="28"><path d="M0 0m182.57 0l658.86 0q182.57 0 182.57 182.57l0 658.86q0 182.57-182.57 182.57l-658.86 0q-182.57 0-182.57-182.57l0-658.86q0-182.57 182.57-182.57Z" fill="var(--color-primary)"/><path d="M625.91 192.57a21.64 21.64 0 0 1 18.26 8.65 30.29 30.29 0 0 1 6.64 18.7q0 19.1 16.21 33.21t45.26 14.13v84.7h-25.75q-54.8 0-85.96-20.77t-31.16-57.29H424.08q-.8 24.08-10.36 39.44a68.16 68.16 0 0 1-25.36 22.85 105.67 105.67 0 0 1-36.96 11.64 325.63 325.63 0 0 1-44.44 2.9H281.28v-84.67q29.04 0 45.26-13.3a42.04 42.04 0 0 0 16.21-34.04q-.06-27.43 31.57-27.43z" fill="#fff"/></svg>
        </div>
        <div class="logo-text">
          <span class="logo-title">校园点餐</span>
          <span class="logo-sub">Order On Campus</span>
        </div>
      </div>
      <button class="sidebar-close" @click="emit('closeSidebar')">✕</button>
    </div>

    <!-- Navigation -->
    <nav class="sidebar-nav">
      <div class="nav-section-label">主菜单</div>
      <button
        v-for="m in currentMenu()" :key="m.key"
        class="nav-item"
        :class="{ active: isActive(m.key) }"
        @click="navTo(m.key)"
      >
        <div class="nav-item-icon">
          <NIcon :component="m.icon" size="20" />
        </div>
        <span class="nav-item-label">{{ m.label }}</span>
        <NBadge
          v-if="m.badge && m.badge() > 0"
          :value="m.badge()" :max="99" type="error"
          class="nav-badge"
        />
      </button>
    </nav>

    <!-- Bottom: Theme + User -->
    <div class="sidebar-footer">
      <button class="theme-toggle-btn" @click="emit('toggleTheme', $event)" :title="isDark ? '日间' : '夜间'">
        <NIcon :component="isDark ? SunnyOutline : MoonOutline" size="16" />
      </button>
      <div class="sidebar-user" @click="navTo('/profile')" style="cursor:pointer;">
        <div class="user-avatar-ring">
          <img v-if="user.profile?.avatar" :src="user.profile.avatar" alt="头像" class="user-avatar-img" />
          <span v-else class="user-avatar-letter">{{ user.profile?.realName?.[0] || '?' }}</span>
        </div>
        <div class="user-detail">
          <span class="user-name">{{ user.profile?.realName || '用户' }}</span>
          <NTag :type="user.isSystemAdmin ? 'error' : user.isCanteenAdmin ? 'warning' : 'success'" size="tiny" round>
            {{ user.isSystemAdmin ? '系统管理员' : user.isCanteenAdmin ? '食堂管理员' : '学生' }}
          </NTag>
        </div>
      </div>
      <NPopconfirm @positive-click="handleLogout" positive-text="确定" negative-text="取消">
        <template #trigger>
          <button class="logout-btn" title="退出登录">
            <NIcon :component="LogOutOutline" size="18" />
          </button>
        </template>
        确定退出登录？
      </NPopconfirm>
    </div>
  </aside>
</template>

<style scoped>
.sidebar {
  position: fixed; top: 0; left: 0;
  width: 260px; height: 100vh; z-index: 300;
  display: flex; flex-direction: column;
  background: var(--sidebar-bg);
  border-right: 1px solid var(--sidebar-border);
  transition: transform .3s cubic-bezier(0.16, 1, 0.3, 1);
}

/* ===== Header / Logo ===== */
.sidebar-header {
  display: flex; align-items: center; justify-content: space-between;
  padding: 20px 18px 16px;
  border-bottom: 1px solid var(--sidebar-border);
}
.logo-wrap {
  display: flex; align-items: center; gap: 10px;
  cursor: pointer; user-select: none;
}
.logo-mark {
  width: 40px; height: 40px;
  background: var(--color-primary);
  border-radius: var(--radius-sm);
  display: flex; align-items: center; justify-content: center;
}
.logo-text { display: flex; flex-direction: column; line-height: 1.2; }
.logo-title { font-family: var(--font-display); font-size: 1.2rem; font-weight: 700; color: #E8E3DD; letter-spacing: -0.02em; }
.logo-sub { font-size: 0.62rem; color: var(--sidebar-text); text-transform: uppercase; letter-spacing: 2px; }
.sidebar-close {
  display: none; width: 32px; height: 32px; border: none;
  background: var(--sidebar-hover); border-radius: var(--radius-sm);
  cursor: pointer; font-size: 1rem; color: var(--sidebar-text);
  align-items: center; justify-content: center;
}

/* ===== Navigation ===== */
.sidebar-nav {
  flex: 1; overflow-y: auto;
  padding: 12px 10px;
  display: flex; flex-direction: column; gap: 2px;
}
.nav-section-label {
  font-size: 0.65rem; font-weight: 600; text-transform: uppercase;
  letter-spacing: 1.2px; color: var(--sidebar-text);
  padding: 12px 12px 6px; opacity: 0.5;
}
.nav-item {
  display: flex; align-items: center; gap: 12px;
  padding: 11px 14px;
  border: none; border-radius: var(--radius-sm);
  background: transparent; cursor: pointer;
  font-family: var(--font-body); font-size: 0.88rem;
  color: var(--sidebar-text); text-align: left;
  transition: all .2s cubic-bezier(0.16, 1, 0.3, 1);
  position: relative; width: 100%;
  border-left: 3px solid transparent;
}
.nav-item::before {
  content: ''; position: absolute; left: 0; top: 8px; bottom: 8px;
  width: 3px; border-radius: 0 3px 3px 0;
  background: var(--color-primary);
  transform: scaleY(0); transition: transform .2s var(--ease-out);
}
.nav-item:hover { color: #CBD5E0; background: var(--sidebar-hover); }
.nav-item.active { color: #fff; background: var(--sidebar-active); font-weight: 600; border-left-color: var(--color-primary); }
.nav-item.active::before { transform: scaleY(1); }
.nav-item-icon {
  width: 30px; height: 30px;
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0; border-radius: var(--radius-sm);
}
.nav-item.active .nav-item-icon { background: rgba(79,139,201,0.15); }
.nav-item-label { flex: 1; }
.nav-badge { flex-shrink: 0; }

/* ===== Footer / User ===== */
.sidebar-footer {
  display: flex; align-items: center; gap: 6px;
  padding: 14px 16px;
  border-top: 1px solid var(--sidebar-border);
  flex-shrink: 0;
}
.theme-toggle-btn {
  width: 34px; height: 34px; border: none; border-radius: var(--radius-sm);
  background: transparent; cursor: pointer;
  color: var(--sidebar-text); display: flex;
  align-items: center; justify-content: center;
  transition: all .2s; flex-shrink: 0;
}
.theme-toggle-btn:hover { background: var(--sidebar-hover); color: #E8E3DD; }
.sidebar-user {
  flex: 1; display: flex; align-items: center; gap: 10px;
  min-width: 0;
}
.user-avatar-ring {
  width: 36px; height: 36px; border-radius: 50%;
  flex-shrink: 0;
  background: var(--color-primary);
  display: flex; align-items: center; justify-content: center;
  box-shadow: none;
  overflow: hidden;
}
.user-avatar-img {
  width: 100%; height: 100%; object-fit: cover;
}
.user-avatar-letter { color: #fff; font-weight: 700; font-size: 0.9rem; }
.user-detail { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.user-name { font-size: 0.82rem; font-weight: 600; color: #E8E3DD; }
.logout-btn {
  width: 34px; height: 34px; border: none; border-radius: var(--radius-sm);
  background: transparent; cursor: pointer;
  color: var(--sidebar-text); display: flex;
  align-items: center; justify-content: center;
  transition: all .2s; flex-shrink: 0;
}
.logout-btn:hover { background: rgba(212,113,106,0.15); color: var(--color-danger); }

/* ===== Responsive ===== */
@media (max-width: 820px) {
  .sidebar { transform: translateX(-100%); }
  .sidebar.open { transform: translateX(0); }
  .sidebar-close { display: flex; }
}
</style>
