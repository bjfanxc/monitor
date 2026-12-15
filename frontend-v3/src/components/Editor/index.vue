<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import axios from 'axios'
import { ElMessage } from 'element-plus'
import {
  AlignCenter,
  AlignJustify,
  AlignLeft,
  AlignRight,
  Bold,
  Code,
  Eraser,
  Image as ImageIcon,
  IndentDecrease,
  IndentIncrease,
  Italic,
  Link2,
  List,
  ListOrdered,
  Quote,
  Strikethrough,
  Underline,
  Video,
} from 'lucide-vue-next'
import { getToken } from '@/utils/auth'

defineOptions({ name: 'Editor' })

interface UploadResult {
  code?: number
  fileName?: string
  msg?: string
  [key: string]: unknown
}

interface SelectionRangeInfo {
  index: number
  length: number
}

interface EditorChangePayload {
  html: string
  text: string
  quill: {
    root: HTMLElement | null
    getText: () => string
    getLength: () => number
    getSelection: () => SelectionRangeInfo | null
    getContents: () => { ops: Array<{ insert: string }> }
  }
}

const props = withDefaults(
  defineProps<{
    value?: string
    modelValue?: string
    height?: number | null
    minHeight?: number | null
    readOnly?: boolean
    fileSize?: number
    type?: 'url' | 'base64'
  }>(),
  {
    value: '',
    modelValue: undefined,
    height: null,
    minHeight: null,
    readOnly: false,
    fileSize: 5,
    type: 'url',
  }
)

const emit = defineEmits<{
  (e: 'input', html: string): void
  (e: 'update:modelValue', html: string): void
  (e: 'on-change', payload: EditorChangePayload): void
  (
    e: 'on-text-change',
    delta: Array<Record<string, unknown>> | null,
    oldDelta: Array<Record<string, unknown>> | null,
    source: string
  ): void
  (
    e: 'on-selection-change',
    range: SelectionRangeInfo | null,
    oldRange: SelectionRangeInfo | null,
    source: string
  ): void
  (e: 'on-editor-change', eventName: string, ...args: unknown[]): void
}>()

const baseUrl = import.meta.env.VITE_APP_BASE_API
const uploadUrl = computed(() => baseUrl + '/common/upload')
const authHeader = computed(() => 'Bearer ' + (getToken() ?? ''))

const editorRef = ref<HTMLElement | null>(null)
const imageInputRef = ref<HTMLInputElement | null>(null)
const currentValue = ref('')
const lastRange = ref<SelectionRangeInfo | null>(null)
const currentRange = ref<SelectionRangeInfo | null>(null)

const styles = computed<Record<string, string>>(() => {
  const style: Record<string, string> = {}
  if (props.minHeight) {
    style.minHeight = `${props.minHeight}px`
  }
  if (props.height) {
    style.height = `${props.height}px`
  }
  return style
})

const quillAdapter = computed(() => ({
  root: editorRef.value,
  getText: () => editorRef.value?.innerText ?? '',
  getLength: () => (editorRef.value?.innerText ?? '').length,
  getSelection: () => getSelectionInfo(),
  getContents: () => ({ ops: [{ insert: editorRef.value?.innerHTML ?? '' }] }),
}))

function escapeHtmlAttr(value: string): string {
  return value.replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

function getSelectionInfo(): SelectionRangeInfo | null {
  const editor = editorRef.value
  const selection = window.getSelection()
  if (!editor || !selection || selection.rangeCount === 0) {
    return null
  }
  const range = selection.getRangeAt(0)
  if (!editor.contains(range.commonAncestorContainer)) {
    return null
  }
  const preRange = range.cloneRange()
  preRange.selectNodeContents(editor)
  preRange.setEnd(range.startContainer, range.startOffset)
  return {
    index: preRange.toString().length,
    length: range.toString().length,
  }
}

function emitEditorEvents(html: string): void {
  const text = editorRef.value?.innerText ?? ''
  emit('input', html)
  emit('update:modelValue', html)
  emit('on-change', { html, text, quill: quillAdapter.value })
  emit('on-text-change', null, null, 'user')
  emit('on-editor-change', 'text-change', null, null, 'user')
}

function handleInput(): void {
  const html = editorRef.value?.innerHTML ?? ''
  currentValue.value = html
  emitEditorEvents(html)
}

function insertHtmlAtCaret(html: string): void {
  const editor = editorRef.value
  if (!editor || props.readOnly) {
    return
  }
  editor.focus()
  const selection = window.getSelection()
  if (selection && selection.rangeCount > 0 && editor.contains(selection.anchorNode)) {
    const range = selection.getRangeAt(0)
    range.deleteContents()
    const fragment = range.createContextualFragment(html)
    const lastNode = fragment.lastChild
    range.insertNode(fragment)
    if (lastNode) {
      const newRange = document.createRange()
      newRange.setStartAfter(lastNode)
      newRange.collapse(true)
      selection.removeAllRanges()
      selection.addRange(newRange)
    }
  } else {
    editor.insertAdjacentHTML('beforeend', html)
  }
  handleInput()
}

function exec(command: string, value?: string): void {
  if (props.readOnly) {
    return
  }
  editorRef.value?.focus()
  document.execCommand(command, false, value)
}

function setBlock(tag: string): void {
  if (props.readOnly) {
    return
  }
  const currentBlock = (document.queryCommandValue('formatBlock') || '').toLowerCase()
  const target = tag.toLowerCase()
  editorRef.value?.focus()
  document.execCommand('formatBlock', false, currentBlock === target ? '<p>' : `<${target}>`)
}

function handleFontSize(event: Event): void {
  const target = event.target as HTMLSelectElement
  exec('fontSize', target.value)
}

function handleBlock(event: Event): void {
  const target = event.target as HTMLSelectElement
  setBlock(target.value)
}

function handleForeColor(event: Event): void {
  const target = event.target as HTMLInputElement
  if (props.readOnly) return
  editorRef.value?.focus()
  document.execCommand('styleWithCSS', false, 'true')
  document.execCommand('foreColor', false, target.value)
}

function handleBackColor(event: Event): void {
  const target = event.target as HTMLInputElement
  if (props.readOnly) return
  editorRef.value?.focus()
  document.execCommand('styleWithCSS', false, 'true')
  document.execCommand('hiliteColor', false, target.value)
}

function handleClean(): void {
  if (props.readOnly) return
  editorRef.value?.focus()
  document.execCommand('removeFormat')
  document.execCommand('formatBlock', false, '<p>')
}

function handleLink(): void {
  if (props.readOnly) return
  const url = window.prompt('请输入链接地址:', '')
  if (url) {
    exec('createLink', url)
  }
}

function handleVideo(): void {
  if (props.readOnly) return
  const url = window.prompt('请输入视频地址:', '')
  if (url) {
    insertHtmlAtCaret(`<video src="${escapeHtmlAttr(url)}" controls style="max-width: 100%;"></video><p><br></p>`)
  }
}

function handleImageClick(): void {
  if (props.readOnly) return
  imageInputRef.value?.click()
}

function validateImageFile(file: File): boolean {
  const types = ['image/jpeg', 'image/jpg', 'image/png', 'image/svg']
  if (!types.includes(file.type)) {
    ElMessage.error('图片格式错误!')
    return false
  }
  if (props.fileSize) {
    const isLt = file.size / 1024 / 1024 < props.fileSize
    if (!isLt) {
      ElMessage.error(`上传文件大小不能超过 ${props.fileSize} MB!`)
      return false
    }
  }
  return true
}

function handleUploadSuccess(res: UploadResult): void {
  if (res.code === 200) {
    const url = baseUrl + (res.fileName ?? '')
    insertHtmlAtCaret(`<img src="${escapeHtmlAttr(url)}" alt="图片"><p><br></p>`)
  } else {
    ElMessage.error('图片插入失败')
  }
}

function handleUploadError(): void {
  ElMessage.error('图片插入失败')
}

function insertImage(file: File): void {
  if (!validateImageFile(file)) {
    return
  }
  if (props.type === 'base64') {
    const reader = new FileReader()
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        insertHtmlAtCaret(`<img src="${reader.result}" alt="${escapeHtmlAttr(file.name)}"><p><br></p>`)
      }
    }
    reader.onerror = () => {
      ElMessage.error('图片插入失败')
    }
    reader.readAsDataURL(file)
    return
  }
  const formData = new FormData()
  formData.append('file', file)
  axios
    .post<UploadResult>(uploadUrl.value, formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
        Authorization: authHeader.value,
      },
      timeout: 30000,
    })
    .then((res) => {
      handleUploadSuccess(res.data)
    })
    .catch(() => {
      handleUploadError()
    })
}

function handleImageInputChange(event: Event): void {
  const target = event.target as HTMLInputElement
  const file = target.files?.[0]
  if (file) {
    insertImage(file)
  }
  target.value = ''
}

function handlePasteCapture(e: ClipboardEvent): void {
  if (props.type !== 'url') {
    return
  }
  const legacyClipboard = (window as Window & { clipboardData?: DataTransfer }).clipboardData
  const clipboard = e.clipboardData || legacyClipboard
  if (clipboard && clipboard.items) {
    for (let i = 0; i < clipboard.items.length; i++) {
      const item = clipboard.items[i]
      if (item && item.type.indexOf('image') !== -1) {
        e.preventDefault()
        const file = item.getAsFile()
        if (file) {
          insertImage(file)
        }
      }
    }
  }
}

function handleSelectionEvent(): void {
  const info = getSelectionInfo()
  if (info && (info.index !== currentRange.value?.index || info.length !== currentRange.value?.length)) {
    const oldRange = lastRange.value
    lastRange.value = info
    currentRange.value = info
    emit('on-selection-change', info, oldRange, 'user')
    emit('on-editor-change', 'selection-change', info, oldRange, 'user')
  }
}

function handleDocumentSelectionChange(): void {
  handleSelectionEvent()
}

watch(
  () => props.modelValue ?? props.value,
  (val) => {
    const next = val ?? ''
    if (next !== currentValue.value) {
      currentValue.value = next
      if (editorRef.value) {
        editorRef.value.innerHTML = next
      }
    }
  }
)

watch(
  () => props.readOnly,
  (readOnly) => {
    if (editorRef.value) {
      editorRef.value.setAttribute('contenteditable', readOnly ? 'false' : 'true')
    }
  }
)

onMounted(() => {
  const initialValue = props.modelValue ?? props.value ?? ''
  currentValue.value = initialValue
  if (editorRef.value) {
    editorRef.value.innerHTML = initialValue
  }
  document.addEventListener('selectionchange', handleDocumentSelectionChange)
})

onBeforeUnmount(() => {
  document.removeEventListener('selectionchange', handleDocumentSelectionChange)
})
</script>

<template>
  <div class="editor-container">
    <input
      v-if="props.type === 'url'"
      ref="imageInputRef"
      type="file"
      accept="image/jpeg,image/jpg,image/png,image/svg"
      class="editor-upload-input"
      @change="handleImageInputChange"
    />
    <div v-if="!props.readOnly" class="editor-toolbar">
      <select class="toolbar-select" aria-label="字体大小" title="字体大小" @change="handleFontSize">
        <option value="3" selected>14px</option>
        <option value="2">10px</option>
        <option value="5">18px</option>
        <option value="7">32px</option>
      </select>
      <select class="toolbar-select" aria-label="标题" title="标题" @change="handleBlock">
        <option value="p" selected>文本</option>
        <option value="h1">标题1</option>
        <option value="h2">标题2</option>
        <option value="h3">标题3</option>
        <option value="h4">标题4</option>
        <option value="h5">标题5</option>
        <option value="h6">标题6</option>
      </select>
      <button type="button" class="toolbar-btn" title="加粗" aria-label="加粗" @click="exec('bold')">
        <Bold :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="斜体" aria-label="斜体" @click="exec('italic')">
        <Italic :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="下划线" aria-label="下划线" @click="exec('underline')">
        <Underline :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="删除线" aria-label="删除线" @click="exec('strikeThrough')">
        <Strikethrough :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="有序列表" aria-label="有序列表" @click="exec('insertOrderedList')">
        <ListOrdered :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="无序列表" aria-label="无序列表" @click="exec('insertUnorderedList')">
        <List :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="减少缩进" aria-label="减少缩进" @click="exec('outdent')">
        <IndentDecrease :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="增加缩进" aria-label="增加缩进" @click="exec('indent')">
        <IndentIncrease :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="左对齐" aria-label="左对齐" @click="exec('justifyLeft')">
        <AlignLeft :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="居中对齐" aria-label="居中对齐" @click="exec('justifyCenter')">
        <AlignCenter :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="右对齐" aria-label="右对齐" @click="exec('justifyRight')">
        <AlignRight :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="两端对齐" aria-label="两端对齐" @click="exec('justifyFull')">
        <AlignJustify :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="引用" aria-label="引用" @click="setBlock('blockquote')">
        <Quote :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="代码块" aria-label="代码块" @click="setBlock('pre')">
        <Code :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="清除格式" aria-label="清除格式" @click="handleClean">
        <Eraser :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="链接" aria-label="链接" @click="handleLink">
        <Link2 :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="图片" aria-label="图片" @click="handleImageClick">
        <ImageIcon :size="15" />
      </button>
      <button type="button" class="toolbar-btn" title="视频" aria-label="视频" @click="handleVideo">
        <Video :size="15" />
      </button>
      <label class="toolbar-color" title="字体颜色">
        <span>字色</span>
        <input type="color" value="#f2f3f7" aria-label="字体颜色" @input="handleForeColor" />
      </label>
      <label class="toolbar-color" title="背景颜色">
        <span>背景</span>
        <input type="color" value="#8b5cf6" aria-label="背景颜色" @input="handleBackColor" />
      </label>
    </div>
    <div
      ref="editorRef"
      class="editor"
      :style="styles"
      :contenteditable="!props.readOnly"
      data-placeholder="请输入内容"
      role="textbox"
      aria-multiline="true"
      @input="handleInput"
      @paste="handlePasteCapture"
      @keyup="handleSelectionEvent"
      @mouseup="handleSelectionEvent"
    ></div>
  </div>
</template>

<style scoped lang="scss">
.editor-container {
  overflow: hidden;
  background-color: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.editor-upload-input {
  display: none;
}

.editor-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 3px;
  align-items: center;
  padding: 6px 8px;
  background-color: var(--color-panel-secondary);
  border-bottom: 1px solid var(--color-border);
}

.toolbar-select {
  height: 26px;
  padding: 0 4px;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  background-color: var(--color-panel);
  border: 1px solid var(--color-border);
  border-radius: 4px;
  outline: none;
}

.toolbar-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  padding: 0;
  color: var(--color-text-secondary);
  cursor: pointer;
  background: transparent;
  border: 1px solid transparent;
  border-radius: 4px;
  transition: all var(--transition-fast);
}

.toolbar-btn:hover {
  color: var(--color-primary);
  background-color: var(--color-primary-soft);
}

.toolbar-color {
  display: inline-flex;
  gap: 3px;
  align-items: center;
  height: 26px;
  padding: 0 4px;
  font-size: 11px;
  color: var(--color-muted);
  border: 1px solid var(--color-border);
  border-radius: 4px;
}

.toolbar-color input[type='color'] {
  width: 18px;
  height: 18px;
  padding: 0;
  cursor: pointer;
  background: transparent;
  border: none;
}

.editor {
  min-height: 120px;
  padding: 10px 12px;
  overflow-y: auto;
  font-size: 14px;
  line-height: 1.6;
  color: var(--color-text);
  word-break: break-word;
  white-space: pre-wrap;
  outline: none;
}

.editor:empty::before {
  color: var(--color-muted);
  pointer-events: none;
  content: attr(data-placeholder);
}

.editor :deep(blockquote) {
  padding-left: 10px;
  margin: 6px 0;
  color: var(--color-text-secondary);
  border-left: 3px solid var(--color-primary);
}

.editor :deep(pre) {
  padding: 8px 10px;
  overflow-x: auto;
  font-family: var(--font-mono);
  color: var(--color-text-secondary);
  background-color: var(--color-bg-subtle);
  border-radius: var(--radius-xs);
}

.editor :deep(img) {
  max-width: 100%;
  height: auto;
}

.editor :deep(a) {
  color: var(--color-primary);
}
</style>
