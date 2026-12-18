<template>
  <div>
    <el-dialog
      v-bind="$attrs"
      v-model="dialogVisible"
      :close-on-click-modal="false"
      :append-to-body="false"
      @open="onOpen"
      @close="onClose"
    >
      <el-row :gutter="0">
        <el-form
          ref="formRef"
          :model="formData"
          :rules="rules"
          size="small"
          label-width="100px"
        >
          <el-col :span="24">
            <el-form-item
              label="选项名"
              prop="label"
            >
              <el-input
                v-model="formData.label"
                placeholder="请输入选项名"
                clearable
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item
              label="选项值"
              prop="value"
            >
              <el-input
                v-model="formData.value"
                placeholder="请输入选项值"
                clearable
              >
                <template #append>
                  <el-select
                    v-model="dataType"
                    :style="{ width: '100px' }"
                  >
                    <el-option
                      v-for="(item, index) in dataTypeOptions"
                      :key="index"
                      :label="item.label"
                      :value="item.value"
                      :disabled="item.disabled"
                    />
                  </el-select>
                </template>
              </el-input>
            </el-form-item>
          </el-col>
        </el-form>
      </el-row>
      <template #footer>
        <el-button
          type="primary"
          @click="handleConfirm"
        >
          确定
        </el-button>
        <el-button @click="close">
          取消
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { isNumberStr } from '@/utils/generator/utils'
import type { FormOption } from '@/utils/generator/types'

defineOptions({
  inheritAttrs: false
})

const props = defineProps<{
  visible: boolean
}>()

const emit = defineEmits<{
  (e: 'update:visible', visible: boolean): void
  (e: 'commit', data: FormOption): void
}>()

interface TreeFormData {
  id?: number
  label?: string
  value?: string | number
}

const formRef = ref<FormInstance>()
const id = ref(100)
const formData = ref<TreeFormData>({
  label: undefined,
  value: undefined
})

const dialogVisible = computed({
  get: () => props.visible,
  set: (val: boolean) => emit('update:visible', val)
})

const rules: FormRules = {
  label: [
    {
      required: true,
      message: '请输入选项名',
      trigger: 'blur'
    }
  ],
  value: [
    {
      required: true,
      message: '请输入选项值',
      trigger: 'blur'
    }
  ]
}

const dataType = ref<'string' | 'number'>('string')

const dataTypeOptions: Array<{ label: string; value: 'string' | 'number'; disabled?: boolean }> = [
  {
    label: '字符串',
    value: 'string'
  },
  {
    label: '数字',
    value: 'number'
  }
]

watch(() => formData.value.value, val => {
  dataType.value = isNumberStr(String(val ?? '')) ? 'number' : 'string'
})

function onOpen(): void {
  formData.value = {
    label: undefined,
    value: undefined
  }
}

function onClose(): void {
  // 保留原组件的空实现
}

function close(): void {
  emit('update:visible', false)
}

function handleConfirm(): void {
  formRef.value?.validate(valid => {
    if (!valid) return
    if (dataType.value === 'number') {
      formData.value.value = parseFloat(String(formData.value.value))
    }
    formData.value.id = id.value++
    emit('commit', {
      id: formData.value.id,
      label: formData.value.label ?? '',
      value: formData.value.value ?? ''
    })
    close()
  })
}
</script>
