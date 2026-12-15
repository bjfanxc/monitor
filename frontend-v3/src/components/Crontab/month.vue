<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
  defaultCheckNumber,
  type CheckNumber,
  type CrontabField,
  type CrontabValue,
} from './types'

defineOptions({ name: 'CrontabMonth' })

const props = withDefaults(
  defineProps<{
    check?: CheckNumber
    cron?: CrontabValue
  }>(),
  {
    check: undefined,
    cron: undefined,
  }
)

const emit = defineEmits<{
  (e: 'update', name: CrontabField, value: string, from?: CrontabField): void
}>()

const radioValue = ref(1)
const cycle01 = ref(1)
const cycle02 = ref(2)
const average01 = ref(1)
const average02 = ref(1)
const checkboxList = ref<Array<string | number>>([])

const checkNum: CheckNumber = (value, minLimit, maxLimit) =>
  (props.check ?? defaultCheckNumber)(value, minLimit, maxLimit)

// 计算两个周期值
const cycleTotal = computed(() => {
  const c1 = checkNum(cycle01.value, 1, 11)
  const c2 = checkNum(cycle02.value, c1 ? c1 + 1 : 2, 12)
  return c1 + '-' + c2
})

// 计算平均用到的值
const averageTotal = computed(() => {
  const a1 = checkNum(average01.value, 1, 11)
  const a2 = checkNum(average02.value, 1, 12 - a1 || 0)
  return a1 + '/' + a2
})

// 计算勾选的checkbox值合集
const checkboxString = computed(() => {
  const str = checkboxList.value.join()
  return str === '' ? '*' : str
})

// 单选按钮值变化时
function radioChange(): void {
  switch (radioValue.value) {
    case 1:
      emit('update', 'month', '*')
      break
    case 2:
      emit('update', 'month', cycleTotal.value)
      break
    case 3:
      emit('update', 'month', averageTotal.value)
      break
    case 4:
      emit('update', 'month', checkboxString.value)
      break
  }
}

// 周期两个值变化时
function cycleChange(): void {
  if (radioValue.value === 2) {
    emit('update', 'month', cycleTotal.value)
  }
}

// 平均两个值变化时
function averageChange(): void {
  if (radioValue.value === 3) {
    emit('update', 'month', averageTotal.value)
  }
}

// checkbox值变化时
function checkboxChange(): void {
  if (radioValue.value === 4) {
    emit('update', 'month', checkboxString.value)
  }
}

watch(radioValue, radioChange)
watch(cycleTotal, cycleChange)
watch(averageTotal, averageChange)
watch(checkboxString, checkboxChange)

defineExpose({
  radioValue,
  cycle01,
  cycle02,
  average01,
  average02,
  checkboxList,
})
</script>

<template>
  <el-form size="small">
    <el-form-item>
      <el-radio v-model="radioValue" :value="1">月，允许的通配符[, - * /]</el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="2">
        周期从
        <el-input-number v-model="cycle01" :min="1" :max="11" /> -
        <el-input-number v-model="cycle02" :min="cycle01 ? cycle01 + 1 : 2" :max="12" /> 月
      </el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="3">
        从
        <el-input-number v-model="average01" :min="1" :max="11" /> 月开始，每
        <el-input-number v-model="average02" :min="1" :max="12 - average01 || 0" /> 月执行一次
      </el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="4">
        指定
        <el-select
          v-model="checkboxList"
          clearable
          placeholder="可多选"
          multiple
          style="width: 100%"
        >
          <el-option v-for="item in 12" :key="item" :value="item">{{ item }}</el-option>
        </el-select>
      </el-radio>
    </el-form-item>
  </el-form>
</template>
