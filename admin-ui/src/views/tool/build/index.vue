<template>
  <div class="container">
    <div class="left-board">
      <div class="logo-wrapper">
        <div class="logo">
          <img :src="logo" alt="logo"> Form Generator
        </div>
      </div>
      <el-scrollbar class="left-scrollbar">
        <div class="components-list">
          <div class="components-title">
            <el-icon><component :is="displayIcon('component')" /></el-icon>输入型组件
          </div>
          <draggable
            class="components-draggable"
            :list="inputComponents"
            :item-key="componentItemKey"
            :group="{ name: 'componentsGroup', pull: 'clone', put: false }"
            :clone="cloneComponent"
            draggable=".components-item"
            :sort="false"
            @end="onEnd"
          >
            <template #item="{ element }">
              <div class="components-item" @click="addComponent(element)">
                <div class="components-body">
                  <el-icon><component :is="displayIcon(element.tagIcon)" /></el-icon>
                  {{ element.label }}
                </div>
              </div>
            </template>
          </draggable>
          <div class="components-title">
            <el-icon><component :is="displayIcon('component')" /></el-icon>选择型组件
          </div>
          <draggable
            class="components-draggable"
            :list="selectComponents"
            :item-key="componentItemKey"
            :group="{ name: 'componentsGroup', pull: 'clone', put: false }"
            :clone="cloneComponent"
            draggable=".components-item"
            :sort="false"
            @end="onEnd"
          >
            <template #item="{ element }">
              <div class="components-item" @click="addComponent(element)">
                <div class="components-body">
                  <el-icon><component :is="displayIcon(element.tagIcon)" /></el-icon>
                  {{ element.label }}
                </div>
              </div>
            </template>
          </draggable>
          <div class="components-title">
            <el-icon><component :is="displayIcon('component')" /></el-icon> 布局型组件
          </div>
          <draggable
            class="components-draggable"
            :list="layoutComponents"
            :item-key="componentItemKey"
            :group="{ name: 'componentsGroup', pull: 'clone', put: false }"
            :clone="cloneComponent"
            draggable=".components-item"
            :sort="false"
            @end="onEnd"
          >
            <template #item="{ element }">
              <div class="components-item" @click="addComponent(element)">
                <div class="components-body">
                  <el-icon><component :is="displayIcon(element.tagIcon)" /></el-icon>
                  {{ element.label }}
                </div>
              </div>
            </template>
          </draggable>
        </div>
      </el-scrollbar>
    </div>

    <div class="center-board">
      <div class="action-bar">
        <el-button :icon="Download" link type="primary" @click="downloadFile">
          导出vue文件
        </el-button>
        <el-button class="copy-btn-main" :icon="Copy" link type="primary" @click="copy">
          复制代码
        </el-button>
        <el-button class="delete-btn" :icon="Trash2" link type="primary" @click="empty">
          清空
        </el-button>
      </div>
      <el-scrollbar class="center-scrollbar">
        <el-row class="center-board-row" :gutter="formConf.gutter">
          <el-form
            :size="formSize"
            :label-position="formLabelPosition"
            :disabled="formConf.disabled"
            :label-width="formConf.labelWidth + 'px'"
          >
            <draggable
              v-model="drawingList"
              class="drawing-board"
              :item-key="drawingItemKey"
              :animation="340"
              group="componentsGroup"
            >
              <template #item="{ element, index }">
                <draggable-item
                  :key="element.renderKey ?? element.formId ?? index"
                  :drawing-list="drawingList"
                  :element="element"
                  :index="index"
                  :active-id="activeId"
                  :form-conf="formConf"
                  @active-item="activeFormItem"
                  @copy-item="drawingItemCopy"
                  @delete-item="drawingItemDelete"
                />
              </template>
            </draggable>
            <div v-show="!drawingList.length" class="empty-info">
              从左侧拖入或点选组件进行表单设计
            </div>
          </el-form>
        </el-row>
      </el-scrollbar>
    </div>

    <right-panel
      :active-data="activeData"
      :form-conf="formConf"
      :show-field="!!drawingList.length"
      @tag-change="tagChange"
    />

    <code-type-dialog
      v-model:visible="dialogVisible"
      title="选择生成类型"
      :show-file-name="showFileName"
      @confirm="generate"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import type { Component } from 'vue'
import draggable from 'vuedraggable'
import beautifier from 'js-beautify'
import {
  ElMessage,
  ElMessageBox,
  ElNotification
} from 'element-plus'
import {
  Circle,
  Copy,
  Download,
  Trash2
} from 'lucide-vue-next'
import RightPanel from './RightPanel.vue'
import CodeTypeDialog from './CodeTypeDialog.vue'
import DraggableItem from './DraggableItem.vue'
import {
  inputComponents,
  selectComponents,
  layoutComponents,
  formConf as defaultFormConf
} from '@/utils/generator/config'
import { beautifierConf } from '@/utils/generator/utils'
import { makeUpHtml, vueTemplate, vueScript, cssStyle } from '@/utils/generator/html'
import { makeUpJs } from '@/utils/generator/js'
import { makeUpCss } from '@/utils/generator/css'
import {
  drawingDefaultValue,
  initDrawingDefaultValue,
  cleanDrawingDefaultValue
} from '@/utils/generator/drawingDefault'
import download from '@/utils/download'
import { resolveMenuIcon } from '@/layout/utils/menuIcon'
import type { BuildType, FormConfig, FormItemConfig, FormConf } from '@/utils/generator/types'

defineOptions({
  name: 'ToolBuild'
})

interface DragEndEvent {
  from: HTMLElement
  to: HTMLElement
}

interface CodeTypeResult {
  type: BuildType
  fileName?: string
}

type OperationType = 'download' | 'copy'

// 与 Vue2 beforeCreate 中 initDrawingDefaultValue() 保持一致：先初始化默认组件，再创建响应式引用
initDrawingDefaultValue()

const logoSvg = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32">'
  + '<rect width="32" height="32" rx="6" fill="#00afff"/>'
  + '<path d="M8 9h16v3H8zm0 6h10v2H8zm0 4h7v2H8zm12 0h4v2h-4z" fill="#fff"/></svg>'
const logo = `data:image/svg+xml;charset=utf-8,${encodeURIComponent(logoSvg)}`

const formConf = reactive<FormConf>({ ...defaultFormConf })
const formSize = computed<'large' | 'default' | 'small'>(() => {
  const size = formConf.size
  if (size === 'large' || size === 'small' || size === 'default') {
    return size
  }
  if (size === 'mini') {
    return 'small'
  }
  return 'default'
})
const formLabelPosition = computed<'left' | 'right' | 'top'>(() => {
  const position = formConf.labelPosition
  return position === 'left' || position === 'top' ? position : 'right'
})
const drawingList = ref<FormItemConfig[]>(drawingDefaultValue)
const activeId = ref<number>(drawingDefaultValue[0]?.formId ?? 0)
const activeData = ref<FormItemConfig>(drawingDefaultValue[0] ?? {})
const dialogVisible = ref(false)
const showFileName = ref(false)

let idGlobal = 100
let oldActiveId: number | undefined
let tempActiveData: FormItemConfig | undefined
let operationType: OperationType = 'download'
let generateConf: CodeTypeResult | null = null
let previousOnDrop: typeof document.body.ondrop = null

function deepClone<T>(value: T): T {
  return JSON.parse(JSON.stringify(value)) as T
}

function displayIcon(name?: string): Component {
  return resolveMenuIcon(name) ?? Circle
}

function componentItemKey(item: FormItemConfig): string {
  return `${item.tag ?? ''}-${item.tagIcon ?? ''}-${item.label ?? ''}`
}

function drawingItemKey(item: FormItemConfig): number {
  return item.renderKey ?? item.formId ?? 0
}

function activeFormItem(element: FormItemConfig): void {
  activeData.value = element
  activeId.value = element.formId ?? activeId.value
}

function onEnd(obj: DragEndEvent): void {
  if (obj.from !== obj.to && tempActiveData) {
    activeData.value = tempActiveData
    activeId.value = idGlobal
  }
}

function cloneComponent(origin: FormItemConfig): FormItemConfig {
  const clone = deepClone(origin)
  clone.formId = ++idGlobal
  clone.span = formConf.span
  clone.renderKey = +new Date() // 改变renderKey后可以实现强制更新组件
  if (!clone.layout) clone.layout = 'colFormItem'
  if (clone.layout === 'colFormItem') {
    clone.vModel = `field${idGlobal}`
    if (clone.placeholder !== undefined) {
      clone.placeholder += clone.label ?? ''
    }
  } else if (clone.layout === 'rowFormItem') {
    delete clone.label
    clone.componentName = `row${idGlobal}`
    clone.gutter = formConf.gutter
  }
  tempActiveData = clone
  return clone
}

function addComponent(item: FormItemConfig): void {
  const clone = cloneComponent(item)
  drawingList.value.push(clone)
  activeFormItem(clone)
}

function assembleFormData(): FormConfig {
  return {
    ...formConf,
    fields: deepClone(drawingList.value)
  }
}

function generateCode(): string {
  const type: BuildType = generateConf?.type ?? 'file'
  const conf = assembleFormData()
  const script = vueScript(makeUpJs(conf, type))
  const html = vueTemplate(makeUpHtml(conf, type))
  const css = cssStyle(makeUpCss(conf))
  const options = beautifierConf.html as unknown as Parameters<typeof beautifier.html>[1]
  return beautifier.html(html + script + css, options)
}

function fallbackCopy(text: string): void {
  const textarea = document.createElement('textarea')
  textarea.value = text
  textarea.style.position = 'fixed'
  textarea.style.top = '0'
  textarea.style.left = '0'
  textarea.style.opacity = '0'
  textarea.setAttribute('readonly', '')
  document.body.appendChild(textarea)
  textarea.select()
  let succeeded = false
  try {
    succeeded = document.execCommand('copy')
  } finally {
    document.body.removeChild(textarea)
  }
  if (!succeeded) {
    throw new Error('copy command failed')
  }
}

async function copyCode(): Promise<void> {
  try {
    const codeStr = generateCode()
    if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
      await navigator.clipboard.writeText(codeStr)
    } else {
      fallbackCopy(codeStr)
    }
    ElNotification({
      title: '成功',
      message: '代码已复制到剪切板，可粘贴。',
      type: 'success'
    })
  } catch {
    ElMessage.error('代码复制失败')
  }
}

function execDownload(data: CodeTypeResult): void {
  try {
    const codeStr = generateCode()
    const blob = new Blob([codeStr], { type: 'text/plain;charset=utf-8' })
    download.saveAs(blob, data.fileName ?? 'index.vue')
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '导出文件失败')
  }
}

function execCopy(): void {
  void copyCode()
}

function generate(data: CodeTypeResult): void {
  generateConf = data
  if (operationType === 'download') {
    execDownload(data)
  } else if (operationType === 'copy') {
    execCopy()
  }
}

function downloadFile(): void {
  dialogVisible.value = true
  showFileName.value = true
  operationType = 'download'
}

function copy(): void {
  dialogVisible.value = true
  showFileName.value = false
  operationType = 'copy'
}

function empty(): void {
  ElMessageBox.confirm('确定要清空所有组件吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(
    () => {
      drawingList.value = []
      cleanDrawingDefaultValue()
    }
  ).catch(() => {
    // 取消清空
  })
}

function createIdAndKey(item: FormItemConfig): FormItemConfig {
  item.formId = ++idGlobal
  item.renderKey = +new Date()
  if (item.layout === 'colFormItem') {
    item.vModel = `field${idGlobal}`
  } else if (item.layout === 'rowFormItem') {
    item.componentName = `row${idGlobal}`
  }
  if (Array.isArray(item.children)) {
    item.children = item.children.map(childItem => createIdAndKey(childItem))
  }
  return item
}

function drawingItemCopy(item: FormItemConfig, parent: FormItemConfig[]): void {
  let clone = deepClone(item)
  clone = createIdAndKey(clone)
  parent.push(clone)
  activeFormItem(clone)
}

function drawingItemDelete(index: number, parent: FormItemConfig[]): void {
  parent.splice(index, 1)
  void nextTick(() => {
    const len = drawingList.value.length
    if (len) {
      activeFormItem(drawingList.value[len - 1])
    }
  })
}

function updateDrawingList(newTag: FormItemConfig, list: FormItemConfig[]): void {
  const index = list.findIndex(item => item.formId === activeId.value)
  if (index > -1) {
    list.splice(index, 1, newTag)
  } else {
    list.forEach(item => {
      if (Array.isArray(item.children)) updateDrawingList(newTag, item.children)
    })
  }
}

function tagChange(newTag?: FormItemConfig): void {
  if (!newTag) return
  const nextTag = cloneComponent(newTag)
  nextTag.vModel = activeData.value.vModel
  nextTag.formId = activeId.value
  nextTag.span = activeData.value.span
  delete activeData.value.tag
  delete activeData.value.tagIcon
  delete activeData.value.document
  Object.keys(nextTag).forEach(key => {
    if (
      activeData.value[key] !== undefined
      && typeof activeData.value[key] === typeof nextTag[key]
    ) {
      nextTag[key] = activeData.value[key]
    }
  })
  activeData.value = nextTag
  updateDrawingList(nextTag, drawingList.value)
}

watch(
  () => activeData.value.label,
  (val, oldVal) => {
    const data = activeData.value
    if (
      data.placeholder === undefined
      || !data.tag
      || oldActiveId !== activeId.value
    ) {
      return
    }
    data.placeholder = data.placeholder.replace(oldVal ?? '', '') + (val ?? '')
  }
)

watch(
  activeId,
  val => {
    oldActiveId = val
  },
  { immediate: true }
)

onMounted(() => {
  // 防止 firefox 下 拖拽 会新打开一个选项卡
  previousOnDrop = document.body.ondrop
  document.body.ondrop = event => {
    event.preventDefault()
    event.stopPropagation()
  }
})

onBeforeUnmount(() => {
  document.body.ondrop = previousOnDrop
})
</script>

<style lang="scss">
.editor-tabs{
  background: #121315;
  .el-tabs__header{
    margin: 0;
    border-bottom-color: #121315;
    .el-tabs__nav{
      border-color: #121315;
    }
  }
  .el-tabs__item{
    height: 32px;
    line-height: 32px;
    color: #888a8e;
    border-left: 1px solid #121315 !important;
    background: #363636;
    margin-right: 5px;
    user-select: none;
  }
  .el-tabs__item.is-active{
    background: #1e1e1e;
    border-bottom-color: #1e1e1e!important;
    color: #fff;
  }
  .el-icon-edit{
    color: #f1fa8c;
  }
  .el-icon-document{
    color: #a95812;
  }
}

// home
.right-scrollbar {
  .el-scrollbar__view {
    padding: 12px 18px 15px 15px;
  }
}
.left-scrollbar .el-scrollbar__wrap {
  box-sizing: border-box;
  overflow-x: hidden !important;
  margin-bottom: 0 !important;
}
.center-tabs{
  .el-tabs__header{
    margin-bottom: 0!important;
  }
  .el-tabs__item{
    width: 50%;
    text-align: center;
  }
  .el-tabs__nav{
    width: 100%;
  }
}
.reg-item{
  padding: 12px 6px;
  background: var(--color-panel-secondary);
  border: 1px solid var(--color-border);
  position: relative;
  border-radius: 4px;
  .close-btn{
    position: absolute;
    right: -6px;
    top: -6px;
    display: block;
    width: 16px;
    height: 16px;
    line-height: 16px;
    background: rgba(0, 0, 0, 0.2);
    border-radius: 50%;
    color: #fff;
    text-align: center;
    z-index: 1;
    cursor: pointer;
    font-size: 12px;
    &:hover{
      background: var(--color-danger);
      color: var(--color-on-danger);
    }
  }
  & + .reg-item{
    margin-top: 18px;
  }
}
.action-bar{
  & .el-button+.el-button {
    margin-left: 15px;
  }
  & i {
    font-size: 20px;
    vertical-align: middle;
    position: relative;
    top: -1px;
  }
}

.custom-tree-node{
  width: 100%;
  font-size: 14px;
  .node-operation{
    float: right;
  }
  i[class*="el-icon"] + i[class*="el-icon"]{
    margin-left: 6px;
  }
  .el-icon-plus{
    color: var(--color-primary);
  }
  .el-icon-delete{
    color: var(--color-success);
  }
}

.left-scrollbar .el-scrollbar__view{
  overflow-x: hidden;
}

.el-rate{
  display: inline-block;
  vertical-align: text-top;
}
.el-upload__tip{
  line-height: 1.2;
}

$selectedColor: var(--color-primary-soft);
$lighterBlue: var(--color-primary);

.container {
  position: relative;
  width: 100%;
  height: 100%;
}

.components-list {
  padding: 8px;
  box-sizing: border-box;
  height: 100%;
  .components-item {
    display: inline-block;
    width: 48%;
    margin: 1%;
    transition: transform 0ms !important;
  }
}
.components-draggable{
  padding-bottom: 20px;
}
.components-title{
  font-size: 14px;
  color: var(--color-text-secondary);
  margin: 6px 2px;
  .svg-icon,
  .el-icon{
    color: var(--color-muted);
    font-size: 18px;
    vertical-align: middle;
  }
}

.components-body {
  padding: 8px 10px;
  background: var(--color-panel-secondary);
  font-size: 12px;
  color: var(--color-text-secondary);
  cursor: move;
  border: 1px dashed var(--color-border);
  border-radius: 3px;
  .svg-icon,
  .el-icon{
    color: var(--color-muted);
    font-size: 15px;
    vertical-align: middle;
  }
  &:hover {
    border: 1px dashed var(--color-primary);
    color: var(--color-primary);
    .svg-icon,
    .el-icon {
      color: var(--color-primary);
    }
  }
}

.left-board {
  width: 260px;
  position: absolute;
  left: 0;
  top: 0;
  height: 100vh;
}
.left-scrollbar{
  height: calc(100vh - 42px);
  overflow: hidden;
}
.center-scrollbar {
  height: calc(100vh - 42px);
  overflow: hidden;
  border-left: 1px solid var(--color-border);
  border-right: 1px solid var(--color-border);
  box-sizing: border-box;
}
.center-board {
  height: 100vh;
  width: auto;
  margin: 0 350px 0 260px;
  box-sizing: border-box;
}
.empty-info{
  position: absolute;
  top: 46%;
  left: 0;
  right: 0;
  text-align: center;
  font-size: 18px;
  color: var(--color-muted);
  letter-spacing: 4px;
}
.action-bar{
  position: relative;
  height: 42px;
  text-align: right;
  padding: 0 15px;
  box-sizing: border-box;;
  border: 1px solid var(--color-border);
  border-top: none;
  border-left: none;
  .delete-btn{
    color: var(--color-danger);
  }
}
.logo-wrapper{
  position: relative;
  height: 42px;
  background: var(--color-panel);
  border-bottom: 1px solid var(--color-border);
  box-sizing: border-box;
}
.logo{
  position: absolute;
  left: 12px;
  top: 6px;
  line-height: 30px;
  color: #00afff;
  font-weight: 600;
  font-size: 17px;
  white-space: nowrap;
  > img{
    width: 30px;
    height: 30px;
    vertical-align: top;
  }
  .github{
    display: inline-block;
    vertical-align: sub;
    margin-left: 15px;
    > img{
      height: 22px;
    }
  }
}

.center-board-row {
  padding: 12px 12px 15px 12px;
  box-sizing: border-box;
  & > .el-form {
    // 69 = 12+15+42
    height: calc(100vh - 69px);
  }
}
.drawing-board {
  height: 100%;
  position: relative;
  .components-body {
    padding: 0;
    margin: 0;
    font-size: 0;
  }
  .sortable-ghost {
    position: relative;
    display: block;
    overflow: hidden;
    &::before {
      content: " ";
      position: absolute;
      left: 0;
      right: 0;
      top: 0;
      height: 3px;
      background: var(--color-primary);
      z-index: 2;
    }
  }
  .components-item.sortable-ghost {
    width: 100%;
    height: 60px;
    background-color: $selectedColor;
  }
  .active-from-item {
    & > .el-form-item{
      background: $selectedColor;
      border-radius: 6px;
    }
    & > .drawing-item-copy, & > .drawing-item-delete{
      display: initial;
    }
    & > .component-name{
      color: $lighterBlue;
    }
  }
  .el-form-item{
    margin-bottom: 15px;
  }
}
.drawing-item{
  position: relative;
  cursor: move;
  &.unfocus-bordered:not(.activeFromItem) > div:first-child  {
    border: 1px dashed var(--color-border-strong);
  }
  .el-form-item{
    padding: 12px 10px;
  }
}
.drawing-row-item{
  position: relative;
  cursor: move;
  box-sizing: border-box;
  border: 1px dashed var(--color-border-strong);
  border-radius: 3px;
  padding: 0 2px;
  margin-bottom: 15px;
  .drawing-row-item {
    margin-bottom: 2px;
  }
  .el-col{
    margin-top: 22px;
  }
  .el-form-item{
    margin-bottom: 0;
  }
  .drag-wrapper{
    min-height: 80px;
  }
  &.active-from-item{
    border: 1px dashed $lighterBlue;
  }
  .component-name{
    position: absolute;
    top: 0;
    left: 0;
    font-size: 12px;
    color: var(--color-muted);
    display: inline-block;
    padding: 0 6px;
  }
}
.drawing-item, .drawing-row-item{
  &:hover {
    & > .el-form-item{
      background: $selectedColor;
      border-radius: 6px;
    }
    & > .drawing-item-copy, & > .drawing-item-delete{
      display: initial;
    }
  }
  & > .drawing-item-copy, & > .drawing-item-delete{
    display: none;
    position: absolute;
    top: -10px;
    width: 22px;
    height: 22px;
    line-height: 22px;
    text-align: center;
    border-radius: 50%;
    font-size: 12px;
    border: 1px solid;
    cursor: pointer;
    z-index: 1;
  }
  & > .drawing-item-copy{
    right: 56px;
    border-color: $lighterBlue;
    color: $lighterBlue;
    background: var(--color-panel);
    &:hover{
      background: $lighterBlue;
      color: var(--color-on-primary);
    }
  }
  & > .drawing-item-delete{
    right: 24px;
    border-color: var(--color-danger);
    color: var(--color-danger);
    background: var(--color-panel);
    &:hover{
      background: var(--color-danger);
      color: var(--color-on-danger);
    }
  }
}
</style>
