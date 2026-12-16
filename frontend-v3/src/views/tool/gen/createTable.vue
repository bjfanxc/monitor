<script setup lang="ts">
import { ref } from 'vue'
import AppButton from '@/components/app/AppButton.vue'
import { createTable } from '@/api/tool/gen'
import modal from '@/utils/modal'

defineOptions({ name: 'GenCreateTable' })

const emit = defineEmits<{
  (e: 'ok'): void
}>()

const visible = ref(false)
const content = ref('')

function show(): void {
  visible.value = true
}

function handleCreateTable(): void {
  if (content.value === '') {
    modal.msgError('请输入建表语句')
    return
  }
  createTable({ sql: content.value, tplWebType: 'element-ui' })
    .then((res) => {
      modal.msgSuccess(res.msg || '创建成功')
      if (res.code === 200) {
        visible.value = false
        emit('ok')
      }
    })
    .catch((error) => {
      console.warn('[tool/gen] 创建表失败', error)
    })
}

defineExpose({ show })
</script>

<template>
  <el-dialog v-model="visible" title="创建表" width="800px" top="5vh" append-to-body>
    <span>创建表语句(支持多个建表语句)：</span>
    <el-input v-model="content" type="textarea" :rows="10" placeholder="请输入文本" />
    <template #footer>
      <div class="dialog-footer">
        <AppButton variant="primary" size="sm" @click="handleCreateTable">确 定</AppButton>
        <AppButton variant="secondary" size="sm" @click="visible = false">取 消</AppButton>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.dialog-footer {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
}
</style>
