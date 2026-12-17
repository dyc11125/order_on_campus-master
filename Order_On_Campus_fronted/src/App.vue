<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { RouterView, useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/store/user'
import { useCartStore } from '@/store/cart'
import { useNotificationStore } from '@/store/notification'
import { NConfigProvider, NNotificationProvider, NMessageProvider, NDialogProvider, darkTheme, zhCN, dateZhCN } from 'naive-ui'
import { connect, disconnect, onMessage } from '@/utils/websocket'
import TopNav from '@/components/TopNav.vue'
import SideBar from '@/components/SideBar.vue'
import WsNotifier from '@/components/WsNotifier.vue'

const router = useRouter()
const route = useRoute()
const user = useUserStore()
const cart = useCartStore()
const notif = useNotificationStore()

const guestRoutes = ['/login', '/admin-login', '/forgot-password']
const sidebarOpen = ref(false)

// ===== 判断布局：学生用顶栏，管理员用侧边栏 =====
const isStudentRoute = computed(() => {
  if (!user.isLoggedIn) {
    // 未登录但访问的是公开页面 → 也显示学生布局（带顶部导航）
    const publicPages = ['/', '/canteen/', '/profile', '/rankings']
    return publicPages.some(p => route.path === p || route.path.startsWith(p))
  }
  return user.isStudent
})
const useSidebar = computed(() => user.isCanteenAdmin || user.isSystemAdmin)

// ===== 日夜模式 =====
const isDark = ref(false)

function initTheme() {
  const saved = localStorage.getItem('theme')
  if (saved === 'dark') {
    isDark.value = true
  } else if (!saved && window.matchMedia?.('(prefers-color-scheme: dark)').matches) {
    isDark.value = true
  }
  applyTheme(isDark.value)
}

function applyTheme(dark) {
  if (dark) document.documentElement.dataset.theme = 'dark'
  else delete document.documentElement.dataset.theme
}

async function toggleTheme(e) {
  const btn = e?.currentTarget
  const rect = btn?.getBoundingClientRect()
  const x = rect ? rect.left + rect.width / 2 : window.innerWidth / 2
  const y = rect ? rect.top + rect.height / 2 : window.innerHeight / 2
  document.documentElement.style.setProperty('--click-x', x + 'px')
  document.documentElement.style.setProperty('--click-y', y + 'px')

  const nextDark = !isDark.value

  if (document.startViewTransition) {
    document.documentElement.classList.add('theme-animating')
    await document.startViewTransition(() => {
      isDark.value = nextDark
      applyTheme(nextDark)
      localStorage.setItem('theme', nextDark ? 'dark' : 'light')
    }).ready
    setTimeout(() => document.documentElement.classList.remove('theme-animating'), 500)
  } else {
    document.body.classList.add('theme-transition')
    isDark.value = nextDark
    applyTheme(nextDark)
    localStorage.setItem('theme', nextDark ? 'dark' : 'light')
    setTimeout(() => document.body.classList.remove('theme-transition'), 400)
  }
}

const themeOverrides = computed(() => ({
  common: {
    primaryColor: isDark.value ? '#5A96D4' : '#4F8BC9',
    primaryColorHover: isDark.value ? '#4A85C5' : '#3D72B0',
    primaryColorPressed: isDark.value ? '#3A75B0' : '#336196',
    primaryColorSuppl: isDark.value ? '#5A96D4' : '#4F8BC9',
    successColor: isDark.value ? '#7DC4B0' : '#5BA87A',
    successColorHover: isDark.value ? '#6DB3A0' : '#4E9869',
    successColorPressed: isDark.value ? '#5DA390' : '#3D8459',
    warningColor: isDark.value ? '#E8A44C' : '#E8A44C',
    warningColorHover: isDark.value ? '#D8963E' : '#D8963E',
    errorColor: isDark.value ? '#D4716A' : '#D4716A',
    errorColorHover: isDark.value ? '#C4615A' : '#C4615A',
    fontFamily: 'Plus Jakarta Sans, sans-serif',
    borderRadius: '10px',
    borderRadiusSmall: '6px',
    ...(isDark.value ? {
      cardColor: '#252830', modalColor: '#252830',
      popoverColor: '#252830', bodyColor: '#1A1C20', tableColor: '#252830',
    } : {}),
  },
}))

// ===== WebSocket 消息处理 =====
let unregisterWs = null

function setupWebSocket() {
  if (unregisterWs) unregisterWs()
  connect()
  unregisterWs = onMessage((msg) => {
    const typeMap = {
      'ORDER_STATUS_UPDATE': 'order_status',
      'PICKUP_REMINDER': 'pickup_remind',
      'NEW_ORDER': 'order_status',
      'ORDER_CANCELLED': 'order_status',
      'ORDER_PICKED_UP': 'order_status',
    }
    if (typeMap[msg.type]) {
      notif.addPush({
        title: msg.data?.statusText || '订单通知',
        content: msg.data?.message || '',
        type: typeMap[msg.type],
        isRead: 0,
        createTime: new Date().toISOString(),
      })
    }
  })
}

// token 变化时自动重连 WebSocket（登录/切换账号）
watch(() => user.token, (newToken) => {
  if (newToken && newToken !== 'undefined' && newToken !== 'null') {
    disconnect()
    setupWebSocket()
  }
})

onMounted(() => {
  initTheme()
  if (user.isLoggedIn) {
    cart.fetch()
    notif.fetchUnreadCount()
    setupWebSocket()
  }
})

onUnmounted(() => {
  disconnect()
  if (unregisterWs) unregisterWs()
})
</script>

<template>
  <NConfigProvider :theme="isDark ? darkTheme : undefined" :theme-overrides="themeOverrides" :locale="zhCN" :date-locale="dateZhCN">
    <NMessageProvider>
      <NNotificationProvider>
        <NDialogProvider>
          <!-- Guest Layout (login) -->
          <div v-if="guestRoutes.includes(route.path)" class="guest-layout">
            <RouterView v-slot="{ Component }">
              <transition name="page" mode="out-in">
                <component :is="Component" />
              </transition>
            </RouterView>
          </div>

          <!-- ===== Student Layout: Top Nav ===== -->
          <div v-else-if="isStudentRoute" class="student-layout">
            <TopNav :is-dark="isDark" @toggle-theme="toggleTheme" />
            <main class="student-main">
              <WsNotifier />
              <div class="app-content">
                <RouterView v-slot="{ Component }">
                  <transition name="page" mode="out-in">
                    <component :is="Component" />
                  </transition>
                </RouterView>
              </div>
            </main>
          </div>

          <!-- ===== Admin / System Layout: Sidebar ===== -->
          <div v-else-if="useSidebar" class="sidebar-layout">
            <!-- Mobile overlay -->
            <Transition name="fade">
              <div v-if="sidebarOpen" class="sidebar-overlay" @click="sidebarOpen = false"></div>
            </Transition>

            <SideBar :is-dark="isDark" :sidebar-open="sidebarOpen" @toggle-theme="toggleTheme" @close-sidebar="sidebarOpen = false" />

            <main class="sidebar-main">
              <WsNotifier />
              <!-- Mobile top bar -->
              <div class="mobile-top-bar">
                <button class="hamburger" @click="sidebarOpen = true">
                  <span></span><span></span><span></span>
                </button>
              </div>

              <div class="app-content">
                <RouterView v-slot="{ Component }">
                  <transition name="page" mode="out-in">
                    <component :is="Component" />
                  </transition>
                </RouterView>
              </div>
            </main>
          </div>

          <!-- Fallback -->
          <div v-else class="guest-layout">
            <RouterView />
          </div>
        </NDialogProvider>
      </NNotificationProvider>
    </NMessageProvider>
  </NConfigProvider>
</template>

<style scoped>
.guest-layout { min-height: 100vh; background: var(--color-bg); }

/* ===== Student Layout (top nav) ===== */
.student-layout {
  min-height: 100vh;
  display: flex; flex-direction: column;
  background: var(--color-bg);
}
.student-main {
  flex: 1; position: relative;
  display: flex; flex-direction: column;
}

/* ===== Sidebar Layout ===== */
.sidebar-layout {
  display: flex;
  min-height: 100vh;
  background: var(--color-bg);
}
.sidebar-overlay {
  position: fixed; inset: 0; z-index: 200;
  background: rgba(0,0,0,0.35);
}
.sidebar-main {
  flex: 1; margin-left: 260px;
  display: flex; flex-direction: column;
  min-height: 100vh;
  position: relative;
}
.mobile-top-bar {
  display: none; position: sticky; top: 0; z-index: 100;
  padding: 12px 16px;
  background: var(--color-bg);
  border-bottom: 1px solid var(--color-border);
}
.hamburger {
  width: 36px; height: 36px; border: none; background: transparent;
  cursor: pointer; display: flex; flex-direction: column;
  align-items: center; justify-content: center; gap: 4px;
}
.hamburger span {
  display: block; width: 20px; height: 2.5px;
  background: var(--color-text); border-radius: 2px;
}

/* ===== Transition Overrides ===== */
.fade-enter-active, .fade-leave-active { transition: opacity .25s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
.page-enter-active { animation: page-in .35s var(--ease-out); }
.page-leave-active { animation: page-out .2s var(--ease-out); }
@keyframes page-in { from { opacity: 0; transform: translateY(12px); } to { opacity: 1; transform: translateY(0); } }
@keyframes page-out { to { opacity: 0; transform: translateY(-8px); } }

@media (max-width: 820px) {
  .sidebar-main { margin-left: 0; }
  .mobile-top-bar { display: flex; }
}
</style>
