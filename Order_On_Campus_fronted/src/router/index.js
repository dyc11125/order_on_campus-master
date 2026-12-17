import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  // Auth
  { path: '/login', name: 'Login', component: () => import('@/views/Login.vue'), meta: { guest: true } },
  { path: '/admin-login', name: 'AdminLogin', component: () => import('@/views/AdminLogin.vue'), meta: { guest: true } },
  { path: '/forgot-password', name: 'ForgotPassword', component: () => import('@/views/ForgotPassword.vue'), meta: { guest: true } },

  // 公开页面（游客可浏览，无需登录）
  { path: '/', name: 'Home', component: () => import('@/views/student/CanteenList.vue'), meta: { guest: true } },
  { path: '/canteen/:id', name: 'CanteenMenu', component: () => import('@/views/student/MenuView.vue'), meta: { guest: true } },
  { path: '/seckill', name: 'Seckill', component: () => import('@/views/student/Seckill.vue'), meta: { guest: true } },
  { path: '/rankings', name: 'Rankings', component: () => import('@/views/student/RankingView.vue'), meta: { guest: true } },
  { path: '/profile', name: 'Profile', component: () => import('@/views/Profile.vue'), meta: { guest: true } },

  // Student（需登录才能下单、查看订单）
  { path: '/cart', name: 'Cart', component: () => import('@/views/student/Cart.vue'), meta: { role: 'student' } },
  { path: '/orders', name: 'MyOrders', component: () => import('@/views/student/MyOrders.vue'), meta: { role: 'student' } },
  { path: '/orders/:id', name: 'OrderDetail', component: () => import('@/views/student/OrderDetail.vue'), meta: { role: 'student' } },
  // 支付宝支付回跳页：alipay.return_url 的落点，浏览器付完款会被 302 到这里。
  // 这一条同时要配两处后端白名单，否则不可达（见 SaTokenConfig / WebConfig）：
  //   ① SaTokenConfig 的 excludePathPatterns 放行 "/pay/result"（不放行会被 401 挡掉）
  //   ② WebConfig 的 addViewController 把它 forward 到 index.html（否则刷新深链接 Whitelabel 404）
  // meta.role 是 'student'：本页要调 sync 接口，必须带登录态；管理员账号没有支付入口
  { path: '/pay/result', name: 'PayResult', component: () => import('@/views/student/PayResult.vue'), meta: { role: 'student' } },

  // Canteen Admin
  { path: '/admin', name: 'AdminDashboard', component: () => import('@/views/admin/Dashboard.vue'), meta: { role: 'canteen_admin' } },
  { path: '/admin/dishes', name: 'DishManage', component: () => import('@/views/admin/DishManage.vue'), meta: { role: 'canteen_admin' } },
  { path: '/admin/orders', name: 'AdminOrders', component: () => import('@/views/admin/OrderManage.vue'), meta: { role: 'canteen_admin' } },
  { path: '/admin/evaluations', name: 'AdminEvaluation', component: () => import('@/views/admin/EvaluationView.vue'), meta: { role: 'canteen_admin' } },
  { path: '/admin/complaints', name: 'AdminComplaints', component: () => import('@/views/admin/ComplaintManage.vue'), meta: { role: 'canteen_admin' } },
  { path: '/admin/prep', name: 'AdminPrep', component: () => import('@/views/admin/PrepSuggestion.vue'), meta: { role: 'canteen_admin' } },
  { path: '/admin/stats', name: 'AdminStats', component: () => import('@/views/admin/StatsView.vue'), meta: { role: 'canteen_admin' } },

  // System Admin
  { path: '/system/canteens', name: 'SystemCanteens', component: () => import('@/views/system/CanteenManage.vue'), meta: { role: 'system_admin' } },
  { path: '/system/seckill', name: 'SystemSeckill', component: () => import('@/views/system/SeckillManage.vue'), meta: { role: 'system_admin' } },
  { path: '/system/windows', name: 'SystemWindows', component: () => import('@/views/system/WindowManage.vue'), meta: { role: 'system_admin' } },
  { path: '/system/users', name: 'SystemUsers', component: () => import('@/views/system/UserManage.vue'), meta: { role: 'system_admin' } },
  { path: '/system/complaints', name: 'SystemComplaints', component: () => import('@/views/admin/ComplaintManage.vue'), meta: { role: 'system_admin' } },
  { path: '/system/prep', name: 'SystemPrep', component: () => import('@/views/admin/PrepSuggestion.vue'), meta: { role: 'system_admin' } },
  { path: '/system/ops', name: 'SystemOps', component: () => import('@/views/system/PlatformOps.vue'), meta: { role: 'system_admin' } },
  { path: '/system/stats', name: 'SystemStats', component: () => import('@/views/system/SystemStats.vue'), meta: { role: 'system_admin' } },

  // 404
  { path: '/:pathMatch(.*)*', name: 'NotFound', component: () => import('@/views/NotFound.vue'), meta: { guest: true } },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() { return { top: 0 } }
})

// Route guard
router.beforeEach((to, _from, next) => {
  let token = localStorage.getItem('token')
  let role = localStorage.getItem('role')
  const validRoles = ['student', 'canteen_admin', 'system_admin']

  // 清理 localStorage 中被序列化为 "undefined"/"null" 的脏数据
  if (token === 'undefined' || token === 'null') {
    localStorage.removeItem('token')
    token = null
  }
  if (role === 'undefined' || role === 'null') {
    localStorage.removeItem('role')
    role = null
  }

  // 已登录但角色缺失或无效 → 清除脏状态，回到登录页
  if (token && (!role || !validRoles.includes(role))) {
    localStorage.removeItem('token')
    localStorage.removeItem('role')
    localStorage.removeItem('profile')
    return next('/login')
  }

  // ---- 公开路径：游客可访问 ----
  const publicPaths = ['/', '/canteen/', '/login', '/admin-login', '/forgot-password', '/profile', '/seckill', '/rankings']
  const isPublic = publicPaths.some(p => {
    if (p === '/') return to.path === '/'
    return to.path === p || to.path.startsWith(p)
  })

  if (isPublic) {
    // 已登录用户访问登录页 → 跳首页
    if (to.path === '/login' && token) {
      if (role === 'system_admin') return next('/system/canteens')
      if (role === 'canteen_admin') return next('/admin')
      return next('/')
    }
    // 已登录用户访问管理员登录页 → 跳对应管理后台
    if (to.path === '/admin-login' && token) {
      if (role === 'system_admin') return next('/system/canteens')
      if (role === 'canteen_admin') return next('/admin')
      return next('/') // 学生已登录则跳首页
    }
    // 已登录用户访问首页 → 按角色重定向
    if (to.path === '/' && token) {
      if (role === 'system_admin') return next('/system/canteens')
      if (role === 'canteen_admin') return next('/admin')
      // 学生继续留在首页
    }
    return next() // 放行
  }

  // ---- 非公开路径：需要登录 ----
  if (!token) return next('/login')

  // ---- 角色守卫 ----
  if (to.meta.role && to.meta.role !== role) {
    if (role === 'system_admin') return next('/system/canteens')
    if (role === 'canteen_admin') return next('/admin')
    return next('/')
  }

  next()
})

export default router
