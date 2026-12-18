export interface DictRawData {
  dictCode?: number
  dictLabel?: string
  dictValue?: string
  dictType?: string
  dictSort?: number
  listClass?: string
  cssClass?: string
  isDefault?: string
  status?: string
  remark?: string
  [key: string]: unknown
}

export interface DictOption {
  label: string
  value: string
  raw: DictRawData
}
