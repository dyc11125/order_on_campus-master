<script setup>
import { NButton, NResult, NIcon } from 'naive-ui'
import { useRouter } from 'vue-router'
import { ArrowBackOutline } from '@vicons/ionicons5'
const router = useRouter()
</script>
<template>
  <div style="display:flex;align-items:center;justify-content:center;min-height:60vh;">
    <NResult status="404" title="页面未找到" description="您访问的页面不存在或已被移除">
      <template #footer>
        <NButton type="primary" round @click="router.push('/')">
          <template #icon><NIcon :component="ArrowBackOutline" /></template>返回首页
        </NButton>
      </template>
    </NResult>
  </div>
</template>
