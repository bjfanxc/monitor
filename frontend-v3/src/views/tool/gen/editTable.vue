<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { TableInstance } from 'element-plus'
import Sortable from 'sortablejs'
import AppButton from '@/components/app/AppButton.vue'
import AppCard from '@/components/app/AppCard.vue'
import BasicInfoForm from './basicInfoForm.vue'
import GenInfoForm from './genInfoForm.vue'
import { getGenTable, updateGenTable, type GenTable, type GenTableColumn } from '@/api/tool/gen'
import { optionselect as getDictOptionselect, type SysDictType } from '@/api/system/dict/type'
import { listMenu as getMenuTreeselect, type SysMenu } from '@/api/system/menu'
import { handleTree } from '@/utils/ruoyi'
import modal from '@/utils/modal'
import tab from '@/utils/tab'

defineOptions({ name: 'GenEdit' })

const route = useRoute()

// 选中选项卡的 name
const activeName = ref('columnInfo')
// 表格的高度
const tableHeight = ref(document.documentElement.scrollHeight - 245 + 'px')
// 表信息
const tables = ref<GenTable[]>([])
// 表列信息
const columns = ref<GenTableColumn[]>([])
// 字典信息
const dictOptions = ref<SysDictType[]>([])
// 菜单信息
const menus = ref<SysMenu[]>([])
// 表详细信息
const info = reactive<GenTable>({})

const basicInfoRef = ref<InstanceType<typeof BasicInfoForm>>()
const genInfoRef = ref<InstanceType<typeof GenInfoForm>>()
const dragTableRef = ref<TableInstance>()

let sortable: Sortable | null = null

function destroySortable(): void {
  if (sortable) {
    sortable.destroy()
    sortable = null
  }
}

/** 初始化字段拖拽排序 */
function initSortable(): void {
  destroySortable()
  const el: unknown = dragTableRef.value?.$el
  if (!(el instanceof HTMLElement)) {
    return
  }
  const tbody = el.querySelector<HTMLElement>('.el-table__body-wrapper tbody')
  if (!tbody) {
    return
  }
  sortable = Sortable.create(tbody, {
    handle: '.allowDrag',
    onEnd: (evt) => {
      const oldIndex = evt.oldIndex
      const newIndex = evt.newIndex
      if (oldIndex === undefined || newIndex === undefined) {
        return
      }
      const list = columns.value
      const [targetRow] = list.splice(oldIndex, 1)
      if (!targetRow) {
        return
      }
      list.splice(newIndex, 0, targetRow)
      list.forEach((column, index) => {
        column.sort = index + 1
      })
    },
  })
}

function getRouteTableId(): string | undefined {
  const raw = route.params.tableId
  const value = Array.isArray(raw) ? raw[0] : raw
  if (typeof value === 'string' && value !== '') {
    return value
  }
  const queryValue = route.query.tableId
  const queryId = Array.isArray(queryValue) ? queryValue[0] : queryValue
  return typeof queryId === 'string' && queryId !== '' ? queryId : undefined
}

/** 提交按钮 */
async function submitForm(): Promise<void> {
  const basicInfo = basicInfoRef.value
  const genInfo = genInfoRef.value
  if (!basicInfo || !genInfo) {
    return
  }
  const res = await Promise.all([basicInfo.validate(), genInfo.validate()])
  const validateResult = res.every((item) => !!item)
  if (validateResult) {
    const genTable: GenTable = Object.assign({}, basicInfo.getModel(), genInfo.getModel())
    genTable.columns = columns.value
    genTable.params = {
      genView: genTable.view ? '1' : '0',
      treeCode: genTable.treeCode,
      treeName: genTable.treeName,
      treeParentCode: genTable.treeParentCode,
      parentMenuId: genTable.parentMenuId,
    }
    updateGenTable(genTable)
      .then((response) => {
        modal.msgSuccess(response.msg || '操作成功')
        if (response.code === 200) {
          close()
        }
      })
      .catch((error) => {
        console.warn('[tool/gen] 保存生成配置失败', error)
      })
  } else {
    modal.msgError('表单校验未通过，请重新检查提交内容')
  }
}

/** 关闭按钮 */
function close(): void {
  const query: Record<string, string> = { t: String(Date.now()) }
  const pageNum = Array.isArray(route.query.pageNum)
    ? route.query.pageNum[0]
    : route.query.pageNum
  if (typeof pageNum === 'string' && pageNum !== '') {
    query.pageNum = pageNum
  }
  void tab.closeOpenPage({ path: '/tool/gen', query })
}

onMounted(() => {
  const tableId = getRouteTableId()
  if (tableId) {
    getGenTable(tableId)
      .then((response) => {
        const data = response.data
        columns.value = data?.rows ?? []
        Object.assign(info, data?.info ?? {})
        tables.value = data?.tables ?? []
        void nextTick(() => {
          initSortable()
        })
      })
      .catch((error) => {
        console.warn('[tool/gen] 查询表详细信息失败', error)
      })
    // 查询字典下拉列表
    getDictOptionselect()
      .then((response) => {
        dictOptions.value = response.data ?? []
      })
      .catch((error) => {
        console.warn('[tool/gen] 查询字典下拉列表失败', error)
      })
    // 查询菜单下拉列表
    getMenuTreeselect()
      .then((response) => {
        menus.value = handleTree(response.data ?? [], 'menuId')
      })
      .catch((error) => {
        console.warn('[tool/gen] 查询菜单下拉列表失败', error)
      })
  }
  void nextTick(() => {
    initSortable()
  })
})

onBeforeUnmount(() => {
  destroySortable()
})
</script>

<template>
  <div class="page-container gen-edit-page">
    <AppCard padding="sm">
      <el-tabs v-model="activeName">
        <el-tab-pane label="基本信息" name="basic">
          <BasicInfoForm ref="basicInfoRef" :info="info" />
        </el-tab-pane>
        <el-tab-pane label="字段信息" name="columnInfo">
          <el-table
            ref="dragTableRef"
            :data="columns"
            row-key="columnId"
            :max-height="tableHeight"
          >
            <el-table-column label="序号" type="index" min-width="5%" class-name="allowDrag" />
            <el-table-column
              label="字段列名"
              prop="columnName"
              min-width="10%"
              :show-overflow-tooltip="true"
              class-name="allowDrag"
            />
            <el-table-column label="字段描述" min-width="10%">
              <template #default="scope">
                <el-input v-model="scope.row.columnComment" />
              </template>
            </el-table-column>
            <el-table-column
              label="物理类型"
              prop="columnType"
              min-width="10%"
              :show-overflow-tooltip="true"
            />
            <el-table-column label="Java类型" min-width="11%">
              <template #default="scope">
                <el-select v-model="scope.row.javaType">
                  <el-option label="Long" value="Long" />
                  <el-option label="String" value="String" />
                  <el-option label="Integer" value="Integer" />
                  <el-option label="Double" value="Double" />
                  <el-option label="BigDecimal" value="BigDecimal" />
                  <el-option label="Date" value="Date" />
                  <el-option label="Boolean" value="Boolean" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="java属性" min-width="10%">
              <template #default="scope">
                <el-input v-model="scope.row.javaField" />
              </template>
            </el-table-column>

            <el-table-column label="插入" min-width="5%">
              <template #default="scope">
                <el-checkbox
                  v-model="scope.row.isInsert"
                  true-value="1"
                  false-value="0"
                />
              </template>
            </el-table-column>
            <el-table-column label="编辑" min-width="5%">
              <template #default="scope">
                <el-checkbox
                  v-model="scope.row.isEdit"
                  true-value="1"
                  false-value="0"
                />
              </template>
            </el-table-column>
            <el-table-column label="列表" min-width="5%">
              <template #default="scope">
                <el-checkbox
                  v-model="scope.row.isList"
                  true-value="1"
                  false-value="0"
                />
              </template>
            </el-table-column>
            <el-table-column label="查询" min-width="5%">
              <template #default="scope">
                <el-checkbox
                  v-model="scope.row.isQuery"
                  true-value="1"
                  false-value="0"
                />
              </template>
            </el-table-column>
            <el-table-column label="查询方式" min-width="10%">
              <template #default="scope">
                <el-select v-model="scope.row.queryType">
                  <el-option label="=" value="EQ" />
                  <el-option label="!=" value="NE" />
                  <el-option label=">" value="GT" />
                  <el-option label=">=" value="GTE" />
                  <el-option label="<" value="LT" />
                  <el-option label="<=" value="LTE" />
                  <el-option label="LIKE" value="LIKE" />
                  <el-option label="BETWEEN" value="BETWEEN" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="必填" min-width="5%">
              <template #default="scope">
                <el-checkbox
                  v-model="scope.row.isRequired"
                  true-value="1"
                  false-value="0"
                />
              </template>
            </el-table-column>
            <el-table-column label="显示类型" min-width="12%">
              <template #default="scope">
                <el-select v-model="scope.row.htmlType">
                  <el-option label="文本框" value="input" />
                  <el-option label="文本域" value="textarea" />
                  <el-option label="下拉框" value="select" />
                  <el-option label="单选框" value="radio" />
                  <el-option label="复选框" value="checkbox" />
                  <el-option label="日期控件" value="datetime" />
                  <el-option label="图片上传" value="imageUpload" />
                  <el-option label="文件上传" value="fileUpload" />
                  <el-option label="富文本控件" value="editor" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="字典类型" min-width="12%">
              <template #default="scope">
                <el-select
                  v-model="scope.row.dictType"
                  clearable
                  filterable
                  placeholder="请选择"
                >
                  <el-option
                    v-for="(dict, index) in dictOptions"
                    :key="dict.dictType ?? index"
                    :label="dict.dictName"
                    :value="dict.dictType ?? ''"
                  >
                    <span style="float: left">{{ dict.dictName }}</span>
                    <span style="float: right; color: #8492a6; font-size: 13px">
                      {{ dict.dictType }}
                    </span>
                  </el-option>
                </el-select>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
        <el-tab-pane label="生成信息" name="genInfo">
          <GenInfoForm ref="genInfoRef" :info="info" :tables="tables" :menus="menus" />
        </el-tab-pane>
      </el-tabs>
      <el-form label-width="100px">
        <el-form-item style="text-align: center; margin-left: -100px; margin-top: 10px">
          <AppButton variant="primary" size="sm" @click="submitForm">提交</AppButton>
          <AppButton variant="secondary" size="sm" @click="close">返回</AppButton>
        </el-form-item>
      </el-form>
    </AppCard>
  </div>
</template>

<style scoped lang="scss">
.gen-edit-page {
  min-width: 0;
}
</style>
