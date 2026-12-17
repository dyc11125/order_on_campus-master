<script setup>
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/store/user'
import { useCartStore } from '@/store/cart'
import { useNotificationStore } from '@/store/notification'
import { NButton, NBadge, NIcon, NTag, NText, NPopconfirm } from 'naive-ui'
import {
  HomeOutline, CartOutline, FastFoodOutline, TrophyOutline,
  NotificationsOutline, LogOutOutline, SunnyOutline, MoonOutline,
  PersonOutline,
} from '@vicons/ionicons5'

const router = useRouter()
const route = useRoute()
const user = useUserStore()
const cart = useCartStore()
const notif = useNotificationStore()

const emit = defineEmits(['toggleTheme'])
const props = defineProps({
  isDark: Boolean,
  sidebarOpen: Boolean,
})

const navItems = [
  { label: '食堂浏览', key: '/', icon: HomeOutline },
  { label: '本周榜单', key: '/rankings', icon: TrophyOutline },
  { label: '购物车', key: '/cart', icon: CartOutline },
  { label: '我的订单', key: '/orders', icon: FastFoodOutline },
]

function isActive(key) {
  if (key === '/') return route.path === '/'
  return route.path.startsWith(key)
}

function navTo(key) {
  router.push(key)
}

async function handleLogout() {
  await user.logout()
  router.replace('/')
}

const cartCount = cart.itemCount
</script>

<template>
  <header class="top-nav">
    <div class="nav-inner">
      <!-- Left: Logo + Nav -->
      <div class="nav-left">
        <div class="nav-logo" @click="navTo('/')">
          <svg viewBox="0 0 1024 1024" width="26" height="26"><path d="M0 0m182.57 0l658.86 0q182.57 0 182.57 182.57l0 658.86q0 182.57-182.57 182.57l-658.86 0q-182.57 0-182.57-182.57l0-658.86q0-182.57 182.57-182.57Z" fill="var(--color-primary)"/><path d="M625.91 192.57a21.64 21.64 0 0 1 18.26 8.65 30.29 30.29 0 0 1 6.64 18.7q0 19.1 16.21 33.21t45.26 14.13v84.7h-25.75q-54.8 0-85.96-20.77t-31.16-57.29H424.08q-.8 24.08-10.36 39.44a68.16 68.16 0 0 1-25.36 22.85 105.67 105.67 0 0 1-36.96 11.64 325.63 325.63 0 0 1-44.44 2.9H281.28v-84.67q29.04 0 45.26-13.3a42.04 42.04 0 0 0 16.21-34.04q-.06-27.43 31.57-27.43z" fill="#fff"/></svg>
          <div class="logo-text">
            <span class="logo-title">校园点餐</span>
          </div>
        </div>
        <nav class="nav-links">
          <button
            v-for="item in navItems" :key="item.key"
            class="nav-btn"
            :class="{ active: isActive(item.key) }"
            @click="navTo(item.key)"
          >
            <NIcon :component="item.icon" size="18" />
            <span>{{ item.label }}</span>
            <NBadge
              v-if="item.key === '/cart' && cartCount > 0"
              :value="cartCount" :max="99" type="error"
              class="nav-badge-top"
            />
          </button>
        </nav>
      </div>

      <!-- Right: User -->
      <div class="nav-right">
        <!-- Notification -->
        <button class="icon-btn bell-btn" :class="{ ping: notif.unreadCount > 0 }" @click="navTo('/orders')" :title="'通知'">
          <NIcon :component="NotificationsOutline" size="20" />
          <NBadge v-if="notif.unreadCount > 0" :value="notif.unreadCount" :max="99" type="error" />
        </button>
        <!-- Theme -->
        <button class="icon-btn theme-btn" @click="emit('toggleTheme', $event)" :title="isDark ? '日间' : '夜间'">
          <NIcon :component="isDark ? SunnyOutline : MoonOutline" size="18" />
        </button>
        <!-- User (已登录) -->
        <template v-if="user.isLoggedIn">
          <div class="user-chip" @click="navTo('/profile')" style="cursor:pointer;">
            <div class="user-avatar">
              <img v-if="user.profile?.avatar" :src="user.profile.avatar" alt="头像" class="user-avatar-img" />
              <span v-else>{{ user.profile?.realName?.[0] || '?' }}</span>
            </div>
            <span class="user-name">{{ user.profile?.realName || '用户' }}</span>
            <NTag :type="user.isSystemAdmin ? 'error' : user.isCanteenAdmin ? 'warning' : 'success'" size="tiny" round>
              {{ user.isSystemAdmin ? '管理员' : user.isCanteenAdmin ? '食堂管理' : '学生' }}
            </NTag>
          </div>
          <NPopconfirm @positive-click="handleLogout" positive-text="确定" negative-text="取消">
            <template #trigger>
              <button class="icon-btn logout-icon" title="退出">
                <NIcon :component="LogOutOutline" size="18" />
              </button>
            </template>
            确定退出登录？
          </NPopconfirm>
        </template>
        <!-- 登录按钮（游客） -->
        <button v-else class="nav-btn login-btn" @click="navTo('/login')">
          <NIcon :component="PersonOutline" size="18" />
          <span>登录</span>
        </button>
      </div>
    </div>
  </header>
</template>

<style scoped>
.top-nav {
  position: sticky; top: 0; z-index: 100;
  height: 64px;
  background: var(--top-bar-bg);
  border-bottom: 1px solid var(--color-border);
}
.nav-inner {
  max-width: 1300px; margin: 0 auto; height: 100%;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 20px;
}
.nav-left { display: flex; align-items: center; gap: 28px; }
.nav-logo { display: flex; align-items: center; gap: 8px; cursor: pointer; user-select: none; }
.logo-text { display: flex; flex-direction: column; }
.logo-title { font-family: var(--font-display); font-size: 1.15rem; font-weight: 700; color: var(--color-text); letter-spacing: -0.02em; }
.nav-links { display: flex; gap: 2px; }
.nav-btn {
  display: flex; align-items: center; gap: 6px;
  padding: 8px 14px; border: none; border-radius: var(--radius-md);
  background: transparent; cursor: pointer;
  font-family: var(--font-body); font-size: 0.88rem;
  color: var(--color-text-soft);
  transition: all .2s var(--ease-out); position: relative;
}
.nav-btn:hover { color: var(--color-text); background: var(--nav-item-hover); }
.nav-btn.active { color: var(--color-primary); font-weight: 600; background: var(--nav-item-active); }
.nav-btn.active::after {
  content: ''; position: absolute; bottom: 2px; left: 50%; transform: translateX(-50%);
  width: 20px; height: 3px; border-radius: 2px; background: var(--color-primary);
}
.nav-badge-top { position: absolute; top: 2px; right: 4px; }

.nav-right { display: flex; align-items: center; gap: 6px; }
.icon-btn {
  width: 36px; height: 36px; border: none; border-radius: 50%;
  background: transparent; cursor: pointer;
  color: var(--color-text-soft);
  display: flex; align-items: center; justify-content: center;
  transition: all .2s; position: relative;
}
.icon-btn:hover { background: var(--nav-item-hover); color: var(--color-text); }

.bell-btn.ping::after {
  content: ''; position: absolute; top: 6px; right: 6px;
  width: 8px; height: 8px; border-radius: 50%;
  background: var(--color-danger);
  animation: bell-ping 2s infinite;
}
@keyframes bell-ping {
  0%,100% { box-shadow: 0 0 0 0 rgba(217,83,79,0.4); }
  50% { box-shadow: 0 0 0 8px rgba(217,83,79,0); }
}

.user-chip {
  display: flex; align-items: center; gap: 6px;
  padding: 3px 8px 3px 3px; border-radius: 20px;
  background: var(--nav-item-hover);
  transition: background .2s;
}
.user-chip:hover { background: var(--nav-item-active); }
.user-avatar {
  width: 30px; height: 30px; border-radius: 50%;
  background: linear-gradient(135deg, var(--color-primary), #5A96D4);
  color: #fff; display: flex; align-items: center; justify-content: center;
  font-weight: 700; font-size: 0.8rem;
  overflow: hidden; flex-shrink: 0;
}
.user-avatar-img {
  width: 100%; height: 100%; object-fit: cover;
}
.user-name { font-size: 0.8rem; font-weight: 600; color: var(--color-text); white-space: nowrap; }
.logout-icon { color: var(--color-text-soft); }
.logout-icon:hover { color: var(--color-danger); background: var(--color-danger-soft); }

@media (max-width: 768px) {
  .nav-links .nav-btn span { display: none; }
  .nav-right .theme-btn { display: none; }
  .user-chip .user-name,
  .user-chip .n-tag { display: none; }
  .nav-inner { padding: 0 12px; }
  .nav-left { gap: 12px; }
}

@media (max-width: 480px) {
  .nav-right .bell-btn { display: none; }
}
</style>
