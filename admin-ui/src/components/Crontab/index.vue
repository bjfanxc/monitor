<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch, type Ref } from 'vue'
import CrontabSecond from './second.vue'
import CrontabMin from './min.vue'
import CrontabHour from './hour.vue'
import CrontabDay from './day.vue'
import CrontabMonth from './month.vue'
import CrontabWeek from './week.vue'
import CrontabYear from './year.vue'
import CrontabResult from './result.vue'
import type { CrontabField, CrontabUnitExpose, CrontabValue } from './types'

defineOptions({ name: 'Vcrontab' })

const props = withDefaults(
  defineProps<{
    expression?: string
    hideComponent?: string | string[]
  }>(),
  {
    expression: undefined,
    hideComponent: undefined,
  }
)

const emit = defineEmits<{
  (e: 'hide'): void
  (e: 'fill', value: string): void
}>()

const tabTitles = ['秒', '分钟', '小时', '日', '月', '周', '年']

const crontabValueObj = reactive<CrontabValue>({
  second: '*',
  min: '*',
  hour: '*',
  day: '*',
  month: '*',
  week: '?',
  year: '',
})

const cronsecond = ref<CrontabUnitExpose>()
const cronmin = ref<CrontabUnitExpose>()
const cronhour = ref<CrontabUnitExpose>()
const cronday = ref<CrontabUnitExpose>()
const cronmonth = ref<CrontabUnitExpose>()
const cronweek = ref<CrontabUnitExpose>()
const cronyear = ref<CrontabUnitExpose>()

const sectionRefs: Record<CrontabField, Ref<CrontabUnitExpose | undefined>> = {
  second: cronsecond,
  min: cronmin,
  hour: cronhour,
  day: cronday,
  month: cronmonth,
  week: cronweek,
  year: cronyear,
}

const crontabValueString = computed(() => {
  const obj = crontabValueObj
  return (
    obj.second +
    ' ' +
    obj.min +
    ' ' +
    obj.hour +
    ' ' +
    obj.day +
    ' ' +
    obj.month +
    ' ' +
    obj.week +
    (obj.year === '' ? '' : ' ' + obj.year)
  )
})

function shouldHide(key: string): boolean {
  if (props.hideComponent && props.hideComponent.includes(key)) {
    return false
  }
  return true
}

function parseNumber(raw: string | undefined, fallback: number): number {
  const num = Number(raw)
  return Number.isNaN(num) ? fallback : num
}

// 赋值到组件
function changeRadio(name: CrontabField, value: string): void {
  const ins = sectionRefs[name].value
  if (!ins) {
    return
  }

  const simpleFields: CrontabField[] = ['second', 'min', 'hour', 'month']
  let insValue = 1

  if (simpleFields.includes(name)) {
    if (value === '*') {
      insValue = 1
    } else if (value.indexOf('-') > -1) {
      const indexArr = value.split('-')
      ins.cycle01 = parseNumber(indexArr[0], 0)
      ins.cycle02 = parseNumber(indexArr[1], 0)
      insValue = 2
    } else if (value.indexOf('/') > -1) {
      const indexArr = value.split('/')
      ins.average01 = parseNumber(indexArr[0], 0)
      ins.average02 = parseNumber(indexArr[1], 0)
      insValue = 3
    } else {
      insValue = 4
      ins.checkboxList = value.split(',')
    }
  } else if (name === 'day') {
    if (value === '*') {
      insValue = 1
    } else if (value === '?') {
      insValue = 2
    } else if (value.indexOf('-') > -1) {
      const indexArr = value.split('-')
      ins.cycle01 = parseNumber(indexArr[0], 0)
      ins.cycle02 = parseNumber(indexArr[1], 0)
      insValue = 3
    } else if (value.indexOf('/') > -1) {
      const indexArr = value.split('/')
      ins.average01 = parseNumber(indexArr[0], 0)
      ins.average02 = parseNumber(indexArr[1], 0)
      insValue = 4
    } else if (value.indexOf('W') > -1) {
      const indexArr = value.split('W')
      ins.workday = parseNumber(indexArr[0], 0)
      insValue = 5
    } else if (value === 'L') {
      insValue = 6
    } else {
      ins.checkboxList = value.split(',')
      insValue = 7
    }
  } else if (name === 'week') {
    if (value === '*') {
      insValue = 1
    } else if (value === '?') {
      insValue = 2
    } else if (value.indexOf('-') > -1) {
      const indexArr = value.split('-')
      ins.cycle01 = parseNumber(indexArr[0], 0)
      ins.cycle02 = parseNumber(indexArr[1], 0)
      insValue = 3
    } else if (value.indexOf('#') > -1) {
      const indexArr = value.split('#')
      ins.average01 = parseNumber(indexArr[0], 1)
      ins.average02 = parseNumber(indexArr[1], 0)
      insValue = 4
    } else if (value.indexOf('L') > -1) {
      const indexArr = value.split('L')
      ins.weekday = parseNumber(indexArr[0], 1)
      insValue = 5
    } else {
      ins.checkboxList = value.split(',')
      insValue = 6
    }
  } else if (name === 'year') {
    if (value === '') {
      insValue = 1
    } else if (value === '*') {
      insValue = 2
    } else if (value.indexOf('-') > -1) {
      insValue = 3
    } else if (value.indexOf('/') > -1) {
      insValue = 4
    } else {
      ins.checkboxList = value.split(',')
      insValue = 5
    }
  }
  ins.radioValue = insValue
}

// 由子组件触发，更改表达式组成的字段值
function updateCrontabValue(name: CrontabField, value: string, from?: CrontabField): void {
  crontabValueObj[name] = value
  if (from && from !== name) {
    changeRadio(name, value)
  }
}

// 表单选项的子组件校验数字格式（通过-props传递）
function checkNumber(value: number, minLimit: number, maxLimit: number): number {
  // 检查必须为整数
  let result = Math.floor(value)
  if (result < minLimit) {
    result = minLimit
  } else if (result > maxLimit) {
    result = maxLimit
  }
  return result
}

function clearCron(): void {
  // 还原选择项
  Object.assign(crontabValueObj, {
    second: '*',
    min: '*',
    hour: '*',
    day: '*',
    month: '*',
    week: '?',
    year: '',
  })
  for (const j of Object.keys(crontabValueObj) as CrontabField[]) {
    changeRadio(j, crontabValueObj[j])
  }
}

// 反解析表达式
function resolveExp(): void {
  if (props.expression) {
    const arr = props.expression.split(' ')
    if (arr.length >= 6) {
      // 6 位以上是合法表达式
      const obj: CrontabValue = {
        second: arr[0],
        min: arr[1],
        hour: arr[2],
        day: arr[3],
        month: arr[4],
        week: arr[5],
        year: arr[6] ? arr[6] : '',
      }
      Object.assign(crontabValueObj, obj)
      for (const key of Object.keys(obj) as CrontabField[]) {
        if (obj[key]) {
          changeRadio(key, obj[key])
        }
      }
    }
  } else {
    // 没有传入的表达式 则还原
    clearCron()
  }
}

// 隐藏弹窗
function hidePopup(): void {
  emit('hide')
}

// 填充表达式
function submitFill(): void {
  emit('fill', crontabValueString.value)
  hidePopup()
}

watch(
  () => props.expression,
  () => {
    resolveExp()
  }
)

onMounted(() => {
  resolveExp()
})
</script>

<template>
  <div class="crontab">
    <el-tabs type="border-card">
      <el-tab-pane v-if="shouldHide('second')" label="秒">
        <CrontabSecond
          ref="cronsecond"
          :check="checkNumber"
          :cron="crontabValueObj"
          @update="updateCrontabValue"
        />
      </el-tab-pane>

      <el-tab-pane v-if="shouldHide('min')" label="分钟">
        <CrontabMin
          ref="cronmin"
          :check="checkNumber"
          :cron="crontabValueObj"
          @update="updateCrontabValue"
        />
      </el-tab-pane>

      <el-tab-pane v-if="shouldHide('hour')" label="小时">
        <CrontabHour
          ref="cronhour"
          :check="checkNumber"
          :cron="crontabValueObj"
          @update="updateCrontabValue"
        />
      </el-tab-pane>

      <el-tab-pane v-if="shouldHide('day')" label="日">
        <CrontabDay
          ref="cronday"
          :check="checkNumber"
          :cron="crontabValueObj"
          @update="updateCrontabValue"
        />
      </el-tab-pane>

      <el-tab-pane v-if="shouldHide('month')" label="月">
        <CrontabMonth
          ref="cronmonth"
          :check="checkNumber"
          :cron="crontabValueObj"
          @update="updateCrontabValue"
        />
      </el-tab-pane>

      <el-tab-pane v-if="shouldHide('week')" label="周">
        <CrontabWeek
          ref="cronweek"
          :check="checkNumber"
          :cron="crontabValueObj"
          @update="updateCrontabValue"
        />
      </el-tab-pane>

      <el-tab-pane v-if="shouldHide('year')" label="年">
        <CrontabYear
          ref="cronyear"
          :check="checkNumber"
          :cron="crontabValueObj"
          @update="updateCrontabValue"
        />
      </el-tab-pane>
    </el-tabs>

    <div class="popup-main">
      <div class="popup-result">
        <p class="title">时间表达式</p>
        <table>
          <thead>
            <tr>
              <th v-for="item of tabTitles" :key="item" width="40">{{ item }}</th>
              <th>Cron 表达式</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>
                <span>{{ crontabValueObj.second }}</span>
              </td>
              <td>
                <span>{{ crontabValueObj.min }}</span>
              </td>
              <td>
                <span>{{ crontabValueObj.hour }}</span>
              </td>
              <td>
                <span>{{ crontabValueObj.day }}</span>
              </td>
              <td>
                <span>{{ crontabValueObj.month }}</span>
              </td>
              <td>
                <span>{{ crontabValueObj.week }}</span>
              </td>
              <td>
                <span>{{ crontabValueObj.year }}</span>
              </td>
              <td>
                <span>{{ crontabValueString }}</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <CrontabResult :ex="crontabValueString" />

      <div class="pop_btn">
        <el-button size="small" type="primary" @click="submitFill">确定</el-button>
        <el-button size="small" type="warning" @click="clearCron">重置</el-button>
        <el-button size="small" @click="hidePopup">取消</el-button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.crontab {
  color: var(--color-text);
}

.pop_btn {
  text-align: center;
  margin-top: 20px;
}

.popup-main {
  position: relative;
  margin: 10px auto;
  background: var(--color-panel);
  border-radius: var(--radius-md, 5px);
  font-size: 12px;
  overflow: hidden;
}

.popup-title {
  overflow: hidden;
  line-height: 34px;
  padding-top: 6px;
  background: var(--color-panel-secondary);
}

.popup-result {
  box-sizing: border-box;
  line-height: 24px;
  margin: 25px auto;
  padding: 15px 10px 10px;
  border: 1px solid var(--color-border);
  position: relative;
}

.popup-result .title {
  position: absolute;
  top: -28px;
  left: 50%;
  width: 140px;
  font-size: 14px;
  margin-left: -70px;
  text-align: center;
  line-height: 30px;
  background: var(--color-panel);
  color: var(--color-text);
}

.popup-result table {
  text-align: center;
  width: 100%;
  margin: 0 auto;
}

.popup-result table span {
  display: block;
  width: 100%;
  font-family: arial;
  line-height: 30px;
  height: 30px;
  white-space: nowrap;
  overflow: hidden;
  border: 1px solid var(--color-border);
  color: var(--color-text-secondary);
}

.popup-result-scroll {
  font-size: 12px;
  line-height: 24px;
  height: 10em;
  overflow-y: auto;
}
</style>
