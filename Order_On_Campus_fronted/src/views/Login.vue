<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { NButton, NInput, NIcon, NTabs, NTabPane, NCard, NText, NSelect, useMessage } from 'naive-ui'
import { PersonOutline, LockClosedOutline, CallOutline, MailOutline, IdCardOutline, FastFoodOutline } from '@vicons/ionicons5'
import { registerMsgHandlers } from '@/api/request'
import { authApi } from '@/api/auth'
import UploadImage from '@/components/UploadImage.vue'
import { demoAccountOptions, findDemoAccount } from '@/utils/demoAccounts'

const router = useRouter()
const user = useUserStore()
const msg = useMessage()

// Register global message toast so API interceptors can auto-show backend messages
registerMsgHandlers({
  onError: (text) => msg.error(text),
  onSuccess: (text) => msg.success(text),
})

const tab = ref('login')
const loading = ref(false)

// Login form
const loginForm = ref({ userId: '', password: '' })

// 演示账号一键填充：只服务于演示环境（面试官/访客不用翻文档找账号），与登录鉴权逻辑无关
const demoKey = ref(null)
const demoOptions = demoAccountOptions(['student', 'canteen_admin', 'system_admin'])
function fillDemoAccount(key) {
  const acc = findDemoAccount(key)
  if (!acc) return
  loginForm.value.userId = acc.userId
  loginForm.value.password = acc.password
}

// 已注册账号下拉（学号/工号 → 名字-角色），接口不可用时仍可手动输入
const accountOptions = ref([])
function roleLabel(role) {
  return role === 'system_admin' ? '系统管理员' : role === 'canteen_admin' ? '食堂管理员' : '普通用户'
}
onMounted(async () => {
  try {
    // 学生登录页只展示普通用户账号（管理员在管理员登录页下拉）
    const res = await authApi.accounts({ role: 'student' })
    const list = Array.isArray(res.data) ? res.data : []
    accountOptions.value = list.map(a => ({
      label: `${a.userId}（${a.realName || a.username} - ${roleLabel(a.role)}）`,
      value: a.userId,
    }))
  } catch {
    accountOptions.value = []
  }
})

// Register form
const emptyRegisterForm = () => ({ userId: '', username: '', password: '', confirmPassword: '', realName: '', phone: '', email: '', avatar: '' })
const registerForm = ref(emptyRegisterForm())
const registerErrors = ref([])

function onAvatarUploaded({ url }) {
  registerForm.value.avatar = url
}

function resetRegisterForm() {
  registerForm.value = emptyRegisterForm()
  registerErrors.value = []
}

async function doLogin() {
  if (!loginForm.value.userId || !loginForm.value.password) {
    msg.warning('请输入学号和密码')
    return
  }
  loading.value = true
  try {
    const data = await user.login(loginForm.value.userId, loginForm.value.password)
    if (data.role === 'system_admin') router.push('/system/canteens')
    else if (data.role === 'canteen_admin') router.push('/admin')
    else router.push('/')
  } catch (e) {
    // 不打印 e 本身：axios error.config.data 里会带请求体（含密码）
    console.error('[doLogin] error:', e?.message || '登录失败')
  } finally { loading.value = false }
}

async function doRegister() {
  const f = registerForm.value
  registerErrors.value = []
  if (!f.userId || !f.username || !f.password || !f.realName) {
    msg.warning('请填写所有必填项（标 * 的字段）')
    return
  }
  if (f.password.length < 6) {
    msg.warning('密码长度不能少于 6 位')
    return
  }
  if (f.password !== f.confirmPassword) {
    msg.warning('两次输入的密码不一致')
    return
  }
  loading.value = true
  try {
    const data = await user.register({
      userId: f.userId, username: f.username, password: f.password,
      realName: f.realName, phone: f.phone, email: f.email, avatar: f.avatar
    })
    // 注册成功后清除自动登录状态，跳转到登录页
    await user.logout()
    resetRegisterForm()
    tab.value = 'login'
    msg.success('注册成功，请登录')
  } catch (e) {
    // 拦截器已自动弹出错误提示
  } finally { loading.value = false }
}
</script>

<template>
  <div class="login-page">
    <!-- Decorative Background -->
    <div class="login-bg">
      <div class="bg-circle c1"></div>
      <div class="bg-circle c2"></div>
      <div class="bg-circle c3"></div>
    </div>

    <!-- Unified Card -->
    <NCard class="unified-card" :bordered="true" size="large">
      <!-- Header -->
      <div class="card-header">
        <div class="login-logo"><NIcon size="40" :component="FastFoodOutline" /></div>
        <h1 class="login-title">校园点餐</h1>
        <NText depth="3" class="login-subtitle">Order On Campus</NText>
      </div>

      <!-- Tabs -->
      <NTabs v-model:value="tab" type="line" animated>
        <template #suffix>
          <NButton text tag="a" href="/forgot-password" class="forgot-tab-link">忘记密码</NButton>
        </template>
        <NTabPane name="login" tab="登录">
          <form @submit.prevent="doLogin" style="display:flex;flex-direction:column;gap:16px;padding-top:8px;">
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
            <NSelect
              v-model:value="loginForm.userId"
              :options="accountOptions"
              placeholder="学号 / 工号（可输入）"
              size="large"
              round
              filterable
              tag
              :disabled="loading"
            >
              <template #arrow><NIcon :component="IdCardOutline" /></template>
            </NSelect>
            <NInput v-model:value="loginForm.password" type="password" placeholder="密码" size="large" round @keyup.enter="doLogin">
              <template #prefix><NIcon :component="LockClosedOutline" /></template>
            </NInput>
            <NButton type="primary" size="large" round :loading="loading" @click="doLogin" block native-type="submit">
              登 录
            </NButton>
          </form>
        </NTabPane>

        <NTabPane name="register" tab="注册">
          <form @submit.prevent="doRegister" style="display:flex;flex-direction:column;gap:8px;padding-top:4px;">
            <div style="text-align:center;">
              <NText depth="3" style="font-size:0.75rem;display:block;margin-bottom:4px;">头像</NText>
              <div style="width:90px;margin:0 auto;">
                <UploadImage :onUploaded="onAvatarUploaded" />
              </div>
            </div>
            <NInput v-model:value="registerForm.userId" placeholder="学号 *" size="medium" round @keyup.enter="doRegister">
              <template #prefix><NIcon :component="IdCardOutline" /></template>
            </NInput>
            <NInput v-model:value="registerForm.realName" placeholder="真实姓名 *" size="medium" round @keyup.enter="doRegister">
              <template #prefix><NIcon :component="PersonOutline" /></template>
            </NInput>
            <NInput v-model:value="registerForm.username" placeholder="用户名 *" size="medium" round @keyup.enter="doRegister">
              <template #prefix><NIcon :component="PersonOutline" /></template>
            </NInput>
            <div style="display:flex;gap:8px;">
              <NInput v-model:value="registerForm.password" type="password" placeholder="密码 *" size="medium" round @keyup.enter="doRegister" style="flex:1;">
                <template #prefix><NIcon :component="LockClosedOutline" /></template>
              </NInput>
              <NInput v-model:value="registerForm.confirmPassword" type="password" placeholder="确认密码 *" size="medium" round @keyup.enter="doRegister" style="flex:1;">
                <template #prefix><NIcon :component="LockClosedOutline" /></template>
              </NInput>
            </div>
            <div style="display:flex;gap:8px;">
              <NInput v-model:value="registerForm.phone" placeholder="手机号" size="medium" round @keyup.enter="doRegister" style="flex:1;">
                <template #prefix><NIcon :component="CallOutline" /></template>
              </NInput>
              <NInput v-model:value="registerForm.email" placeholder="邮箱" size="medium" round @keyup.enter="doRegister" style="flex:1;">
                <template #prefix><NIcon :component="MailOutline" /></template>
              </NInput>
            </div>
            <NButton type="primary" :size="'medium'" round :loading="loading" @click="doRegister" block native-type="submit">
              注 册
            </NButton>
          </form>
        </NTabPane>
      </NTabs>

      <!-- Divider -->
      <div class="card-divider"></div>

      <!-- Footer -->
      <div class="card-footer">
        <NText depth="3" class="footer-text">
          管理员请
          <NButton text tag="a" href="/admin-login" class="footer-link">前往管理员登录</NButton>
        </NText>
      </div>
    </NCard>
  </div>
</template>

<style scoped>
/* ========== Page Container ========== */
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  overflow: hidden;
  background: var(--color-bg);
  padding: 20px;
}

/* ========== Background Decorations ========== */
.login-bg {
  position: absolute; inset: 0; overflow: hidden; pointer-events: none;
}
.bg-circle {
  position: absolute; border-radius: 50%; opacity: 0.10;
  animation: float 12s ease-in-out infinite;
}
.c1 { width: 400px; height: 400px; background: var(--color-primary); top: -100px; right: -100px; animation-delay: 0s; }
.c2 { width: 300px; height: 300px; background: var(--color-accent); bottom: -80px; left: -80px; animation-delay: 2s; }
.c3 { width: 200px; height: 200px; background: var(--color-primary); top: 45%; left: 55%; animation-delay: 4s; }

@keyframes float {
  0%, 100% { transform: translateY(0) scale(1); }
  50% { transform: translateY(-15px) scale(1.02); }
}

/* ========== Unified Card ========== */
.unified-card {
  width: 100%;
  max-width: 420px;
  position: relative;
  z-index: 1;
  border-radius: 20px !important;
  animation: fadeUp 0.6s ease-out;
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
  padding: 8px 0 12px;
}
.login-logo { font-size: 2.5rem; margin-bottom: 8px; }
.login-title {
  font-size: 1.75rem;
  font-weight: 700;
  color: var(--color-text);
  margin: 0 0 4px;
  font-family: var(--font-display);
}
.login-subtitle {
  font-size: 0.88rem;
  letter-spacing: 0.06em;
}

/* ========== Divider ========== */
.card-divider {
  height: 1px;
  background: var(--color-border-light);
  margin: 20px 0 12px;
}

/* ========== Card Footer ========== */
.card-footer {
  text-align: center;
  padding-bottom: 4px;
}
.forgot-tab-link {
  font-size: 0.85rem;
}
.footer-text {
  font-size: 0.85rem;
}
.footer-link {
  font-size: 0.85rem;
  font-weight: 600;
}

/* 注册头像上传区域紧凑化 */
:deep(.upload-zone) { height: 80px !important; }
:deep(.preview-wrap) { height: 80px !important; }
:deep(.upload-placeholder .n-icon) { font-size: 20px !important; }
:deep(.upload-placeholder .n-text) { font-size: 0.7rem !important; margin-top: 2px !important; }
</style>
