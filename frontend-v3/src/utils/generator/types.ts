export type BuildType = 'file' | 'dialog'

export interface RegItem {
  pattern?: string
  message?: string
}

export interface FormOption {
  label: string
  value: string | number
  disabled?: boolean
  id?: number
  children?: FormOption[]
  [key: string]: unknown
}

export interface FormStyle {
  width?: string
  [key: string]: unknown
}

export interface AutosizeConfig {
  minRows?: number
  maxRows?: number
  [key: string]: unknown
}

export interface CascaderInnerProps {
  multiple?: boolean
  label?: string
  value?: string
  children?: string
  [key: string]: unknown
}

export interface CascaderPropsConfig {
  props?: CascaderInnerProps
  [key: string]: unknown
}

export interface PickerOptionsConfig {
  selectableRange?: string
  [key: string]: unknown
}

export interface FormConf {
  formRef: string
  formModel: string
  size: string
  labelPosition: string
  labelWidth: number
  formRules: string
  gutter: number
  disabled: boolean
  span: number
  formBtns: boolean
  unFocusedComponentBorder?: boolean
}

export interface FormItemConfig {
  formId?: number
  renderKey?: number
  layout?: string
  tag?: string
  tagIcon?: string
  label?: string
  vModel?: string
  componentName?: string
  placeholder?: string
  span?: number
  gutter?: number
  type?: string
  justify?: string
  align?: string
  labelWidth?: number | null
  style?: FormStyle
  defaultValue?: unknown
  prepend?: string
  append?: string
  required?: boolean
  regList?: RegItem[]
  options?: FormOption[]
  children?: FormItemConfig[]
  dataType?: string
  labelKey?: string
  valueKey?: string
  childrenKey?: string
  min?: number | string | null
  max?: number | string | null
  step?: number | string | null
  precision?: number | string | null
  maxlength?: number | string | null
  readonly?: boolean
  disabled?: boolean
  clearable?: boolean
  filterable?: boolean
  multiple?: boolean
  range?: boolean
  border?: boolean
  optionType?: string
  size?: string
  default?: string
  icon?: string
  'prefix-icon'?: string
  'suffix-icon'?: string
  'show-word-limit'?: boolean
  'show-password'?: boolean
  'show-stops'?: boolean
  'show-text'?: boolean
  'show-score'?: boolean
  'allow-half'?: boolean
  'show-alpha'?: boolean
  'color-format'?: string
  'controls-position'?: string
  'step-strictly'?: boolean
  'active-text'?: string
  'inactive-text'?: string
  'active-color'?: string | null
  'inactive-color'?: string | null
  'active-value'?: string | number | boolean
  'inactive-value'?: string | number | boolean
  'show-all-levels'?: boolean
  separator?: string
  props?: CascaderPropsConfig
  autosize?: AutosizeConfig
  'picker-options'?: PickerOptionsConfig | null
  'start-placeholder'?: string
  'end-placeholder'?: string
  'range-separator'?: string
  'is-range'?: boolean
  format?: string
  'value-format'?: string
  action?: string
  accept?: string
  name?: string
  'auto-upload'?: boolean
  showTip?: boolean
  buttonText?: string
  fileSize?: number
  sizeUnit?: string
  'list-type'?: string
  changeTag?: boolean
  document?: string
  layoutTree?: boolean
  [key: string]: unknown
}

export interface FormConfig extends FormConf {
  fields: FormItemConfig[]
}
