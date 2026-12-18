<template>
  <div>
    <el-dialog
      v-bind="$attrs"
      v-model="dialogVisible"
      width="500px"
      :close-on-click-modal="false"
      :append-to-body="false"
      @open="onOpen"
      @close="onClose"
    >
      <el-row :gutter="15">
        <el-form
          ref="formRef"
          :model="formData"
          :rules="rules"
          size="default"
          label-width="100px"
        >
          <el-col :span="24">
            <el-form-item label="生成类型" prop="type">
              <el-radio-group v-model="formData.type">
                <el-radio-button
                  v-for="(item, index) in typeOptions"
                  :key="index"
                  :value="item.value"
                  :disabled="item.disabled"
                >
                  {{ item.label }}
                </el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item v-if="showFileName" label="文件名" prop="fileName">
              <el-input v-model="formData.fileName" placeholder="请输入文件名" clearable />
            </el-form-item>
          </el-col>
        </el-form>
      </el-row>

      <template #footer>
        <el-button @click="close">
          取消
        </el-button>
        <el-button type="primary" @click="handleConfirm">
          确定
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { BuildType } from '@/utils/generator/types'

defineOptions({
  inheritAttrs: false
})

const props = defineProps<{
  visible: boolean
  showFileName?: boolean
}>()

const emit = defineEmits<{
  (e: 'update:visible', visible: boolean): void
  (e: 'confirm', data: { fileName?: string; type: BuildType }): void
}>()

const formRef = ref<FormInstance>()

const dialogVisible = computed({
  get: () => props.visible,
  set: (val: boolean) => emit('update:visible', val)
})

const formData = reactive<{ fileName?: string; type: BuildType }>({
  fileName: undefined,
  type: 'file'
})

const rules: FormRules = {
  fileName: [{
    required: true,
    message: '请输入文件名',
    trigger: 'blur'
  }],
  type: [{
    required: true,
    message: '生成类型不能为空',
    trigger: 'change'
  }]
}

const typeOptions: Array<{ label: string; value: BuildType; disabled?: boolean }> = [{
  label: '页面',
  value: 'file'
}, {
  label: '弹窗',
  value: 'dialog'
}]

function onOpen(): void {
  if (props.showFileName) {
    formData.fileName = `${+new Date()}.vue`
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
    emit('confirm', { ...formData })
    close()
  })
}
</script>
