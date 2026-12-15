<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { UploadFile, UploadInstance, UploadRawFile } from 'element-plus'
import { getToken } from '@/utils/auth'
import modal from '@/utils/modal'

defineOptions({ name: 'FileUpload' })

interface FileItem {
  name: string
  url: string
  uid?: number
  status?: string
}

interface UploadResponse {
  code?: number
  fileName?: string
  msg?: string
  [key: string]: unknown
}

type FileUploadValue = string | FileItem | Array<string | FileItem>

const props = withDefaults(
  defineProps<{
    modelValue?: FileUploadValue
    value?: FileUploadValue
    action?: string
    data?: Record<string, unknown>
    limit?: number
    fileSize?: number
    fileType?: string[]
    isShowTip?: boolean
    disabled?: boolean
    drag?: boolean
  }>(),
  {
    modelValue: undefined,
    value: undefined,
    action: '/common/upload',
    data: () => ({}),
    limit: 5,
    fileSize: 5,
    fileType: () => ['doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt', 'pdf'],
    isShowTip: true,
    disabled: false,
    drag: true,
  }
)

const emit = defineEmits<{
  (e: 'input', value: string): void
  (e: 'update:value', value: string): void
  (e: 'update:modelValue', value: string): void
  (e: 'progress', payload: { percent: number; filename: string; file: UploadFile }): void
}>()

const baseUrl = import.meta.env.VITE_APP_BASE_API
const uploadRef = ref<UploadInstance>()
const uploadFileUrl = computed(() => baseUrl + props.action)
const headers = computed(() => ({
  Authorization: 'Bearer ' + (getToken() ?? ''),
}))
const showTip = computed(() => props.isShowTip && (props.fileType || props.fileSize))

const fileList = ref<FileItem[]>([])
const uploadList = ref<FileItem[]>([])
const number = ref(0)
const dragIndex = ref<number | null>(null)
const draggingIndex = ref<number | null>(null)

let tempUid = 1

function normalizeValue(val: FileUploadValue | undefined): FileItem[] {
  if (!val) {
    return []
  }
  let list: Array<string | FileItem>
  if (Array.isArray(val)) {
    list = val
  } else if (typeof val === 'string') {
    list = val.split(',')
  } else {
    list = [val]
  }
  return list
    .filter((item) => item !== '')
    .map((item) => {
      if (typeof item === 'string') {
        return { name: item, url: item, uid: new Date().getTime() + tempUid++ }
      }
      return { ...item, uid: item.uid ?? new Date().getTime() + tempUid++ }
    })
}

watch(
  () => props.modelValue ?? props.value,
  (val) => {
    fileList.value = normalizeValue(val)
  },
  { deep: true, immediate: true }
)

function handleBeforeUpload(file: UploadRawFile): boolean {
  if (props.fileType && props.fileType.length > 0) {
    const fileName = file.name.split('.')
    const fileExt = fileName[fileName.length - 1]
    if (!props.fileType.includes(fileExt)) {
      modal.msgError(`文件格式不正确，请上传${props.fileType.join('/')}格式文件!`)
      return false
    }
  }
  if (file.name.includes(',')) {
    modal.msgError('文件名不正确，不能包含英文逗号!')
    return false
  }
  if (props.fileSize) {
    const isLt = file.size / 1024 / 1024 < props.fileSize
    if (!isLt) {
      modal.msgError(`上传文件大小不能超过 ${props.fileSize} MB!`)
      return false
    }
  }
  modal.loading('正在上传文件，请稍候...')
  number.value++
  return true
}

function handleExceed(): void {
  modal.msgError(`上传文件数量不能超过 ${props.limit} 个!`)
}

function handleUploadError(): void {
  modal.msgError('上传文件失败，请重试')
  if (number.value > 0) {
    number.value--
  }
  modal.closeLoading()
}

function handleProgress(event: { percent?: number }, file: UploadFile): void {
  emit('progress', {
    percent: Math.round(event.percent ?? 0),
    filename: file.name ?? '',
    file,
  })
}

function uploadedSuccessfully(): void {
  if (number.value > 0 && uploadList.value.length === number.value) {
    fileList.value = fileList.value.concat(uploadList.value)
    uploadList.value = []
    number.value = 0
    emitValue()
    modal.closeLoading()
  }
}

function handleUploadSuccess(res: UploadResponse, file: UploadFile): void {
  if (res.code === 200) {
    const fileName = res.fileName ?? file.name ?? ''
    uploadList.value.push({ name: fileName, url: fileName })
    uploadedSuccessfully()
  } else {
    if (number.value > 0) {
      number.value--
    }
    modal.msgError(res.msg ?? '上传文件失败')
    uploadRef.value?.handleRemove(file)
    uploadedSuccessfully()
  }
}

function handleDelete(index: number): void {
  fileList.value.splice(index, 1)
  emitValue()
}

function getFileName(name: string): string {
  if (name.lastIndexOf('/') > -1) {
    return name.slice(name.lastIndexOf('/') + 1)
  }
  return name
}

function listToString(list: FileItem[], separator = ','): string {
  return list.map((item) => item.url).join(separator)
}

function emitValue(): void {
  const value = listToString(fileList.value)
  emit('input', value)
  emit('update:value', value)
  emit('update:modelValue', value)
}

function handleDragStart(index: number): void {
  if (!props.drag || props.disabled) {
    return
  }
  dragIndex.value = index
  draggingIndex.value = index
}

function handleDragOver(event: DragEvent): void {
  event.preventDefault()
}

function handleDrop(index: number): void {
  if (dragIndex.value === null || dragIndex.value === index) {
    draggingIndex.value = null
    return
  }
  const moved = fileList.value.splice(dragIndex.value, 1)[0]
  if (moved) {
    fileList.value.splice(index, 0, moved)
  }
  dragIndex.value = null
  draggingIndex.value = null
  emitValue()
}

function handleDragEnd(): void {
  dragIndex.value = null
  draggingIndex.value = null
}
</script>

<template>
  <div class="upload-file">
    <el-upload
      v-if="!disabled"
      ref="uploadRef"
      multiple
      :action="uploadFileUrl"
      :before-upload="handleBeforeUpload"
      :data="data"
      :limit="limit"
      :on-error="handleUploadError"
      :on-exceed="handleExceed"
      :on-progress="handleProgress"
      :on-success="handleUploadSuccess"
      :show-file-list="false"
      :headers="headers"
      class="upload-file-uploader"
    >
      <el-button type="primary">选取文件</el-button>
      <template v-if="showTip" #tip>
        <div class="el-upload__tip">
          请上传
          <template v-if="fileSize">
            大小不超过 <b class="upload-file-tip">{{ fileSize }}MB</b>
          </template>
          <template v-if="fileType && fileType.length > 0">
            格式为 <b class="upload-file-tip">{{ fileType.join('/') }}</b>
          </template>
          的文件
        </div>
      </template>
    </el-upload>

    <transition-group
      class="upload-file-list el-upload-list el-upload-list--text"
      name="el-fade-in-linear"
      tag="ul"
    >
      <li
        v-for="(file, index) in fileList"
        :key="file.uid ?? file.url + index"
        class="el-upload-list__item ele-upload-list__item-content"
        :class="{ 'file-upload-drag': draggingIndex === index }"
        :draggable="drag && !disabled"
        @dragstart="handleDragStart(index)"
        @dragover="handleDragOver"
        @drop="handleDrop(index)"
        @dragend="handleDragEnd"
      >
        <el-link :href="`${baseUrl}${file.url}`" :underline="false" target="_blank">
          <span class="el-icon-document">{{ getFileName(file.name) }}</span>
        </el-link>
        <div class="ele-upload-list__item-content-action">
          <el-link v-if="!disabled" type="danger" :underline="false" @click="handleDelete(index)">
            删除
          </el-link>
        </div>
      </li>
    </transition-group>
  </div>
</template>

<style scoped lang="scss">
.file-upload-drag {
  opacity: 0.5;
  background: var(--color-primary-soft);
}

.upload-file-tip {
  color: var(--color-danger);
}

.upload-file-uploader {
  margin-bottom: 5px;
}

.upload-file-list .el-upload-list__item {
  position: relative;
  line-height: 2;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  padding: 0 8px;
  margin-bottom: 10px;
}

.upload-file-list .ele-upload-list__item-content {
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: inherit;
}

.ele-upload-list__item-content-action .el-link {
  margin-right: 10px;
}
</style>
