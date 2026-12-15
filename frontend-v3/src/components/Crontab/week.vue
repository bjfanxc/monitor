<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
  defaultCheckNumber,
  type CheckNumber,
  type CrontabField,
  type CrontabValue,
} from './types'

defineOptions({ name: 'CrontabWeek' })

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

interface WeekItem {
  key: number
  value: string
}

const radioValue = ref(2)
const weekday = ref(2)
const cycle01 = ref(2)
const cycle02 = ref(3)
const average01 = ref(1)
const average02 = ref(2)
const checkboxList = ref<Array<string | number>>([])
const weekList = ref<WeekItem[]>([
  { key: 2, value: '星期一' },
  { key: 3, value: '星期二' },
  { key: 4, value: '星期三' },
  { key: 5, value: '星期四' },
  { key: 6, value: '星期五' },
  { key: 7, value: '星期六' },
  { key: 1, value: '星期日' },
])

const checkNum: CheckNumber = (value, minLimit, maxLimit) =>
  (props.check ?? defaultCheckNumber)(value, minLimit, maxLimit)

// 计算两个周期值
const cycleTotal = computed(() => {
  const c1 = checkNum(cycle01.value, 1, 7)
  const c2 = checkNum(cycle02.value, 1, 7)
  return c1 + '-' + c2
})

// 计算平均用到的值
const averageTotal = computed(() => {
  const a1 = checkNum(average01.value, 1, 4)
  const a2 = checkNum(average02.value, 1, 7)
  return a2 + '#' + a1
})

// 最近的工作日（格式）
const weekdayCheck = computed(() => checkNum(weekday.value, 1, 7))

// 计算勾选的checkbox值合集
const checkboxString = computed(() => {
  const str = checkboxList.value.join()
  return str === '' ? '*' : str
})

// 单选按钮值变化时
function radioChange(): void {
  if (radioValue.value !== 2 && props.cron?.day !== '?') {
    emit('update', 'day', '?', 'week')
  }
  switch (radioValue.value) {
    case 1:
      emit('update', 'week', '*')
      break
    case 2:
      emit('update', 'week', '?')
      break
    case 3:
      emit('update', 'week', cycleTotal.value)
      break
    case 4:
      emit('update', 'week', averageTotal.value)
      break
    case 5:
      emit('update', 'week', weekdayCheck.value + 'L')
      break
    case 6:
      emit('update', 'week', checkboxString.value)
      break
  }
}

// 周期两个值变化时
function cycleChange(): void {
  if (radioValue.value === 3) {
    emit('update', 'week', cycleTotal.value)
  }
}

// 平均两个值变化时
function averageChange(): void {
  if (radioValue.value === 4) {
    emit('update', 'week', averageTotal.value)
  }
}

// 最近工作日值变化时
function weekdayChange(): void {
  if (radioValue.value === 5) {
    emit('update', 'week', weekday.value + 'L')
  }
}

// checkbox值变化时
function checkboxChange(): void {
  if (radioValue.value === 6) {
    emit('update', 'week', checkboxString.value)
  }
}

watch(radioValue, radioChange)
watch(cycleTotal, cycleChange)
watch(averageTotal, averageChange)
watch(weekdayCheck, weekdayChange)
watch(checkboxString, checkboxChange)

defineExpose({
  radioValue,
  cycle01,
  cycle02,
  average01,
  average02,
  weekday,
  checkboxList,
})
</script>

<template>
  <el-form size="small">
    <el-form-item>
      <el-radio v-model="radioValue" :value="1">周，允许的通配符[, - * ? / L #]</el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="2">不指定</el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="3">
        周期从星期
        <el-select v-model="cycle01" clearable>
          <el-option
            v-for="(item, index) in weekList"
            :key="index"
            :label="item.value"
            :value="item.key"
            :disabled="item.key === 1"
          >
            {{ item.value }}
          </el-option>
        </el-select>
        -
        <el-select v-model="cycle02" clearable>
          <el-option
            v-for="(item, index) in weekList"
            :key="index"
            :label="item.value"
            :value="item.key"
            :disabled="item.key < cycle01 && item.key !== 1"
          >
            {{ item.value }}
          </el-option>
        </el-select>
      </el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="4">
        第
        <el-input-number v-model="average01" :min="1" :max="4" /> 周的星期
        <el-select v-model="average02" clearable>
          <el-option
            v-for="(item, index) in weekList"
            :key="index"
            :label="item.value"
            :value="item.key"
          >
            {{ item.value }}
          </el-option>
        </el-select>
      </el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="5">
        本月最后一个星期
        <el-select v-model="weekday" clearable>
          <el-option
            v-for="(item, index) in weekList"
            :key="index"
            :label="item.value"
            :value="item.key"
          >
            {{ item.value }}
          </el-option>
        </el-select>
      </el-radio>
    </el-form-item>

    <el-form-item>
      <el-radio v-model="radioValue" :value="6">
        指定
        <el-select
          v-model="checkboxList"
          clearable
          placeholder="可多选"
          multiple
          style="width: 100%"
        >
          <el-option
            v-for="(item, index) in weekList"
            :key="index"
            :label="item.value"
            :value="String(item.key)"
          >
            {{ item.value }}
          </el-option>
        </el-select>
      </el-radio>
    </el-form-item>
  </el-form>
</template>
