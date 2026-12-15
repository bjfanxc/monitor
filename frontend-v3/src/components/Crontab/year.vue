<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import {
  defaultCheckNumber,
  type CheckNumber,
  type CrontabField,
  type CrontabValue,
} from './types'

defineOptions({ name: 'CrontabYear' })

const props = withDefaults(
  defineProps<{
    check?: CheckNumber
    month?: string
    cron?: CrontabValue
  }>(),
  {
    check: undefined,
    month: undefined,
    cron: undefined,
  }
)

const emit = defineEmits<{
  (e: 'update', name: CrontabField, value: string, from?: CrontabField): void
}>()

const fullYear = ref(0)
const radioValue = ref(1)
const cycle01 = ref(0)
const cycle02 = ref(0)
const average01 = ref(0)
const average02 = ref(1)
const checkboxList = ref<Array<string | number>>([])

const checkNum: CheckNumber = (value, minLimit, maxLimit) =>
  (props.check ?? defaultCheckNumber)(value, minLimit, maxLimit)

// 计算两个周期值
const cycleTotal = computed(() => {
  const c1 = checkNum(cycle01.value, fullYear.value, 2098)
  const c2 = checkNum(cycle02.value, c1 ? c1 + 1 : fullYear.value + 1, 2099)
  return c1 + '-' + c2
})

// 计算平均用到的值
const averageTotal = computed(() => {
  const a1 = checkNum(average01.value, fullYear.value, 2098)
  const a2 = checkNum(average02.value, 1, 2099 - a1 || fullYear.value)
  return a1 + '/' + a2
})

// 计算勾选的checkbox值合集
const checkboxString = computed(() => checkboxList.value.join())

// 单选按钮值变化时
function radioChange(): void {
  switch (radioValue.value) {
    case 1:
      emit('update', 'year', '')
      break
    case 2:
      emit('update', 'year', '*')
      break
    case 3:
      emit('update', 'year', cycleTotal.value)
      break
    case 4:
      emit('update', 'year', averageTotal.value)
      break
    case 5:
      emit('update', 'year', checkboxString.value)
      break
  }
}

// 周期两个值变化时
function cycleChange(): void {
  if (radioValue.value === 3) {
    emit('update', 'year', cycleTotal.value)
  }
}

// 平均两个值变化时
function averageChange(): void {
  if (radioValue.value === 4) {
    emit('update', 'year', averageTotal.value)
  }
}

// checkbox值变化时
function checkboxChange(): void {
  if (radioValue.value === 5) {
    emit('update', 'year', checkboxString.value)
  }
}

watch(radioValue, radioChange)
watch(cycleTotal, cycleChange)
watch(averageTotal, averageChange)
watch(checkboxString, checkboxChange)

onMounted(() => {
  // 仅获取当前年份
  fullYear.value = Number(new Date().getFullYear())
  cycle01.value = fullYear.value
  average01.value = fullYear.value
})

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
      <el-radio v-model="radioValue" :value="1">不填，允许的通配符[, - * /]</el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="2">每年</el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="3">
        周期从
        <el-input-number v-model="cycle01" :min="fullYear" :max="2098" /> -
        <el-input-number
          v-model="cycle02"
          :min="cycle01 ? cycle01 + 1 : fullYear + 1"
          :max="2099"
        />
      </el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="4">
        从
        <el-input-number v-model="average01" :min="fullYear" :max="2098" /> 年开始，每
        <el-input-number v-model="average02" :min="1" :max="2099 - average01 || fullYear" />
        年执行一次
      </el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="5">
        指定
        <el-select v-model="checkboxList" clearable placeholder="可多选" multiple>
          <el-option
            v-for="item in 9"
            :key="item"
            :value="item - 1 + fullYear"
            :label="item - 1 + fullYear"
          />
        </el-select>
      </el-radio>
    </el-form-item>
  </el-form>
</template>
