<script setup>
import { ref, onMounted } from 'vue'
import { useUserStore } from '@/store/user'
import { authApi } from '@/api/auth'
import { NCard, NInput, NButton, NTag, NDivider, NSpin, useMessage } from 'naive-ui'
import { SaveOutline, KeyOutline, CameraOutline } from '@vicons/ionicons5'
import UploadImage from '@/components/UploadImage.vue'

const user = useUserStore()
const msg = useMessage()

const loading = ref(true)
const saving = ref(false)
const changingPwd = ref(false)
const showAvatarInput = ref(false)

const form = ref({
  realName: '',
  username: '',
  phone: '',
  email: '',
  avatar: '',
})

const pwd = ref({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

const roleText = { student: '学生', canteen_admin: '食堂管理员', system_admin: '系统管理员' }

async function loadProfile() {
  loading.value = true
  try {
    const res = await authApi.getMe()
    const data = res.data || res
    form.value = {
      realName: data.realName || '',
      username: data.username || '',
      phone: data.phone || '',
      email: data.email || '',
      avatar: data.avatar || '',
    }
  } catch (e) {
    msg.error('加载个人信息失败')
  } finally {
    loading.value = false
  }
}

async function saveProfile() {
  saving.value = true
  try {
    const res = await authApi.updateMyProfile(form.value)
    if (res.code === 200) {
      msg.success('保存成功')
      // 更新 store 中的 profile
      user.profile = { ...user.profile, ...form.value }
      localStorage.setItem('profile', JSON.stringify(user.profile))
    } else {
      msg.error(res.msg || '保存失败')
    }
  } catch (e) {
    msg.error('保存失败')
  } finally {
    saving.value = false
  }
}

async function changePassword() {
  if (!pwd.value.oldPassword || !pwd.value.newPassword) {
    msg.warning('请填写完整密码信息')
    return
  }
  if (pwd.value.newPassword !== pwd.value.confirmPassword) {
    msg.error('两次输入的新密码不一致')
    return
  }
  if (pwd.value.newPassword.length < 6) {
    msg.error('新密码长度不能少于6位')
    return
  }
  changingPwd.value = true
  try {
    const res = await authApi.changeMyPassword({
      oldPassword: pwd.value.oldPassword,
      newPassword: pwd.value.newPassword,
    })
    if (res.code === 200) {
      msg.success('密码修改成功，请重新登录')
      pwd.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
      await user.logout()
      window.location.href = '/login'
    } else {
      msg.error(res.msg || '密码修改失败')
    }
  } catch (e) {
    msg.error('密码修改失败')
  } finally {
    changingPwd.value = false
  }
}

function onAvatarUploaded(result) {
  form.value.avatar = result.url
  showAvatarInput.value = false
}

onMounted(loadProfile)
</script>

<template>
  <div class="profile-page">
    <div class="profile-container">
      <h1 class="page-title">个人设置</h1>

      <NSpin :show="loading">
        <!-- 头像区域 -->
        <NCard class="profile-card" :bordered="false">
          <div class="avatar-section">
            <div class="avatar-wrapper" @click="showAvatarInput = true">
              <div class="avatar-circle">
                <img v-if="form.avatar" :src="form.avatar" alt="头像" class="avatar-img" />
                <span v-else class="avatar-letter">{{ form.realName?.[0] || '?' }}</span>
              </div>
              <div class="avatar-overlay">
                <NIcon :component="CameraOutline" size="20" color="#fff" />
              </div>
            </div>
            <div class="avatar-info">
              <div class="avatar-name">{{ user.profile?.realName || '用户' }}</div>
              <div class="avatar-meta">
                <NTag :type="user.isSystemAdmin ? 'error' : user.isCanteenAdmin ? 'warning' : 'success'" size="small" round>
                  {{ roleText[user.role] || user.role }}
                </NTag>
                <span class="avatar-id">{{ user.profile?.userId }}</span>
              </div>
            </div>
          </div>
          <div v-if="showAvatarInput" style="margin-top: 12px;">
            <UploadImage :current-image="form.avatar" :on-uploaded="onAvatarUploaded" />
          </div>
        </NCard>

        <!-- 基本信息 -->
        <NCard title="基本信息" class="profile-card" :bordered="false">
          <div class="form-grid">
            <div class="form-group">
              <label class="form-label">学号 / 工号</label>
              <NInput :value="user.profile?.userId" disabled size="large" />
            </div>
            <div class="form-group">
              <label class="form-label">用户名</label>
              <NInput v-model:value="form.username" placeholder="用户名" size="large" />
            </div>
            <div class="form-group">
              <label class="form-label">真实姓名</label>
              <NInput v-model:value="form.realName" placeholder="真实姓名" size="large" />
            </div>
            <div class="form-group">
              <label class="form-label">角色</label>
              <NInput :value="roleText[user.role] || user.role" disabled size="large" />
            </div>
            <div class="form-group">
              <label class="form-label">手机号</label>
              <NInput v-model:value="form.phone" placeholder="手机号" size="large" />
            </div>
            <div class="form-group">
              <label class="form-label">邮箱</label>
              <NInput v-model:value="form.email" placeholder="邮箱" size="large" />
            </div>
          </div>
          <div style="margin-top: 20px; text-align: right;">
            <NButton type="primary" size="large" round :loading="saving" @click="saveProfile">
              <template #icon><NIcon :component="SaveOutline" /></template>
              保存修改
            </NButton>
          </div>
        </NCard>

        <!-- 修改密码 -->
        <NCard title="修改密码" class="profile-card" :bordered="false">
          <div class="form-grid">
            <div class="form-group">
              <label class="form-label">当前密码</label>
              <NInput v-model:value="pwd.oldPassword" type="password" show-password-on="click" placeholder="请输入当前密码" size="large" />
            </div>
            <div class="form-group">
              <label class="form-label">新密码</label>
              <NInput v-model:value="pwd.newPassword" type="password" show-password-on="click" placeholder="至少6位" size="large" />
            </div>
            <div class="form-group">
              <label class="form-label">确认新密码</label>
              <NInput v-model:value="pwd.confirmPassword" type="password" show-password-on="click" placeholder="再次输入新密码" size="large" />
            </div>
          </div>
          <div style="margin-top: 20px; text-align: right;">
            <NButton type="warning" size="large" round :loading="changingPwd" @click="changePassword">
              <template #icon><NIcon :component="KeyOutline" /></template>
              修改密码
            </NButton>
          </div>
        </NCard>
      </NSpin>
    </div>
  </div>
</template>

<style scoped>
.profile-page {
  padding: 32px 20px;
  max-width: 1200px;
  margin: 0 auto;
  width: 100%;
}

.page-title {
  font-size: 1.6rem;
  font-weight: 700;
  color: var(--color-text);
  margin: 0 0 24px;
}

.profile-card {
  border-radius: var(--radius-lg) !important;
  margin-bottom: 20px;
  background: var(--color-surface) !important;
}

.avatar-section {
  display: flex;
  align-items: center;
  gap: 20px;
}

.avatar-wrapper {
  position: relative;
  cursor: pointer;
  flex-shrink: 0;
}

.avatar-circle {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--color-primary), #5A96D4);
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.avatar-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-letter {
  color: #fff;
  font-size: 1.8rem;
  font-weight: 700;
}

.avatar-overlay {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  background: rgba(0,0,0,0.35);
  display: flex;
  align-items: center;
  justify-content: center;
  opacity: 0;
  transition: opacity .2s;
}

.avatar-wrapper:hover .avatar-overlay {
  opacity: 1;
}

.avatar-info {
  flex: 1;
  min-width: 0;
}

.avatar-name {
  font-size: 1.25rem;
  font-weight: 700;
  color: var(--color-text);
  margin-bottom: 4px;
}

.avatar-meta {
  display: flex;
  align-items: center;
  gap: 8px;
}

.avatar-id {
  font-size: 0.8rem;
  color: var(--color-text-soft);
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.form-label {
  font-size: 0.8rem;
  color: var(--color-text-soft);
  font-weight: 500;
  letter-spacing: 0.3px;
}

@media (max-width: 600px) {
  .form-grid {
    grid-template-columns: 1fr;
  }
  .profile-page {
    padding: 16px 12px;
  }
}
</style>
