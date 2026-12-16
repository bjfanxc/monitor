import { defineComponent, h } from 'vue'
import type { Component, PropType, VNodeChild } from 'vue'
import {
  ElButton,
  ElCascader,
  ElCheckbox,
  ElCheckboxButton,
  ElCheckboxGroup,
  ElColorPicker,
  ElDatePicker,
  ElIcon,
  ElInput,
  ElInputNumber,
  ElOption,
  ElRadio,
  ElRadioButton,
  ElRadioGroup,
  ElRate,
  ElSelect,
  ElSlider,
  ElSwitch,
  ElTimePicker,
  ElUpload
} from 'element-plus'
import { Plus } from 'lucide-vue-next'
import { resolveMenuIcon } from '@/layout/utils/menuIcon'
import type { FormItemConfig } from './types'

import 'element-plus/es/components/button/style/css'
import 'element-plus/es/components/input/style/css'
import 'element-plus/es/components/input-number/style/css'
import 'element-plus/es/components/select/style/css'
import 'element-plus/es/components/option/style/css'
import 'element-plus/es/components/radio/style/css'
import 'element-plus/es/components/radio-group/style/css'
import 'element-plus/es/components/radio-button/style/css'
import 'element-plus/es/components/checkbox/style/css'
import 'element-plus/es/components/checkbox-group/style/css'
import 'element-plus/es/components/checkbox-button/style/css'
import 'element-plus/es/components/switch/style/css'
import 'element-plus/es/components/cascader/style/css'
import 'element-plus/es/components/slider/style/css'
import 'element-plus/es/components/time-picker/style/css'
import 'element-plus/es/components/date-picker/style/css'
import 'element-plus/es/components/rate/style/css'
import 'element-plus/es/components/color-picker/style/css'
import 'element-plus/es/components/upload/style/css'
import 'element-plus/es/components/icon/style/css'

type RenderSlots = Record<string, () => VNodeChild>

const elementComponents: Record<string, Component> = {
  'el-button': ElButton,
  'el-input': ElInput,
  'el-input-number': ElInputNumber,
  'el-select': ElSelect,
  'el-option': ElOption,
  'el-radio-group': ElRadioGroup,
  'el-radio': ElRadio,
  'el-radio-button': ElRadioButton,
  'el-checkbox-group': ElCheckboxGroup,
  'el-checkbox': ElCheckbox,
  'el-checkbox-button': ElCheckboxButton,
  'el-switch': ElSwitch,
  'el-cascader': ElCascader,
  'el-slider': ElSlider,
  'el-time-picker': ElTimePicker,
  'el-date-picker': ElDatePicker,
  'el-rate': ElRate,
  'el-color-picker': ElColorPicker,
  'el-upload': ElUpload,
  'el-icon': ElIcon
}

// Element UI 的图标 class 在 Element Plus 中不再使用字体图标，这里尽量映射到已有 lucide 图标
function resolveIconValue(value: unknown): unknown {
  if (typeof value === 'string' && value.indexOf('el-icon-') === 0) {
    return resolveMenuIcon(value.slice('el-icon-'.length)) ?? value
  }
  return value
}

function buildChildren(conf: FormItemConfig): RenderSlots | undefined {
  const slots: RenderSlots = {}

  switch (conf.tag) {
    case 'el-button':
      if (conf.default) {
        slots.default = () => String(conf.default)
      }
      break
    case 'el-input':
      if (conf.prepend) {
        slots.prepend = () => String(conf.prepend)
      }
      if (conf.append) {
        slots.append = () => String(conf.append)
      }
      break
    case 'el-select':
      if (conf.options) {
        slots.default = () => conf.options!.map((item, index) => h(ElOption, {
          key: index,
          label: item.label,
          value: item.value,
          disabled: item.disabled
        }))
      }
      break
    case 'el-radio-group':
      if (conf.options) {
        slots.default = () => conf.options!.map((item, index) => {
          if (conf.optionType === 'button') {
            return h(ElRadioButton, { key: index, value: item.value }, () => item.label)
          }
          return h(ElRadio, { key: index, value: item.value, border: conf.border }, () => item.label)
        })
      }
      break
    case 'el-checkbox-group':
      if (conf.options) {
        slots.default = () => conf.options!.map((item, index) => {
          if (conf.optionType === 'button') {
            return h(ElCheckboxButton, { key: index, value: item.value }, () => item.label)
          }
          return h(ElCheckbox, { key: index, value: item.value, border: conf.border }, () => item.label)
        })
      }
      break
    case 'el-upload':
      if (conf['list-type']) {
        const uploadChildren: VNodeChild[] = []
        if (conf['list-type'] === 'picture-card') {
          uploadChildren.push(h(ElIcon, null, { default: () => h(Plus) }))
        } else {
          uploadChildren.push(h(ElButton, {
            size: 'small',
            type: 'primary',
            icon: Plus
          }, () => conf.buttonText ?? ''))
        }
        slots.default = () => uploadChildren
        if (conf.showTip) {
          slots.tip = () => h('div', { class: 'el-upload__tip' }, `只能上传不超过 ${conf.fileSize ?? ''}${conf.sizeUnit ?? ''} 的${conf.accept ?? ''}文件`)
        }
      }
      break
    default:
      break
  }

  return Object.keys(slots).length ? slots : undefined
}

function buildProps(
  conf: FormItemConfig,
  emit: (event: 'input', ...args: unknown[]) => void
): Record<string, unknown> {
  const props: Record<string, unknown> = {}

  Object.keys(conf).forEach(key => {
    if (key === 'vModel') {
      // Element Plus 组件统一使用 modelValue / update:modelValue
      props.modelValue = conf.defaultValue
      props['onUpdate:modelValue'] = (val: unknown) => emit('input', val)
      return
    }
    if (key === 'style') {
      props.style = conf.style
      return
    }
    if (key === 'props') {
      // 级联选择器的 props 配置在表单项配置中存于 props.props
      if (conf.props && conf.props.props) {
        props.props = conf.props.props
      }
      return
    }
    if (key === 'prefix-icon' || key === 'suffix-icon' || key === 'icon') {
      props[key] = resolveIconValue(conf[key])
      return
    }
    props[key] = conf[key]
  })

  return props
}

export default defineComponent({
  name: 'Render',
  props: {
    conf: {
      type: Object as PropType<FormItemConfig>,
      required: true
    }
  },
  emits: ['input'],
  setup(props, { emit }) {
    return () => {
      const confClone = JSON.parse(JSON.stringify(props.conf)) as FormItemConfig
      const tag = confClone.tag ?? 'div'
      const component = elementComponents[tag]
      const dataProps = buildProps(confClone, (val) => emit('input', val))
      const slots = buildChildren(confClone)

      if (component) {
        return slots
          ? h(component, dataProps, slots)
          : h(component, dataProps)
      }
      return slots
        ? h(tag, dataProps, { default: slots.default })
        : h(tag, dataProps)
    }
  }
})
