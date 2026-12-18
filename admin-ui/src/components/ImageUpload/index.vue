<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type {
  UploadFile,
  UploadInstance,
  UploadProgressEvent,
  UploadRawFile,
  UploadUserFile,
} from 'element-plus'
import { Plus } from 'lucide-vue-next'
import { getToken } from '@/utils/auth'
import { isExternal } from '@/utils/validate'
import modal from '@/utils/modal'

defineOptions({ name: 'ImageUpload' })

type ImageUploadValue = string | string[] | Array<string | Record<string, unknown>> | undefined

interface ImageItem {
  name: string
  url: string
  uid?: number
  status?: string
  [key: string]: unknown
}

interface UploadResponse {
  code?: number
  fileName?: string
  msg?: string
  [key: string]: unknown
}

const props = withDefaults(
  defineProps<{
    modelValue?: ImageUploadValue
    value?: ImageUploadValue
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
    fileType: () => ['png', 'jpg', 'jpeg'],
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
const uploadImgUrl = computed(() => baseUrl + props.action)
const headers = computed(() => ({
  Authorization: 'Bearer ' + (getToken() ?? ''),
}))
const showTip = computed(() => props.isShowTip && Boolean(props.fileType || props.fileSize))

const number = ref(0)
const uploadList = ref<ImageItem[]>([])
const dialogImageUrl = ref('')
const dialogVisible = ref(false)
const fileList = ref<UploadUserFile[]>([])

const wrapperRef = ref<HTMLElement | null>(null)
let listObserver: MutationObserver | null = null
let dragIndex: number | null = null
let listElement: HTMLElement | null = null

function resetUploadQueue(): void {
  number.value = 0
  uploadList.value = []
}

function normalizeValue(val: ImageUploadValue | undefined): UploadUserFile[] {
  if (!val) {
    return []
  }
  const list: Array<string | Record<string, unknown>> = Array.isArray(val) ? val : String(val).split(',')
  return list.map((raw) => {
    const item: Record<string, unknown> =
      typeof raw === 'string'
        ? raw.indexOf(baseUrl) === -1 && !isExternal(raw)
          ? { name: baseUrl + raw, url: baseUrl + raw }
          : { name: raw, url: raw }
        : raw
    return item as UploadUserFile
  })
}

watch(
  () => props.modelValue ?? props.value,
  (val) => {
    fileList.value = normalizeValue(val)
  },
  { deep: true, immediate: true }
)

function emitValue(list: UploadUserFile[]): void {
  const value = listToString(list)
  emit('input', value)
  emit('update:value', value)
  emit('update:modelValue', value)
}

function listToString(list: Array<Record<string, unknown>>, separator = ','): string {
  let strs = ''
  for (const item of list) {
    const url = typeof item.url === 'string' ? item.url : ''
    if (url) {
      strs += url.replace(baseUrl, '') + separator
    }
  }
  return strs !== '' ? strs.substring(0, strs.length - 1) : ''
}

function handleBeforeUpload(file: UploadRawFile): boolean {
  let isImg = false
  if (props.fileType.length) {
    let fileExtension = ''
    if (file.name.lastIndexOf('.') > -1) {
      fileExtension = file.name.slice(file.name.lastIndexOf('.') + 1)
    }
    isImg = props.fileType.some((type) => {
      if (file.type.indexOf(type) > -1) return true
      if (fileExtension && fileExtension.indexOf(type) > -1) return true
      return false
    })
  } else {
    isImg = file.type.indexOf('image') > -1
  }

  if (!isImg) {
    modal.msgError(`文件格式不正确，请上传${props.fileType.join('/')}图片格式文件!`)
    return false
  }
  if (file.name.includes(',')) {
    modal.msgError('文件名不正确，不能包含英文逗号!')
    return false
  }
  if (props.fileSize) {
    const isLt = file.size / 1024 / 1024 < props.fileSize
    if (!isLt) {
      modal.msgError(`上传头像图片大小不能超过 ${props.fileSize} MB!`)
      return false
    }
  }
  modal.loading('正在上传图片，请稍候...')
  number.value++
  return true
}

function handleProgress(event: UploadProgressEvent, file: UploadFile): void {
  emit('progress', { percent: event.percent ?? 0, filename: file.name, file })
}

function handleExceed(): void {
  modal.msgError(`上传文件数量不能超过 ${props.limit} 个!`)
}

function handleUploadSuccess(res: UploadResponse, file: UploadFile): void {
  if (res.code === 200) {
    uploadList.value.push({ name: res.fileName ?? '', url: res.fileName ?? '' })
    uploadedSuccessfully()
  } else {
    number.value = Math.max(0, number.value - 1)
    modal.closeLoading()
    modal.msgError(res.msg ?? '上传图片失败')
    uploadRef.value?.handleRemove(file)
    uploadedSuccessfully()
  }
}

function handleDelete(file: UploadFile): void {
  const findex = fileList.value.findIndex((item) => item.name === file.name)
  if (findex > -1) {
    fileList.value.splice(findex, 1)
    emitValue(fileList.value)
  }
  scheduleDragSetup()
}

function handleUploadError(): void {
  number.value = Math.max(0, number.value - 1)
  if (number.value === 0) {
    resetUploadQueue()
  }
  modal.msgError('上传图片失败，请重试')
  modal.closeLoading()
}

function uploadedSuccessfully(): void {
  if (number.value > 0 && uploadList.value.length === number.value) {
    fileList.value = fileList.value.concat(uploadList.value as UploadUserFile[])
    uploadList.value = []
    number.value = 0
    emitValue(fileList.value)
    modal.closeLoading()
  }
}

function handlePictureCardPreview(file: UploadFile): void {
  dialogImageUrl.value = file.url ?? ''
  dialogVisible.value = true
}

// 使用原生 HTML5 拖拽替代 sortablejs，保持原 drag 属性与排序后触发 input 的行为
function syncDraggable(): void {
  if (!listElement) {
    return
  }
  listElement.querySelectorAll<HTMLElement>('.el-upload-list__item').forEach((item) => {
    if (item.getAttribute('draggable') !== 'true') {
      item.setAttribute('draggable', 'true')
    }
  })
}

function findItemIndex(target: EventTarget | null): number {
  if (!listElement) {
    return -1
  }
  const element = target instanceof Element ? target.closest<HTMLElement>('.el-upload-list__item') : null
  if (!element || !listElement.contains(element)) {
    return -1
  }
  return Array.from(listElement.querySelectorAll<HTMLElement>('.el-upload-list__item')).indexOf(element)
}

function handleDragStart(event: DragEvent): void {
  dragIndex = findItemIndex(event.target)
  if (dragIndex > -1 && event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
  }
}

function handleDragOver(event: DragEvent): void {
  if (dragIndex !== null && dragIndex > -1) {
    event.preventDefault()
    if (event.dataTransfer) {
      event.dataTransfer.dropEffect = 'move'
    }
  }
}

function handleDrop(event: DragEvent): void {
  if (dragIndex === null || dragIndex < 0) {
    return
  }
  event.preventDefault()
  const newIndex = findItemIndex(event.target)
  if (newIndex > -1 && newIndex !== dragIndex) {
    const [movedItem] = fileList.value.splice(dragIndex, 1)
    if (movedItem) {
      fileList.value.splice(newIndex, 0, movedItem)
      emitValue(fileList.value)
    }
  }
  dragIndex = null
}

function handleDragEnd(): void {
  dragIndex = null
}

function scheduleDragSetup(): void {
  if (!props.drag || props.disabled) {
    return
  }
  void nextTick(() => {
    syncDraggable()
    if (listObserver && listElement) {
      listObserver.disconnect()
      listObserver.observe(listElement, { childList: true, subtree: true })
    }
  })
}

function setupDragSort(): void {
  if (!props.drag || props.disabled) {
    return
  }
  void nextTick(() => {
    const element = wrapperRef.value?.querySelector<HTMLElement>('.el-upload-list')
    if (!element) {
      return
    }
    listElement = element
    element.addEventListener('dragstart', handleDragStart)
    element.addEventListener('dragover', handleDragOver)
    element.addEventListener('drop', handleDrop)
    element.addEventListener('dragend', handleDragEnd)
    listObserver = new MutationObserver(() => {
      syncDraggable()
    })
    listObserver.observe(element, { childList: true, subtree: true })
    syncDraggable()
  })
}

function teardownDragSort(): void {
  listObserver?.disconnect()
  listObserver = null
  if (listElement) {
    listElement.removeEventListener('dragstart', handleDragStart)
    listElement.removeEventListener('dragover', handleDragOver)
    listElement.removeEventListener('drop', handleDrop)
    listElement.removeEventListener('dragend', handleDragEnd)
    listElement = null
  }
}

watch(
  () => [props.drag, props.disabled],
  ([drag, disabled]) => {
    teardownDragSort()
    if (drag && !disabled) {
      setupDragSort()
    }
  }
)

watch(
  () => fileList.value.length,
  () => {
    scheduleDragSetup()
  }
)

onMounted(() => {
  setupDragSort()
})

onBeforeUnmount(() => {
  teardownDragSort()
  modal.closeLoading()
})
</script>

<template>
  <div ref="wrapperRef" class="component-upload-image">
    <el-upload
      ref="uploadRef"
      :class="{ hide: fileList.length >= props.limit || props.disabled }"
      :action="uploadImgUrl"
      :data="props.data"
      :disabled="props.disabled"
      :file-list="fileList"
      :headers="headers"
      :limit="props.limit"
      list-type="picture-card"
      multiple
      :on-error="handleUploadError"
      :on-exceed="handleExceed"
      :on-preview="handlePictureCardPreview"
      :on-progress="handleProgress"
      :on-remove="handleDelete"
      :on-success="handleUploadSuccess"
      :before-upload="handleBeforeUpload"
      :show-file-list="true"
    >
      <Plus :size="22" />
    </el-upload>

    <div v-if="showTip && !props.disabled" class="el-upload__tip">
      请上传
      <template v-if="props.fileSize">
        大小不超过 <b class="upload-tip-warn">{{ props.fileSize }}MB</b>
      </template>
      <template v-if="props.fileType">
        格式为 <b class="upload-tip-warn">{{ props.fileType.join('/') }}</b>
      </template>
      的文件
    </div>

    <el-dialog v-model="dialogVisible" title="预览" width="800px" append-to-body>
      <img :src="dialogImageUrl" alt="预览图片" class="preview-image" />
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.component-upload-image {
  :deep(.hide .el-upload--picture-card) {
    display: none;
  }

  :deep(.el-upload-list--picture-card.is-disabled + .el-upload--picture-card) {
    display: none !important;
  }

  :deep(.el-upload-list__item) {
    cursor: grab;
  }

  :deep(.el-upload-list__item:active) {
    cursor: grabbing;
  }

  :deep(.el-list-enter-active),
  :deep(.el-list-leave-active) {
    transition: all 0s;
  }

  :deep(.el-list-enter),
  :deep(.el-list-leave-active) {
    opacity: 0;
    transform: translateY(0);
  }
}

.upload-tip-warn {
  color: var(--color-danger);
}

.preview-image {
  display: block;
  max-width: 100%;
  margin: 0 auto;
}
</style>
