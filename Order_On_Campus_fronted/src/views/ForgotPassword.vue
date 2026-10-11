<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { NButton, NInput, NIcon, NCard, NText, NSelect, useMessage } from 'naive-ui'
import { IdCardOutline, PersonOutline, LockClosedOutline, KeyOutline } from '@vicons/ionicons5'
import { registerMsgHandlers } from '@/api/request'
import { authApi } from '@/api/auth'

const router = useRouter()
const msg = useMessage()

registerMsgHandlers({
  onError: (text) => msg.error(text),
  onSuccess: (text) => msg.success(text),
})

const form = ref({ userId: '', realName: '', newPassword: '', confirmPassword: '' })
const loading = ref(false)

// 已注册账号下拉（学号/工号 → 名字-角色），接口不可用时仍可手动输入
const accountOptions = ref([])
function roleLabel(role) {
  return role === 'system_admin' ? '系统管理员' : role === 'canteen_admin' ? '食堂管理员' : '普通用户'
}
onMounted(async () => {
  try {
    const res = await authApi.accounts()
    const list = Array.isArray(res.data) ? res.data : []
    accountOptions.value = list.map(a => ({
      label: `${a.userId}（${a.realName || a.username} - ${roleLabel(a.role)}）`,
      value: a.userId,
    }))
  } catch {
    accountOptions.value = []
  }
})

async function doReset() {
  if (!form.value.userId || !form.value.realName) {
    msg.warning('请填写学号/工号和真实姓名')
    return
  }
  if (!form.value.newPassword || form.value.newPassword.length < 6) {
    msg.warning('新密码长度不能少于6位')
    return
  }
  if (form.value.newPassword !== form.value.confirmPassword) {
    msg.warning('两次输入的新密码不一致')
    return
  }
  loading.value = true
  try {
    await authApi.forgotPassword({
      userId: form.value.userId,
      realName: form.value.realName,
      newPassword: form.value.newPassword,
    })
    msg.success('密码重置成功，请使用新密码登录')
    router.push('/login')
  } catch { /* 拦截器已自动提示 */ }
  finally { loading.value = false }
}
</script>

<template>
  <div class="forgot-page">
    <div class="forgot-bg">
      <div class="bg-circle c1"></div>
      <div class="bg-circle c2"></div>
      <div class="bg-circle c3"></div>
    </div>

    <NCard class="forgot-card" :bordered="true" size="large">
      <!-- Header -->
      <div class="card-header">
        <div class="forgot-logo">
          <NIcon size="28" :component="KeyOutline" />
        </div>
        <h1 class="forgot-title">找回密码</h1>
        <NText depth="3" class="forgot-subtitle">通过学号/工号和真实姓名验证身份后重置</NText>
      </div>

      <!-- Form -->
      <form @submit.prevent="doReset" style="display:flex;flex-direction:column;gap:16px;padding-top:8px;">
        <NSelect
          v-model:value="form.userId"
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
        <NInput v-model:value="form.realName" placeholder="真实姓名（身份验证）" size="large" round :disabled="loading" @keyup.enter="doReset">
          <template #prefix><NIcon :component="PersonOutline" /></template>
        </NInput>
        <NInput v-model:value="form.newPassword" type="password" placeholder="新密码（至少6位）" size="large" round :disabled="loading" @keyup.enter="doReset">
          <template #prefix><NIcon :component="LockClosedOutline" /></template>
        </NInput>
        <NInput v-model:value="form.confirmPassword" type="password" placeholder="确认新密码" size="large" round :disabled="loading" @keyup.enter="doReset">
          <template #prefix><NIcon :component="LockClosedOutline" /></template>
        </NInput>
        <NButton type="primary" size="large" round :loading="loading" @click="doReset" block native-type="submit">
          重置密码
        </NButton>
      </form>

      <!-- Footer -->
      <div class="card-footer">
        <NText depth="3" class="footer-text">
          <NButton text tag="a" href="/login" class="footer-link">返回学生登录</NButton>
          ·
          <NButton text tag="a" href="/admin-login" class="footer-link">管理员登录</NButton>
        </NText>
      </div>
    </NCard>
  </div>
</template>

<style scoped>
/* ========== Page Container ========== */
.forgot-page {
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
.forgot-bg {
  position: absolute; inset: 0; overflow: hidden; pointer-events: none;
}
.bg-circle {
  position: absolute; border-radius: 50%; opacity: 0.08;
  animation: float 12s ease-in-out infinite;
}
.c1 { width: 500px; height: 500px; background: var(--color-primary); top: -100px; left: -100px; animation-delay: 0s; }
.c2 { width: 350px; height: 350px; background: var(--color-accent); bottom: -50px; right: -80px; animation-delay: 2s; }
.c3 { width: 200px; height: 200px; background: var(--color-primary); top: 60%; left: 65%; animation-delay: 4s; }
@keyframes float {
  0%, 100% { transform: translateY(0) scale(1); }
  50% { transform: translateY(-20px) scale(1.02); }
}

/* ========== Card ========== */
.forgot-card {
  width: 100%;
  max-width: 420px;
  position: relative;
  z-index: 1;
  border-radius: 20px !important;
  animation: fadeUp 0.6s ease-out;
  overflow: visible;
}
@keyframes fadeUp {
  from { opacity: 0; transform: translateY(24px); }
  to { opacity: 1; transform: translateY(0); }
}
.card-header { text-align: center; padding: 8px 0 20px; }
.forgot-logo {
  width: 60px; height: 60px;
  background: var(--color-primary-soft);
  border-radius: 16px;
  display: flex; align-items: center; justify-content: center;
  margin: 0 auto 16px;
  color: var(--color-primary);
}
.forgot-title {
  font-size: 1.5rem; font-weight: 700;
  color: var(--color-text); margin: 0 0 4px;
  font-family: var(--font-display);
}
.forgot-subtitle { font-size: 0.88rem; letter-spacing: 0.03em; }
.card-footer {
  text-align: center;
  padding-top: 16px;
}
.footer-text { font-size: 0.85rem; }
.footer-link { font-size: 0.85rem; }
</style>
