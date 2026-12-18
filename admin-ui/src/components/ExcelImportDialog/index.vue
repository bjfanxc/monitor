<script setup lang="ts">
import { computed, ref } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type UploadFile,
  type UploadFiles,
  type UploadInstance,
  type UploadProgressEvent,
  type UploadRawFile,
  type UploadUserFile,
} from 'element-plus'
import { UploadCloud } from 'lucide-vue-next'
import { getToken } from '@/utils/auth'
import { download } from '@/utils/request'

defineOptions({ name: 'ExcelImportDialog' })

interface ImportResponse {
  code?: number
  msg?: string
  [key: string]: unknown
}

const props = withDefaults(
  defineProps<{
    title?: string
    action: string
    templateAction?: string
    templateFileName?: string
    updateSupportLabel?: string
    width?: string
  }>(),
  {
    title: '导入数据',
    templateAction: '',
    templateFileName: '',
    updateSupportLabel: '',
    width: '500px',
  }
)

const emit = defineEmits<{
  (e: 'success'): void
  (e: 'progress', payload: { percent: number; filename: string }): void
}>()

const baseUrl = import.meta.env.VITE_APP_BASE_API
const uploadRef = ref<UploadInstance>()
const open = ref(false)
const updateSupport = ref(false)
const isUploading = ref(false)
const fileList = ref<UploadUserFile[]>([])
let currentFile: UploadFile | null = null

const uploadUrl = computed(
  () => `${baseUrl}${props.action}?updateSupport=${updateSupport.value ? 1 : 0}`
)
const headers = computed(() => ({
  Authorization: 'Bearer ' + (getToken() ?? ''),
}))

function reset(): void {
  isUploading.value = false
  currentFile = null
  fileList.value = []
  updateSupport.value = false
  uploadRef.value?.clearFiles()
}

function openDialog(): void {
  reset()
  open.value = true
}

function handleClose(): void {
  reset()
}

function handleFileChange(uploadFile: UploadFile, uploadFiles: UploadFiles): void {
  currentFile = uploadFile
  const name = uploadFile.name ?? ''
  const isValid = name.endsWith('.xls') || name.endsWith('.xlsx')
  if (!isValid) {
    ElMessage.error('仅允许导入xls、xlsx格式文件!')
    fileList.value = uploadFiles.filter((item) => item.uid !== uploadFile.uid)
    if (currentFile === uploadFile) {
      currentFile = null
    }
  } else {
    fileList.value = uploadFiles
  }
}

function handleExceed(): void {
  ElMessage.warning('每次仅允许导入一个文件，请先移除已选择的文件')
}

function handleFileUploadProgress(event: UploadProgressEvent, uploadFile: UploadFile): void {
  isUploading.value = true
  emit('progress', { percent: event.percent ?? 0, filename: uploadFile.name ?? '' })
}

function handleFileSuccess(response: ImportResponse): void {
  open.value = false
  isUploading.value = false
  reset()
  const html = `<div class="el-message-box__message" style="white-space: pre-line;">${response.msg ?? ''}</div>`
  ElMessageBox.alert(html, '导入结果', {
    dangerouslyUseHTMLString: true,
    confirmButtonText: '确定',
  }).catch(() => {
    // 关闭弹窗时忽略取消异常
  })
  emit('success')
}

function handleFileError(): void {
  isUploading.value = false
  ElMessage.error('文件导入失败，请重试')
}

function handleBeforeUpload(file: UploadRawFile): boolean {
  const name = file.name ?? ''
  if (!name.endsWith('.xls') && !name.endsWith('.xlsx')) {
    ElMessage.error('仅允许导入xls、xlsx格式文件!')
    return false
  }
  return true
}

function importTemplate(): void {
  if (!props.templateAction) {
    return
  }
  const prefix = props.templateFileName || 'import_template'
  download(props.templateAction, {}, `${prefix}_${Date.now()}.xlsx`)
}

function submitFileForm(): void {
  if (!currentFile) {
    ElMessage.warning('请先选择要导入的文件')
    return
  }
  isUploading.value = true
  uploadRef.value?.submit()
}

defineExpose({ open: openDialog, reset })
</script>

<template>
  <div>
    <el-dialog
      v-model="open"
      :title="props.title"
      :width="props.width"
      :close-on-click-modal="false"
      append-to-body
      @close="handleClose"
    >
      <el-upload
        ref="uploadRef"
        v-model:file-list="fileList"
        :action="uploadUrl"
        :auto-upload="false"
        :limit="1"
        accept=".xlsx, .xls"
        drag
        :headers="headers"
        :disabled="isUploading"
        :on-change="handleFileChange"
        :on-exceed="handleExceed"
        :on-progress="handleFileUploadProgress"
        :on-success="handleFileSuccess"
        :on-error="handleFileError"
        :before-upload="handleBeforeUpload"
      >
        <UploadCloud :size="40" class="upload-icon" />
        <div class="el-upload__text">将文件拖到此处，或<em>点击上传</em></div>
        <template #tip>
          <div class="el-upload__tip text-center">
            <div v-if="props.updateSupportLabel" class="el-upload__tip">
              <el-checkbox v-model="updateSupport">{{ props.updateSupportLabel }}</el-checkbox>
            </div>
            <span>仅允许导入xls、xlsx格式文件。</span>
            <el-link
              v-if="props.templateAction"
              type="primary"
              :underline="false"
              class="template-link"
              @click.prevent="importTemplate"
            >
              下载模板
            </el-link>
          </div>
        </template>
      </el-upload>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="isUploading" @click="submitFileForm">确 定</el-button>
          <el-button @click="open = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.upload-icon {
  margin-bottom: 8px;
  color: var(--color-muted);
}

.text-center {
  text-align: center;
}

.template-link {
  margin-left: 4px;
  font-size: var(--font-size-xs);
  vertical-align: baseline;
}
</style>
