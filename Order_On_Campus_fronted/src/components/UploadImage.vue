<script setup>
import { ref } from 'vue'
import { NButton, NIcon, NText, NSpin } from 'naive-ui'
import { ImageOutline, CloseCircleOutline, CloudUploadOutline } from '@vicons/ionicons5'
import { uploadApi } from '@/api/upload'

const props = defineProps({
  /** 当前图片 URL（编辑时回显） */
  currentImage: { type: String, default: '' },
  /** 上传成功后回调，返回 { url, filename } */
  onUploaded: { type: Function },
})

const uploading = ref(false)
const previewUrl = ref(props.currentImage || '')
const fileInput = ref(null)

/** 选择文件后自动上传 */
async function handleFileChange(e) {
  const file = e.target.files?.[0]
  if (!file) return

  // 校验文件类型
  if (!file.type.startsWith('image/')) return
  // 校验文件大小（最大 5MB）
  if (file.size > 5 * 1024 * 1024) return

  uploading.value = true
  try {
    const result = await uploadApi.uploadImage(file)
    previewUrl.value = result.url
    if (props.onUploaded) props.onUploaded(result)
  } catch {} finally {
    uploading.value = false
    // 清空 input 以便重复选同一文件
    if (fileInput.value) fileInput.value.value = ''
  }
}

/** 清除已选图片 */
function clearImage() {
  previewUrl.value = ''
  if (props.onUploaded) props.onUploaded({ url: '', filename: '' })
}

/** 从父组件重置预览（当表单填充已有数据时） */
function setPreview(url) {
  previewUrl.value = url || ''
}

/** 触发文件选择器 */
function triggerFileInput() {
  fileInput.value?.click()
}

defineExpose({ setPreview })
</script>

<template>
  <div class="upload-image">
    <!-- 预览区 -->
    <div v-if="previewUrl" class="preview-wrap">
      <img :src="previewUrl" class="preview-img" />
      <button class="clear-btn" @click="clearImage" :disabled="uploading">
        <NIcon :component="CloseCircleOutline" size="18" />
      </button>
    </div>

    <!-- 上传区 -->
    <div v-else class="upload-zone" @click="triggerFileInput">
      <NSpin :show="uploading" size="small">
        <div class="upload-placeholder">
          <NIcon :component="uploading ? CloudUploadOutline : ImageOutline" size="28" />
          <NText depth="3" style="font-size:0.85rem;margin-top:4px;">
            {{ uploading ? '上传中...' : '点击选择图片' }}
          </NText>
        </div>
      </NSpin>
    </div>

    <!-- 隐藏的文件选择器 -->
    <input
      ref="fileInput"
      type="file"
      accept="image/*"
      style="display:none"
      @change="handleFileChange"
    />
  </div>
</template>

<style scoped>
.upload-image { width: 100%; }
.preview-wrap {
  position: relative; width: 100%; height: 140px;
  border-radius: var(--radius-md); overflow: hidden;
  border: 1px solid var(--color-border-light);
}
.preview-img { width: 100%; height: 100%; object-fit: cover; }
.clear-btn {
  position: absolute; top: 6px; right: 6px;
  width: 28px; height: 28px; border-radius: 50%;
  border: none; background: rgba(0,0,0,0.5);
  color: #fff; cursor: pointer; display: flex;
  align-items: center; justify-content: center;
  transition: background .2s;
}
.clear-btn:hover { background: rgba(0,0,0,0.7); }
.clear-btn:disabled { opacity: 0.5; cursor: not-allowed; }

.upload-zone {
  width: 100%; height: 120px;
  border: 2px dashed var(--color-border);
  border-radius: var(--radius-md);
  display: flex; align-items: center; justify-content: center;
  cursor: pointer; transition: all .2s;
  background: var(--color-bg);
}
.upload-zone:hover {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
}
.upload-placeholder {
  display: flex; flex-direction: column;
  align-items: center; gap: 2px;
  color: var(--color-text-soft);
}
</style>
