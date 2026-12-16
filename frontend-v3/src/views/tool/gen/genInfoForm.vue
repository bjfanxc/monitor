<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ArrowDown, CircleQuestionMark } from 'lucide-vue-next'
import TreeSelect, {
  type TreeSelectNormalized,
} from '@/components/TreeSelect/index.vue'
import type { GenTable, GenTableColumn } from '@/api/tool/gen'
import type { SysMenu } from '@/api/system/menu'

defineOptions({ name: 'GenInfoForm' })

const props = withDefaults(
  defineProps<{
    info: GenTable
    tables?: GenTable[]
    menus?: SysMenu[]
  }>(),
  {
    tables: () => [],
    menus: () => [],
  }
)

const form = computed<GenTable>(() => props.info)
const formRef = ref<FormInstance>()
const subColumns = ref<GenTableColumn[]>([])

const rules: FormRules = {
  tplCategory: [{ required: true, message: '请选择生成模板', trigger: 'blur' }],
  packageName: [{ required: true, message: '请输入生成包路径', trigger: 'blur' }],
  moduleName: [{ required: true, message: '请输入生成模块名', trigger: 'blur' }],
  businessName: [{ required: true, message: '请输入生成业务名', trigger: 'blur' }],
  functionName: [{ required: true, message: '请输入生成功能名', trigger: 'blur' }],
}

/** 转换菜单数据结构 */
function normalizer(node: Record<string, unknown>): TreeSelectNormalized {
  const rawChildren = node.children
  const children =
    Array.isArray(rawChildren) && rawChildren.length > 0
      ? (rawChildren as TreeSelectNormalized[])
      : undefined
  const menuId = node.menuId
  return {
    id: typeof menuId === 'string' || typeof menuId === 'number' ? menuId : undefined,
    label: typeof node.menuName === 'string' ? node.menuName : '',
    children,
  }
}

/** 选择子表名触发 */
function subSelectChange(): void {
  form.value.subTableFkName = ''
}

/** 选择生成模板触发 */
function tplSelectChange(value: unknown): void {
  if (value !== 'sub') {
    form.value.subTableName = ''
    form.value.subTableFkName = ''
  }
}

/** 设置关联外键 */
function setSubTableColumns(value: string | undefined): void {
  for (const item of props.tables) {
    if (value === item.tableName) {
      subColumns.value = item.columns ?? []
      break
    }
  }
}

function handleGenPathCommand(command: unknown): void {
  if (typeof command === 'string') {
    form.value.genPath = command
  }
}

function validate(): Promise<boolean> {
  if (!formRef.value) {
    return Promise.resolve(false)
  }
  return formRef.value
    .validate()
    .then(() => true)
    .catch(() => false)
}

function getModel(): GenTable {
  return form.value
}

watch(
  () => form.value.subTableName,
  (val) => {
    setSubTableColumns(val)
  }
)

watch(
  () => form.value.tplWebType,
  (val) => {
    if (val === '') {
      form.value.tplWebType = 'element-ui'
    }
  }
)

defineExpose({ validate, getModel })
</script>

<template>
  <el-form ref="formRef" :model="form" :rules="rules" label-width="150px">
    <el-row>
      <el-col :span="12">
        <el-form-item prop="tplCategory">
          <template #label>生成模板</template>
          <el-select v-model="form.tplCategory" @change="tplSelectChange">
            <el-option label="单表（增删改查）" value="crud" />
            <el-option label="树表（增删改查）" value="tree" />
            <el-option label="主子表（增删改查）" value="sub" />
          </el-select>
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item prop="tplWebType">
          <template #label>前端类型</template>
          <el-select v-model="form.tplWebType">
            <el-option label="Vue2 Element UI 模版" value="element-ui" />
            <el-option label="Vue3 Element Plus 模版" value="element-plus" />
            <el-option label="Vue3 Element Plus TypeScript 模版" value="element-plus-typescript" />
          </el-select>
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item prop="packageName">
          <template #label>
            <span class="form-label">
              生成包路径
              <el-tooltip content="生成在哪个java包下，例如 com.ruoyi.system" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-input v-model="form.packageName" />
        </el-form-item>
      </el-col>

      <el-col :span="12">
        <el-form-item prop="moduleName">
          <template #label>
            <span class="form-label">
              生成模块名
              <el-tooltip content="可理解为子系统名，例如 system" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-input v-model="form.moduleName" />
        </el-form-item>
      </el-col>

      <el-col :span="12">
        <el-form-item prop="businessName">
          <template #label>
            <span class="form-label">
              生成业务名
              <el-tooltip content="可理解为功能英文名，例如 user" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-input v-model="form.businessName" />
        </el-form-item>
      </el-col>

      <el-col :span="12">
        <el-form-item prop="functionName">
          <template #label>
            <span class="form-label">
              生成功能名
              <el-tooltip content="用作类描述，例如 用户" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-input v-model="form.functionName" />
        </el-form-item>
      </el-col>

      <el-col :span="12">
        <el-form-item prop="formColNum">
          <template #label>
            <span class="form-label">
              表单布局
              <el-tooltip content="选择表单的栅格布局方式" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-select v-model="form.formColNum">
            <el-option label="单列" :value="1" />
            <el-option label="双列" :value="2" />
            <el-option label="三列" :value="3" />
          </el-select>
        </el-form-item>
      </el-col>

      <el-col :span="12">
        <el-form-item prop="genView">
          <template #label>扩展功能</template>
          <el-checkbox v-model="form.view">生成详情页</el-checkbox>
        </el-form-item>
      </el-col>

      <el-col :span="12">
        <el-form-item prop="genType">
          <template #label>
            <span class="form-label">
              生成代码方式
              <el-tooltip content="默认为zip压缩包下载，也可以自定义生成路径" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-radio v-model="form.genType" value="0">zip压缩包</el-radio>
          <el-radio v-model="form.genType" value="1">自定义路径</el-radio>
        </el-form-item>
      </el-col>

      <el-col :span="12">
        <el-form-item>
          <template #label>
            <span class="form-label">
              上级菜单
              <el-tooltip content="分配到指定菜单下，例如 系统管理" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <TreeSelect
            v-model="form.parentMenuId"
            :options="menus"
            :normalizer="normalizer"
            :show-count="true"
            placeholder="请选择系统菜单"
          />
        </el-form-item>
      </el-col>

      <el-col v-if="form.genType === '1'" :span="24">
        <el-form-item prop="genPath">
          <template #label>
            <span class="form-label">
              自定义路径
              <el-tooltip content="填写磁盘绝对路径，若不填写，则生成到当前Web项目下" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-input v-model="form.genPath">
            <template #append>
              <el-dropdown @command="handleGenPathCommand">
                <el-button type="primary">
                  最近路径快速选择
                  <ArrowDown :size="14" class="el-icon--right" />
                </el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="/">恢复默认的生成基础路径</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </template>
          </el-input>
        </el-form-item>
      </el-col>
    </el-row>

    <el-row v-show="form.tplCategory === 'tree'">
      <h4 class="form-header">其他信息</h4>
      <el-col :span="12">
        <el-form-item>
          <template #label>
            <span class="form-label">
              树编码字段
              <el-tooltip content="树显示的编码字段名， 如：dept_id" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-select v-model="form.treeCode" placeholder="请选择">
            <el-option
              v-for="(column, index) in form.columns ?? []"
              :key="index"
              :label="column.columnName + '：' + column.columnComment"
              :value="column.columnName ?? ''"
            />
          </el-select>
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item>
          <template #label>
            <span class="form-label">
              树父编码字段
              <el-tooltip content="树显示的父编码字段名， 如：parent_Id" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-select v-model="form.treeParentCode" placeholder="请选择">
            <el-option
              v-for="(column, index) in form.columns ?? []"
              :key="index"
              :label="column.columnName + '：' + column.columnComment"
              :value="column.columnName ?? ''"
            />
          </el-select>
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item>
          <template #label>
            <span class="form-label">
              树名称字段
              <el-tooltip content="树节点的显示名称字段名， 如：dept_name" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-select v-model="form.treeName" placeholder="请选择">
            <el-option
              v-for="(column, index) in form.columns ?? []"
              :key="index"
              :label="column.columnName + '：' + column.columnComment"
              :value="column.columnName ?? ''"
            />
          </el-select>
        </el-form-item>
      </el-col>
    </el-row>
    <el-row v-show="form.tplCategory === 'sub'">
      <h4 class="form-header">关联信息</h4>
      <el-col :span="12">
        <el-form-item>
          <template #label>
            <span class="form-label">
              关联子表的表名
              <el-tooltip content="关联子表的表名， 如：sys_user" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-select v-model="form.subTableName" placeholder="请选择" @change="subSelectChange">
            <el-option
              v-for="(table, index) in tables"
              :key="index"
              :label="table.tableName + '：' + table.tableComment"
              :value="table.tableName ?? ''"
            />
          </el-select>
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item>
          <template #label>
            <span class="form-label">
              子表关联的外键名
              <el-tooltip content="子表关联的外键名， 如：user_id" placement="top">
                <CircleQuestionMark :size="14" class="form-tip-icon" />
              </el-tooltip>
            </span>
          </template>
          <el-select v-model="form.subTableFkName" placeholder="请选择">
            <el-option
              v-for="(column, index) in subColumns"
              :key="index"
              :label="column.columnName + '：' + column.columnComment"
              :value="column.columnName ?? ''"
            />
          </el-select>
        </el-form-item>
      </el-col>
    </el-row>
  </el-form>
</template>

<style scoped lang="scss">
.form-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.form-tip-icon {
  color: var(--color-text-tertiary, #909399);
  cursor: pointer;
}
</style>
