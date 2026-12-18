<script setup lang="ts">
import { onBeforeUnmount, reactive, ref } from 'vue'
import type { UploadRawFile } from 'element-plus'
import { Minus, Plus, RotateCcw, RotateCw, Upload } from 'lucide-vue-next'
import { VueCropper } from 'vue-cropper'
import 'vue-cropper/dist/index.css'
import AppButton from '@/components/app/AppButton.vue'
import { uploadAvatar, type UserAvatarResponse } from '@/api/system/user'
import { useUserStore } from '@/stores/user'
import modal from '@/utils/modal'

defineOptions({ name: 'ProfileUserAvatar' })

interface CropperInstance {
  refresh: () => void
  rotateLeft: () => void
  rotateRight: () => void
  changeScale: (num: number) => void
  getCropBlob: (callback: (data: Blob) => void) => void
}

interface PreviewState {
  url?: string
  img?: Record<string, string>
}

const userStore = useUserStore()
const cropperRef = ref<CropperInstance | null>(null)
const open = ref(false)
const visible = ref(false)
const uploading = ref(false)
const previews = ref<PreviewState>({})

const options = reactive({
  img: userStore.avatar,
  autoCrop: true,
  autoCropWidth: 200,
  autoCropHeight: 200,
  fixedBox: true,
  outputType: 'png',
  filename: 'avatar',
})

let resizeTimer: ReturnType<typeof setTimeout> | null = null

function refresh(): void {
  cropperRef.value?.refresh()
}

function handleResize(): void {
  if (resizeTimer) {
    clearTimeout(resizeTimer)
  }
  resizeTimer = setTimeout(() => {
    resizeTimer = null
    refresh()
  }, 100)
}

function editCropper(): void {
  open.value = true
}

function modalOpened(): void {
  visible.value = true
  window.addEventListener('resize', handleResize)
}

function closeDialog(): void {
  options.img = userStore.avatar
  visible.value = false
  window.removeEventListener('resize', handleResize)
  if (resizeTimer) {
    clearTimeout(resizeTimer)
    resizeTimer = null
  }
}

function realTime(data: PreviewState): void {
  previews.value = data
}

function rotateLeft(): void {
  cropperRef.value?.rotateLeft()
}

function rotateRight(): void {
  cropperRef.value?.rotateRight()
}

function changeScale(num: number): void {
  const value = num || 1
  cropperRef.value?.changeScale(value)
}

function beforeUpload(file: UploadRawFile): boolean {
  if (!file.type.startsWith('image/')) {
    modal.msgError('文件格式错误，请上传图片类型,如：JPG，PNG后缀的文件。')
    return false
  }
  const reader = new FileReader()
  reader.onload = () => {
    options.img = typeof reader.result === 'string' ? reader.result : options.img
    options.filename = file.name
  }
  reader.readAsDataURL(file)
  return false
}

async function uploadImg(): Promise<void> {
  if (!cropperRef.value || uploading.value) return
  cropperRef.value.getCropBlob((data) => {
    const formData = new FormData()
    formData.append('avatarfile', data, options.filename)
    uploading.value = true
    uploadAvatar(formData)
      .then((response: UserAvatarResponse) => {
        open.value = false
        const baseUrl = import.meta.env.VITE_APP_BASE_API ?? ''
        const nextAvatar = response.imgUrl ? `${baseUrl}${response.imgUrl}` : userStore.avatar
        options.img = nextAvatar
        userStore.avatar = nextAvatar
        modal.msgSuccess('修改成功')
        visible.value = false
      })
      .catch((error) => {
        console.warn('[system/profile] 上传头像失败', error)
      })
      .finally(() => {
        uploading.value = false
      })
  })
}

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  if (resizeTimer) {
    clearTimeout(resizeTimer)
    resizeTimer = null
  }
})
</script>

<template>
  <div class="user-avatar">
    <button
      type="button"
      class="user-info-head"
      title="点击上传头像"
      aria-label="点击上传头像"
      @click="editCropper"
    >
      <img :src="options.img" class="user-info-head__img" alt="用户头像" />
      <span class="user-info-head__mask">更换头像</span>
    </button>

    <el-dialog
      v-model="open"
      title="修改头像"
      width="800px"
      append-to-body
      class="avatar-dialog"
      @opened="modalOpened"
      @close="closeDialog"
    >
      <el-row :gutter="16">
        <el-col :xs="24" :md="12" class="avatar-cropper-col">
          <div class="avatar-cropper-box">
            <vue-cropper
              v-if="visible"
              ref="cropperRef"
              :img="options.img"
              :info="true"
              :auto-crop="options.autoCrop"
              :auto-crop-width="options.autoCropWidth"
              :auto-crop-height="options.autoCropHeight"
              :fixed-box="options.fixedBox"
              :output-type="options.outputType"
              @real-time="realTime"
            />
          </div>
        </el-col>
        <el-col :xs="24" :md="12" class="avatar-preview-col">
          <div class="avatar-upload-preview">
            <img :src="previews.url" :style="previews.img" alt="头像预览" />
          </div>
        </el-col>
      </el-row>

      <div class="avatar-actions">
        <el-upload
          action="#"
          :show-file-list="false"
          :before-upload="beforeUpload"
        >
          <AppButton size="sm" variant="secondary">
            <template #icon>
              <Upload :size="14" />
            </template>
            选择
          </AppButton>
        </el-upload>
        <AppButton size="sm" variant="outline" title="放大" @click="changeScale(1)">
          <template #icon>
            <Plus :size="14" />
          </template>
        </AppButton>
        <AppButton size="sm" variant="outline" title="缩小" @click="changeScale(-1)">
          <template #icon>
            <Minus :size="14" />
          </template>
        </AppButton>
        <AppButton size="sm" variant="outline" title="向左旋转" @click="rotateLeft">
          <template #icon>
            <RotateCcw :size="14" />
          </template>
        </AppButton>
        <AppButton size="sm" variant="outline" title="向右旋转" @click="rotateRight">
          <template #icon>
            <RotateCw :size="14" />
          </template>
        </AppButton>
        <AppButton
          size="sm"
          variant="primary"
          :loading="uploading"
          class="avatar-actions__submit"
          @click="uploadImg"
        >
          提 交
        </AppButton>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.user-avatar {
  display: flex;
  justify-content: center;
}

.user-info-head {
  position: relative;
  width: 120px;
  height: 120px;
  padding: 0;
  overflow: hidden;
  cursor: pointer;
  background: var(--color-panel-secondary);
  border: 1px solid var(--color-border);
  border-radius: 50%;
}

.user-info-head__img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 50%;
}

.user-info-head__mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: var(--font-size-xs);
  color: #fff;
  background: rgb(0 0 0 / 48%);
  border-radius: 50%;
  opacity: 0;
  transition: opacity var(--transition-fast, 0.15s ease);
}

.user-info-head:hover .user-info-head__mask {
  opacity: 1;
}

.avatar-cropper-col,
.avatar-preview-col {
  height: 360px;
}

.avatar-cropper-box {
  width: 100%;
  height: 350px;
  overflow: hidden;
  background: var(--color-panel-secondary);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card, 10px);
}

.avatar-preview-col {
  display: flex;
  align-items: center;
  justify-content: center;
}

.avatar-upload-preview {
  position: relative;
  width: 200px;
  height: 200px;
  overflow: hidden;
  background: var(--color-panel-secondary);
  border-radius: 50%;
  box-shadow: 0 0 4px rgb(255 255 255 / 12%);
}

.avatar-upload-preview img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 8px;
  margin-top: 16px;
}

.avatar-actions__submit {
  margin-left: 8px;
}
</style>
