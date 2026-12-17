<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { NButton, NInput, NIcon, NCard, NText, NTag, NSelect, useMessage } from 'naive-ui'
import { PersonOutline, LockClosedOutline, ShieldCheckmarkOutline } from '@vicons/ionicons5'
import { registerMsgHandlers } from '@/api/request'
import { authApi } from '@/api/auth'
import { demoAccountOptions, findDemoAccount } from '@/utils/demoAccounts'

const router = useRouter()
const user = useUserStore()
const msg = useMessage()

registerMsgHandlers({
  onError: (text) => msg.error(text),
  onSuccess: (text) => msg.success(text),
})

const loginForm = ref({ userId: '', password: '' })
const loading = ref(false)
const accountOptions = ref([])

// 演示账号一键填充：只服务于演示环境（访客不用翻文档找账号密码），与登录鉴权逻辑无关
const demoKey = ref(null)
const demoOptions = demoAccountOptions(['canteen_admin', 'system_admin'])
function fillDemoAccount(key) {
  const acc = findDemoAccount(key)
  if (!acc) return
  loginForm.value.userId = acc.userId
  loginForm.value.password = acc.password
}

// 登录页加载管理员账号下拉选项（接口不可用时仍可手动输入工号）
onMounted(async () => {
  try {
    const res = await authApi.adminAccounts()
    const list = Array.isArray(res.data) ? res.data : []
    accountOptions.value = list.map(a => ({
      label: `${a.userId}（${a.realName || a.username} · ${a.role === 'system_admin' ? '系统管理员' : '食堂管理员'}）`,
      value: a.userId,
    }))
  } catch {
    accountOptions.value = []
  }
})

async function doLogin() {
  if (!loginForm.value.userId || !loginForm.value.password) {
    msg.warning('请选择工号并输入密码')
    return
  }
  loading.value = true
  try {
    const data = await user.login(loginForm.value.userId, loginForm.value.password)
    if (data.role === 'system_admin') router.push('/system/canteens')
    else if (data.role === 'canteen_admin') router.push('/admin')
    else {
      msg.warning('该账号不是管理员，请使用学生登录')
      await user.logout()
    }
  } catch (e) {
    // 不打印 e 本身：axios error.config.data 里会带请求体（含密码）
    console.error('[adminLogin] error:', e?.message || '登录失败')
  } finally { loading.value = false }
}
</script>

<template>
  <div class="admin-login-page">
    <!-- Decorative Background -->
    <div class="admin-login-bg">
      <div class="bg-circle c1"></div>
      <div class="bg-circle c2"></div>
      <div class="bg-circle c3"></div>
    </div>

    <!-- Unified Card: Header + Form + Footer -->
    <NCard class="unified-card" :bordered="true" size="large">
      <!-- Header -->
      <div class="card-header">
        <div class="login-logo">
          <svg viewBox="0 0 1024 1024" width="48" height="48"><path d="M0 0m182.57 0l658.86 0q182.57 0 182.57 182.57l0 658.86q0 182.57-182.57 182.57l-658.86 0q-182.57 0-182.57-182.57l0-658.86q0-182.57 182.57-182.57Z" fill="#4F8BC9"/><path d="M625.91 192.57a21.64 21.64 0 0 1 18.26 8.65 30.29 30.29 0 0 1 6.64 18.7q0 19.1 16.21 33.21t45.26 14.13v84.7h-25.75q-54.8 0-85.96-20.77t-31.16-57.29H424.08q-.8 24.08-10.36 39.44a68.16 68.16 0 0 1-25.36 22.85 105.67 105.67 0 0 1-36.96 11.64 325.63 325.63 0 0 1-44.44 2.9H281.28v-84.67q29.04 0 45.26-13.3a42.04 42.04 0 0 0 16.21-34.04q-.06-27.43 31.57-27.43z" fill="#fff"/></svg>
        </div>
        <h1 class="login-title">管理员登录</h1>
        <NText depth="3" class="login-subtitle">校园点餐管理系统</NText>
      </div>

      <!-- Form -->
      <div class="form-fields">
        <!-- 演示账号一键填充：只服务于演示环境（访客不用翻文档找账号密码），与登录鉴权逻辑无关 -->
        <NSelect
          v-model:value="demoKey"
          :options="demoOptions"
          placeholder="演示账号：选一个自动填充（访客体验用）"
          size="medium"
          round
          clearable
          :disabled="loading"
          @update:value="fillDemoAccount"
        />
        <div class="field-group">
          <NText depth="3" class="field-label">工号</NText>
          <NSelect
            v-model:value="loginForm.userId"
            :options="accountOptions"
            placeholder="请选择登录账号（也可输入工号）"
            size="large"
            round
            filterable
            tag
            :disabled="loading"
          >
            <template #arrow><NIcon :component="PersonOutline" /></template>
          </NSelect>
        </div>
        <div class="field-group">
          <NText depth="3" class="field-label">密码</NText>
          <NInput
            v-model:value="loginForm.password"
            type="password"
            placeholder="请输入密码"
            size="large"
            round
            show-password-on="click"
            :disabled="loading"
            @keyup.enter="doLogin"
          >
            <template #prefix><NIcon :component="LockClosedOutline" /></template>
          </NInput>
        </div>

        <NButton
          type="primary"
          size="large"
          round
          block
          :loading="loading"
          @click="doLogin"
          class="login-btn"
        >
          <template #icon><NIcon :component="ShieldCheckmarkOutline" /></template>
          登 录
        </NButton>
      </div>

      <!-- Divider -->
      <div class="card-divider"></div>

      <!-- Footer -->
      <div class="card-footer">
        <NText depth="3" class="footer-text">
          学生用户请
          <NButton text tag="a" href="/login" class="footer-link">前往学生登录</NButton>
          ·
          <NButton text tag="a" href="/forgot-password" class="footer-link">忘记密码</NButton>
        </NText>
        <NTag size="tiny" round type="warning" class="admin-tag">仅限管理员登录</NTag>
      </div>
    </NCard>
  </div>
</template>

<style scoped>
/* ========== Page Container ========== */
.admin-login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-bg);
  position: relative;
  overflow: hidden;
  padding: 20px;
}

/* ========== Background Decorations ========== */
.admin-login-bg {
  position: absolute; inset: 0; overflow: hidden; pointer-events: none;
}
.bg-circle {
  position: absolute; border-radius: 50%; opacity: 0.08;
  animation: float 12s ease-in-out infinite;
}
.c1 { width: 500px; height: 500px; background: var(--color-primary); top: -100px; right: -100px; animation-delay: 0s; }
.c2 { width: 350px; height: 350px; background: var(--color-accent); bottom: -50px; left: -80px; animation-delay: 2s; }
.c3 { width: 200px; height: 200px; background: var(--color-primary); top: 50%; left: 60%; animation-delay: 4s; }

@keyframes float {
  0%, 100% { transform: translateY(0) scale(1); }
  50% { transform: translateY(-20px) scale(1.02); }
}

/* ========== Unified Card ========== */
.unified-card {
  width: 100%;
  max-width: 420px;
  position: relative;
  z-index: 1;
  border-radius: 20px !important;
  animation: fadeUp 0.6s ease-out;
  overflow: visible;
}

@keyframes fadeUp {
  from {
    opacity: 0;
    transform: translateY(24px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* ========== Card Header ========== */
.card-header {
  text-align: center;
  padding: 8px 0 20px;
}
.login-logo {
  width: 72px; height: 72px;
  background: var(--color-primary-soft);
  border-radius: 20px;
  display: flex; align-items: center; justify-content: center;
  margin: 0 auto 16px;
  box-shadow: 0 4px 16px rgba(79,139,201,0.15);
  transition: transform 0.3s, box-shadow 0.3s;
}
.login-logo:hover {
  transform: scale(1.05);
  box-shadow: 0 6px 24px rgba(79,139,201,0.25);
}
.login-title {
  font-size: 1.6rem; font-weight: 700;
  color: var(--color-text); margin: 0 0 4px;
  font-family: var(--font-display);
  letter-spacing: 0.02em;
}
.login-subtitle {
  font-size: 0.92rem;
  letter-spacing: 0.06em;
}

/* ========== Form Fields ========== */
.form-fields {
  display: flex;
  flex-direction: column;
  gap: 20px;
  padding: 0 0 4px;
}
.field-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.field-label {
  font-size: 0.82rem;
  font-weight: 600;
  padding-left: 4px;
  letter-spacing: 0.03em;
}

.login-btn {
  margin-top: 4px;
  height: 44px;
  font-size: 1rem;
  font-weight: 600;
  letter-spacing: 0.08em;
  transition: transform 0.2s, box-shadow 0.2s;
}
.login-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 4px 16px rgba(79,139,201,0.3);
}

/* ========== Divider ========== */
.card-divider {
  height: 1px;
  background: var(--color-border-light);
  margin: 24px 0 16px;
}

/* ========== Card Footer ========== */
.card-footer {
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding-bottom: 4px;
}
.footer-text {
  font-size: 0.85rem;
}
.footer-link {
  font-size: 0.85rem;
  font-weight: 600;
}
.admin-tag {
  font-size: 0.72rem;
  padding: 0 10px;
}

/* ========== Responsive ========== */
@media (max-width: 480px) {
  .unified-card {
    max-width: 100%;
  }
  .login-logo {
    width: 60px; height: 60px;
    border-radius: 16px;
  }
  .login-logo svg {
    width: 38px; height: 38px;
  }
  .login-title {
    font-size: 1.35rem;
  }
}
</style>
