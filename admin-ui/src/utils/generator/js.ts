import { exportDefault, titleCase } from './utils'
import { trigger } from './config'
import type { BuildType, FormConfig, FormItemConfig } from './types'

const units: Record<string, string> = {
  KB: '1024',
  MB: '1024 / 1024',
  GB: '1024 / 1024 / 1024'
}

const inheritAttrs: Record<string, string> = {
  file: '',
  dialog: 'inheritAttrs: false,'
}

// 将用户输入的规则字符串转换为正则字面量字符串，替代原实现中的 eval
function regexToString(pattern: string): string {
  const trimmed = pattern.trim()
  const match = /^\/([\s\S]*)\/([a-z]*)$/.exec(trimmed)
  if (match) {
    return new RegExp(match[1], match[2]).toString()
  }
  return new RegExp(trimmed).toString()
}

export function makeUpJs(conf: FormConfig, type: BuildType): string {
  const confClone = JSON.parse(JSON.stringify(conf)) as FormConfig
  const dataList: string[] = []
  const ruleList: string[] = []
  const optionsList: string[] = []
  const propsList: string[] = []
  const methodList: string[] = mixinMethod(confClone, type)
  const uploadVarList: string[] = []

  confClone.fields.forEach(el => {
    buildAttributes(el, dataList, ruleList, optionsList, methodList, propsList, uploadVarList)
  })

  const script = buildexport(
    confClone,
    type,
    dataList.join('\n'),
    ruleList.join('\n'),
    optionsList.join('\n'),
    uploadVarList.join('\n'),
    propsList.join('\n'),
    methodList.join('\n')
  )
  return script
}

function buildAttributes(
  el: FormItemConfig,
  dataList: string[],
  ruleList: string[],
  optionsList: string[],
  methodList: string[],
  propsList: string[],
  uploadVarList: string[]
): void {
  buildData(el, dataList)
  buildRules(el, ruleList)

  if (el.options && el.options.length) {
    buildOptions(el, optionsList)
    if (el.dataType === 'dynamic') {
      const model = `${el.vModel}Options`
      const options = titleCase(model)
      buildOptionMethod(`get${options}`, model, methodList)
    }
  }

  if (el.props && el.props.props) {
    buildProps(el, propsList)
  }

  if (el.action && el.tag === 'el-upload') {
    uploadVarList.push(
      `${el.vModel}Action: '${el.action}',
      ${el.vModel}fileList: [],`
    )
    methodList.push(buildBeforeUpload(el))
    if (!el['auto-upload']) {
      methodList.push(buildSubmitUpload(el))
    }
  }

  if (el.children) {
    el.children.forEach(el2 => {
      buildAttributes(el2, dataList, ruleList, optionsList, methodList, propsList, uploadVarList)
    })
  }
}

function mixinMethod(conf: FormConfig, type: BuildType): string[] {
  const list: string[] = []
  const minxins: Record<string, Record<string, string> | null> = {
    file: conf.formBtns ? {
      submitForm: `submitForm() {
        this.$refs['${conf.formRef}'].validate(valid => {
          if(!valid) return
          // TODO 提交表单
        })
      },`,
      resetForm: `resetForm() {
        this.$refs['${conf.formRef}'].resetFields()
      },`
    } : null,
    dialog: {
      onOpen: 'onOpen() {},',
      onClose: `onClose() {
        this.$refs['${conf.formRef}'].resetFields()
      },`,
      close: `close() {
        this.$emit('update:visible', false)
      },`,
      handleConfirm: `handleConfirm() {
        this.$refs['${conf.formRef}'].validate(valid => {
          if(!valid) return
          this.close()
        })
      },`
    }
  }

  const methods = minxins[type]
  if (methods) {
    Object.keys(methods).forEach(key => {
      list.push(methods[key])
    })
  }

  return list
}

function buildData(conf: FormItemConfig, dataList: string[]): void {
  if (conf.vModel === undefined) return
  let defaultValue: string
  if (typeof (conf.defaultValue) === 'string' && !conf.multiple) {
    defaultValue = `'${conf.defaultValue}'`
  } else {
    defaultValue = `${JSON.stringify(conf.defaultValue)}`
  }
  dataList.push(`${conf.vModel}: ${defaultValue},`)
}

function buildRules(conf: FormItemConfig, ruleList: string[]): void {
  if (conf.vModel === undefined) return
  const triggerType = conf.tag ? trigger[conf.tag] : undefined
  if (triggerType) {
    const rules: string[] = []
    if (conf.required) {
      const type = Array.isArray(conf.defaultValue) ? 'type: \'array\',' : ''
      let message = Array.isArray(conf.defaultValue) ? `请至少选择一个${conf.vModel}` : conf.placeholder
      if (message === undefined) message = `${conf.label}不能为空`
      rules.push(`{ required: true, ${type} message: '${message}', trigger: '${triggerType}' }`)
    }
    if (conf.regList && Array.isArray(conf.regList)) {
      conf.regList.forEach(item => {
        if (item.pattern) {
          rules.push(`{ pattern: ${regexToString(item.pattern)}, message: '${item.message}', trigger: '${triggerType}' }`)
        }
      })
    }
    ruleList.push(`${conf.vModel}: [${rules.join(',')}],`)
  }
}

function buildOptions(conf: FormItemConfig, optionsList: string[]): void {
  if (conf.vModel === undefined) return
  if (conf.dataType === 'dynamic') { conf.options = [] }
  const str = `${conf.vModel}Options: ${JSON.stringify(conf.options)},`
  optionsList.push(str)
}

function buildProps(conf: FormItemConfig, propsList: string[]): void {
  const propsProps = conf.props?.props
  if (!propsProps) return
  if (conf.dataType === 'dynamic') {
    if (conf.valueKey !== 'value') propsProps.value = conf.valueKey
    if (conf.labelKey !== 'label') propsProps.label = conf.labelKey
    if (conf.childrenKey !== 'children') propsProps.children = conf.childrenKey
  }
  const str = `${conf.vModel}Props: ${JSON.stringify(propsProps)},`
  propsList.push(str)
}

function buildBeforeUpload(conf: FormItemConfig): string {
  const unitNum = units[conf.sizeUnit ?? '']
  let rightSizeCode = ''
  let acceptCode = ''
  const returnList: string[] = []
  if (conf.fileSize) {
    rightSizeCode = `let isRightSize = file.size / ${unitNum} < ${conf.fileSize}
    if(!isRightSize){
      this.$message.error('文件大小超过 ${conf.fileSize}${conf.sizeUnit}')
    }`
    returnList.push('isRightSize')
  }
  if (conf.accept) {
    acceptCode = `let isAccept = new RegExp('${conf.accept}').test(file.type)
    if(!isAccept){
      this.$message.error('应该选择${conf.accept}类型的文件')
    }`
    returnList.push('isAccept')
  }
  const str = `${conf.vModel}BeforeUpload(file) {
    ${rightSizeCode}
    ${acceptCode}
    return ${returnList.join('&&')}
  },`
  return returnList.length ? str : ''
}

function buildSubmitUpload(conf: FormItemConfig): string {
  const str = `submitUpload() {
    this.$refs['${conf.vModel}'].submit()
  },`
  return str
}

function buildOptionMethod(methodName: string, model: string, methodList: string[]): void {
  const str = `${methodName}() {
    // TODO 发起请求获取数据
    this.${model}
  },`
  methodList.push(str)
}

function buildexport(
  conf: FormConfig,
  type: BuildType,
  data: string,
  rules: string,
  selectOptions: string,
  uploadVar: string,
  props: string,
  methods: string
): string {
  const str = `${exportDefault}{
  ${inheritAttrs[type]}
  components: {},
  props: [],
  data () {
    return {
      ${conf.formModel}: {
        ${data}
      },
      ${conf.formRules}: {
        ${rules}
      },
      ${uploadVar}
      ${selectOptions}
      ${props}
    }
  },
  computed: {},
  watch: {},
  created () {},
  mounted () {},
  methods: {
    ${methods}
  }
}`
  return str
}
