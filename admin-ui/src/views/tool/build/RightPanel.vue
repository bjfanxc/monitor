<template>
  <div class="right-board">
    <el-tabs v-model="currentTab" class="center-tabs">
      <el-tab-pane label="组件属性" name="field" />
      <el-tab-pane label="表单属性" name="form" />
    </el-tabs>
    <div class="field-box">
      <a class="document-link" target="_blank" :href="documentLink" title="查看组件文档">
        <el-icon><Link /></el-icon>
      </a>
      <el-scrollbar class="right-scrollbar">
        <!-- 组件属性 -->
        <el-form v-show="currentTab === 'field' && showField" size="small" label-width="90px">
          <el-form-item v-if="panelData.changeTag" label="组件类型">
            <el-select
              v-model="panelData.tagIcon"
              placeholder="请选择组件类型"
              :style="{ width: '100%' }"
              @change="tagChange"
            >
              <el-option-group v-for="group in tagList" :key="group.label" :label="group.label">
                <el-option
                  v-for="item in group.options"
                  :key="item.label"
                  :label="item.label"
                  :value="item.tagIcon ?? ''"
                >
                  <el-icon class="node-icon">
                    <component :is="displayIcon(item.tagIcon)" />
                  </el-icon>
                  <span> {{ item.label }}</span>
                </el-option>
              </el-option-group>
            </el-select>
          </el-form-item>
          <el-form-item v-if="panelData.vModel !== undefined" label="字段名">
            <el-input v-model="panelData.vModel" placeholder="请输入字段名（v-model）" />
          </el-form-item>
          <el-form-item v-if="panelData.componentName !== undefined" label="组件名">
            {{ panelData.componentName }}
          </el-form-item>
          <el-form-item v-if="panelData.label !== undefined" label="标题">
            <el-input v-model="panelData.label" placeholder="请输入标题" />
          </el-form-item>
          <el-form-item v-if="panelData.placeholder !== undefined" label="占位提示">
            <el-input v-model="panelData.placeholder" placeholder="请输入占位提示" />
          </el-form-item>
          <el-form-item v-if="panelData['start-placeholder'] !== undefined" label="开始占位">
            <el-input v-model="panelData['start-placeholder']" placeholder="请输入占位提示" />
          </el-form-item>
          <el-form-item v-if="panelData['end-placeholder'] !== undefined" label="结束占位">
            <el-input v-model="panelData['end-placeholder']" placeholder="请输入占位提示" />
          </el-form-item>
          <el-form-item v-if="panelData.span !== undefined" label="表单栅格">
            <el-slider
              :model-value="numberValue(panelData.span)"
              :max="24"
              :min="1"
              :marks="{ 12: '' }"
              @update:model-value="onSpanInput"
              @change="spanChange"
            />
          </el-form-item>
          <el-form-item v-if="panelData.layout === 'rowFormItem'" label="栅格间隔">
            <el-input-number
              :model-value="numberOrNull(panelData.gutter)"
              :min="0"
              placeholder="栅格间隔"
              @update:model-value="setField('gutter', $event)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.layout === 'rowFormItem'" label="布局模式">
            <el-radio-group v-model="panelData.type">
              <el-radio-button value="default">default</el-radio-button>
              <el-radio-button value="flex">flex</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="panelData.justify !== undefined && panelData.type === 'flex'" label="水平排列">
            <el-select v-model="panelData.justify" placeholder="请选择水平排列" :style="{ width: '100%' }">
              <el-option
                v-for="(item, index) in justifyOptions"
                :key="index"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item v-if="panelData.align !== undefined && panelData.type === 'flex'" label="垂直排列">
            <el-radio-group v-model="panelData.align">
              <el-radio-button value="top">top</el-radio-button>
              <el-radio-button value="middle">middle</el-radio-button>
              <el-radio-button value="bottom">bottom</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="panelData.labelWidth !== undefined" label="标签宽度">
            <el-input
              :model-value="panelData.labelWidth ?? ''"
              type="number"
              placeholder="请输入标签宽度"
              @update:model-value="setNumberFromInput('labelWidth', $event)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.style && panelData.style.width !== undefined" label="组件宽度">
            <el-input v-model="panelData.style.width" placeholder="请输入组件宽度" clearable />
          </el-form-item>
          <el-form-item v-if="panelData.vModel !== undefined" label="默认值">
            <el-input
              :model-value="setDefaultValue(panelData.defaultValue)"
              placeholder="请输入默认值"
              @update:model-value="onDefaultValueInput"
            />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-checkbox-group'" label="至少应选">
            <el-input-number
              :model-value="numberOrNull(panelData.min)"
              :min="0"
              placeholder="至少应选"
              @update:model-value="setField('min', $event ? $event : undefined)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-checkbox-group'" label="最多可选">
            <el-input-number
              :model-value="numberOrNull(panelData.max)"
              :min="0"
              placeholder="最多可选"
              @update:model-value="setField('max', $event ? $event : undefined)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.prepend !== undefined" label="前缀">
            <el-input v-model="panelData.prepend" placeholder="请输入前缀" />
          </el-form-item>
          <el-form-item v-if="panelData.append !== undefined" label="后缀">
            <el-input v-model="panelData.append" placeholder="请输入后缀" />
          </el-form-item>
          <el-form-item v-if="panelData['prefix-icon'] !== undefined" label="前图标">
            <el-input v-model="panelData['prefix-icon']" placeholder="请输入前图标名称">
              <template #append>
                <el-button :icon="Pointer" @click="openIconsDialog('prefix-icon')">
                  选择
                </el-button>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item v-if="panelData['suffix-icon'] !== undefined" label="后图标">
            <el-input v-model="panelData['suffix-icon']" placeholder="请输入后图标名称">
              <template #append>
                <el-button :icon="Pointer" @click="openIconsDialog('suffix-icon')">
                  选择
                </el-button>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-cascader'" label="选项分隔符">
            <el-input v-model="panelData.separator" placeholder="请输入选项分隔符" />
          </el-form-item>
          <el-form-item v-if="panelData.autosize !== undefined" label="最小行数">
            <el-input-number
              :model-value="panelData.autosize?.minRows"
              :min="1"
              placeholder="最小行数"
              @update:model-value="setAutosizeField('minRows', $event)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.autosize !== undefined" label="最大行数">
            <el-input-number
              :model-value="panelData.autosize?.maxRows"
              :min="1"
              placeholder="最大行数"
              @update:model-value="setAutosizeField('maxRows', $event)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.min !== undefined" label="最小值">
            <el-input-number
              :model-value="numberOrNull(panelData.min)"
              placeholder="最小值"
              @update:model-value="setField('min', $event)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.max !== undefined" label="最大值">
            <el-input-number
              :model-value="numberOrNull(panelData.max)"
              placeholder="最大值"
              @update:model-value="setField('max', $event)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.step !== undefined" label="步长">
            <el-input-number
              :model-value="numberOrNull(panelData.step)"
              placeholder="步数"
              @update:model-value="setField('step', $event)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-input-number'" label="精度">
            <el-input-number
              :model-value="numberOrNull(panelData.precision)"
              :min="0"
              placeholder="精度"
              @update:model-value="setField('precision', $event)"
            />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-input-number'" label="按钮位置">
            <el-radio-group v-model="panelData['controls-position']">
              <el-radio-button value="">
                默认
              </el-radio-button>
              <el-radio-button value="right">
                右侧
              </el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="panelData.maxlength !== undefined" label="最多输入">
            <el-input v-model="panelData.maxlength" placeholder="请输入字符长度">
              <template #append>
                个字符
              </template>
            </el-input>
          </el-form-item>
          <el-form-item v-if="panelData['active-text'] !== undefined" label="开启提示">
            <el-input v-model="panelData['active-text']" placeholder="请输入开启提示" />
          </el-form-item>
          <el-form-item v-if="panelData['inactive-text'] !== undefined" label="关闭提示">
            <el-input v-model="panelData['inactive-text']" placeholder="请输入关闭提示" />
          </el-form-item>
          <el-form-item v-if="panelData['active-value'] !== undefined" label="开启值">
            <el-input
              :model-value="setDefaultValue(panelData['active-value'])"
              placeholder="请输入开启值"
              @update:model-value="onSwitchValueInput($event, 'active-value')"
            />
          </el-form-item>
          <el-form-item v-if="panelData['inactive-value'] !== undefined" label="关闭值">
            <el-input
              :model-value="setDefaultValue(panelData['inactive-value'])"
              placeholder="请输入关闭值"
              @update:model-value="onSwitchValueInput($event, 'inactive-value')"
            />
          </el-form-item>
          <el-form-item
            v-if="panelData.type !== undefined && 'el-date-picker' === panelData.tag"
            label="时间类型"
          >
            <el-select
              v-model="panelData.type"
              placeholder="请选择时间类型"
              :style="{ width: '100%' }"
              @change="dateTypeChange"
            >
              <el-option
                v-for="(item, index) in dateOptions"
                :key="index"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item v-if="panelData.name !== undefined" label="文件字段名">
            <el-input v-model="panelData.name" placeholder="请输入上传文件字段名" />
          </el-form-item>
          <el-form-item v-if="panelData.accept !== undefined" label="文件类型">
            <el-select
              v-model="panelData.accept"
              placeholder="请选择文件类型"
              :style="{ width: '100%' }"
              clearable
            >
              <el-option label="图片" value="image/*" />
              <el-option label="视频" value="video/*" />
              <el-option label="音频" value="audio/*" />
              <el-option label="excel" value=".xls,.xlsx" />
              <el-option label="word" value=".doc,.docx" />
              <el-option label="pdf" value=".pdf" />
              <el-option label="txt" value=".txt" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="panelData.fileSize !== undefined" label="文件大小">
            <el-input
              :model-value="panelData.fileSize ?? ''"
              placeholder="请输入文件大小"
              @update:model-value="setNumberFromInput('fileSize', $event)"
            >
              <template #append>
                <el-select v-model="panelData.sizeUnit" :style="{ width: '66px' }">
                  <el-option label="KB" value="KB" />
                  <el-option label="MB" value="MB" />
                  <el-option label="GB" value="GB" />
                </el-select>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item v-if="panelData.action !== undefined" label="上传地址">
            <el-input v-model="panelData.action" placeholder="请输入上传地址" clearable />
          </el-form-item>
          <el-form-item v-if="panelData['list-type'] !== undefined" label="列表类型">
            <el-radio-group v-model="panelData['list-type']" size="small">
              <el-radio-button value="text">
                text
              </el-radio-button>
              <el-radio-button value="picture">
                picture
              </el-radio-button>
              <el-radio-button value="picture-card">
                picture-card
              </el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item
            v-if="panelData.buttonText !== undefined"
            v-show="'picture-card' !== panelData['list-type']"
            label="按钮文字"
          >
            <el-input v-model="panelData.buttonText" placeholder="请输入按钮文字" />
          </el-form-item>
          <el-form-item v-if="panelData['range-separator'] !== undefined" label="分隔符">
            <el-input v-model="panelData['range-separator']" placeholder="请输入分隔符" />
          </el-form-item>
          <el-form-item v-if="panelData['picker-options'] !== undefined" label="时间段">
            <el-input
              v-model="selectableRange"
              placeholder="请输入时间段"
            />
          </el-form-item>
          <el-form-item v-if="panelData.format !== undefined" label="时间格式">
            <el-input
              :model-value="panelData.format ?? ''"
              placeholder="请输入时间格式"
              @update:model-value="setTimeValue($event)"
            />
          </el-form-item>
          <template v-if="['el-checkbox-group', 'el-radio-group', 'el-select'].indexOf(panelData.tag ?? '') > -1">
            <el-divider>选项</el-divider>
            <draggable
              v-model="optionsModel"
              :item-key="optionKey"
              :animation="340"
              group="selectItem"
              handle=".option-drag"
            >
              <template #item="{ element: item, index }">
                <div class="select-item">
                  <div class="select-line-icon option-drag">
                    <el-icon><GripVertical /></el-icon>
                  </div>
                  <el-input v-model="item.label" placeholder="选项名" size="small" />
                  <el-input
                    placeholder="选项值"
                    size="small"
                    :model-value="setDefaultValue(item.value)"
                    @update:model-value="setOptionValue(item, $event)"
                  />
                  <div class="close-btn select-line-icon" @click="removeOption(index)">
                    <el-icon><CircleMinus /></el-icon>
                  </div>
                </div>
              </template>
            </draggable>
            <div style="margin-left: 20px;">
              <el-button
                style="padding-bottom: 0"
                :icon="CirclePlus"
                link type="primary"
                @click="addSelectItem"
              >
                添加选项
              </el-button>
            </div>
            <el-divider />
          </template>

          <template v-if="['el-cascader'].indexOf(panelData.tag ?? '') > -1">
            <el-divider>选项</el-divider>
            <el-form-item label="数据类型">
              <el-radio-group v-model="panelData.dataType" size="small">
                <el-radio-button value="dynamic">
                  动态数据
                </el-radio-button>
                <el-radio-button value="static">
                  静态数据
                </el-radio-button>
              </el-radio-group>
            </el-form-item>

            <template v-if="panelData.dataType === 'dynamic'">
              <el-form-item label="标签键名">
                <el-input v-model="panelData.labelKey" placeholder="请输入标签键名" />
              </el-form-item>
              <el-form-item label="值键名">
                <el-input v-model="panelData.valueKey" placeholder="请输入值键名" />
              </el-form-item>
              <el-form-item label="子级键名">
                <el-input v-model="panelData.childrenKey" placeholder="请输入子级键名" />
              </el-form-item>
            </template>

            <el-tree
              v-if="panelData.dataType === 'static'"
              draggable
              :data="panelData.options ?? []"
              node-key="id"
              :expand-on-click-node="false"
            >
              <template #default="{ node, data }">
                <div class="custom-tree-node">
                  <span>{{ node.label }}</span>
                  <span class="node-operation">
                    <el-icon class="node-add" title="添加" @click.stop="append(data)">
                      <Plus />
                    </el-icon>
                    <el-icon class="node-delete" title="删除" @click.stop="remove(node, data)">
                      <Trash2 />
                    </el-icon>
                  </span>
                </div>
              </template>
            </el-tree>
            <div v-if="panelData.dataType === 'static'" style="margin-left: 20px">
              <el-button
                style="padding-bottom: 0"
                :icon="CirclePlus"
                link type="primary"
                @click="addTreeItem"
              >
                添加父级
              </el-button>
            </div>
            <el-divider />
          </template>

          <el-form-item v-if="panelData.optionType !== undefined" label="选项样式">
            <el-radio-group v-model="panelData.optionType">
              <el-radio-button value="default">
                默认
              </el-radio-button>
              <el-radio-button value="button">
                按钮
              </el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="panelData['active-color'] !== undefined" label="开启颜色">
            <el-color-picker v-model="panelData['active-color']" />
          </el-form-item>
          <el-form-item v-if="panelData['inactive-color'] !== undefined" label="关闭颜色">
            <el-color-picker v-model="panelData['inactive-color']" />
          </el-form-item>

          <el-form-item v-if="panelData['allow-half'] !== undefined" label="允许半选">
            <el-switch v-model="panelData['allow-half']" />
          </el-form-item>
          <el-form-item v-if="panelData['show-text'] !== undefined" label="辅助文字">
            <el-switch v-model="panelData['show-text']" @change="rateTextChange" />
          </el-form-item>
          <el-form-item v-if="panelData['show-score'] !== undefined" label="显示分数">
            <el-switch v-model="panelData['show-score']" @change="rateScoreChange" />
          </el-form-item>
          <el-form-item v-if="panelData['show-stops'] !== undefined" label="显示间断点">
            <el-switch v-model="panelData['show-stops']" />
          </el-form-item>
          <el-form-item v-if="panelData.range !== undefined" label="范围选择">
            <el-switch v-model="panelData.range" @change="rangeChange" />
          </el-form-item>
          <el-form-item
            v-if="panelData.border !== undefined && panelData.optionType === 'default'"
            label="是否带边框"
          >
            <el-switch v-model="panelData.border" />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-color-picker'" label="颜色格式">
            <el-select
              v-model="panelData['color-format']"
              placeholder="请选择颜色格式"
              :style="{ width: '100%' }"
              @change="colorFormatChange"
            >
              <el-option
                v-for="(item, index) in colorFormatOptions"
                :key="index"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item
            v-if="panelData.size !== undefined &&
              (panelData.optionType === 'button' ||
                panelData.border ||
                panelData.tag === 'el-color-picker')"
            label="选项尺寸"
          >
            <el-radio-group v-model="panelData.size">
              <el-radio-button value="medium">
                中等
              </el-radio-button>
              <el-radio-button value="small">
                较小
              </el-radio-button>
              <el-radio-button value="mini">
                迷你
              </el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="panelData['show-word-limit'] !== undefined" label="输入统计">
            <el-switch v-model="panelData['show-word-limit']" />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-input-number'" label="严格步数">
            <el-switch v-model="panelData['step-strictly']" />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-cascader'" label="是否多选">
            <el-switch v-model="cascaderMultiple" />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-cascader'" label="展示全路径">
            <el-switch v-model="panelData['show-all-levels']" />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-cascader'" label="可否筛选">
            <el-switch v-model="panelData.filterable" />
          </el-form-item>
          <el-form-item v-if="panelData.clearable !== undefined" label="能否清空">
            <el-switch v-model="panelData.clearable" />
          </el-form-item>
          <el-form-item v-if="panelData.showTip !== undefined" label="显示提示">
            <el-switch v-model="panelData.showTip" />
          </el-form-item>
          <el-form-item v-if="panelData.multiple !== undefined" label="多选文件">
            <el-switch v-model="panelData.multiple" />
          </el-form-item>
          <el-form-item v-if="panelData['auto-upload'] !== undefined" label="自动上传">
            <el-switch v-model="panelData['auto-upload']" />
          </el-form-item>
          <el-form-item v-if="panelData.readonly !== undefined" label="是否只读">
            <el-switch v-model="panelData.readonly" />
          </el-form-item>
          <el-form-item v-if="panelData.disabled !== undefined" label="是否禁用">
            <el-switch v-model="panelData.disabled" />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-select'" label="是否可搜索">
            <el-switch v-model="panelData.filterable" />
          </el-form-item>
          <el-form-item v-if="panelData.tag === 'el-select'" label="是否多选">
            <el-switch v-model="panelData.multiple" @change="multipleChange" />
          </el-form-item>
          <el-form-item v-if="panelData.required !== undefined" label="是否必填">
            <el-switch v-model="panelData.required" />
          </el-form-item>

          <template v-if="panelData.layoutTree">
            <el-divider>布局结构树</el-divider>
            <el-tree
              :data="[panelData]"
              :props="layoutTreeProps"
              node-key="renderKey"
              default-expand-all
              draggable
            >
              <template #default="{ node, data }">
                <span class="node-label">
                  <el-icon class="node-icon">
                    <component :is="treeIcon(data)" />
                  </el-icon>
                  {{ node.label }}
                </span>
              </template>
            </el-tree>
          </template>

          <template v-if="panelData.layout === 'colFormItem' && panelData.tag !== 'el-button'">
            <el-divider>正则校验</el-divider>
            <div
              v-for="(item, index) in panelData.regList ?? []"
              :key="index"
              class="reg-item"
            >
              <span class="close-btn" @click="removeReg(index)">
                <el-icon><X /></el-icon>
              </span>
              <el-form-item label="表达式">
                <el-input v-model="item.pattern" placeholder="请输入正则" />
              </el-form-item>
              <el-form-item label="错误提示" style="margin-bottom:0">
                <el-input v-model="item.message" placeholder="请输入错误提示" />
              </el-form-item>
            </div>
            <div style="margin-left: 20px">
              <el-button :icon="CirclePlus" link type="primary" @click="addReg">
                添加规则
              </el-button>
            </div>
          </template>
        </el-form>
        <!-- 表单属性 -->
        <el-form v-show="currentTab === 'form'" size="small" label-width="90px">
          <el-form-item label="表单名">
            <el-input v-model="panelConf.formRef" placeholder="请输入表单名（ref）" />
          </el-form-item>
          <el-form-item label="表单模型">
            <el-input v-model="panelConf.formModel" placeholder="请输入数据模型" />
          </el-form-item>
          <el-form-item label="校验模型">
            <el-input v-model="panelConf.formRules" placeholder="请输入校验模型" />
          </el-form-item>
          <el-form-item label="表单尺寸">
            <el-radio-group v-model="panelConf.size">
              <el-radio-button value="medium">
                中等
              </el-radio-button>
              <el-radio-button value="small">
                较小
              </el-radio-button>
              <el-radio-button value="mini">
                迷你
              </el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="标签对齐">
            <el-radio-group v-model="panelConf.labelPosition">
              <el-radio-button value="left">
                左对齐
              </el-radio-button>
              <el-radio-button value="right">
                右对齐
              </el-radio-button>
              <el-radio-button value="top">
                顶部对齐
              </el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="标签宽度">
            <el-input-number
              :model-value="panelConf.labelWidth"
              placeholder="标签宽度"
              @update:model-value="setFormConfNumber('labelWidth', $event)"
            />
          </el-form-item>
          <el-form-item label="栅格间隔">
            <el-input-number
              :model-value="panelConf.gutter"
              :min="0"
              placeholder="栅格间隔"
              @update:model-value="setFormConfNumber('gutter', $event)"
            />
          </el-form-item>
          <el-form-item label="禁用表单">
            <el-switch v-model="panelConf.disabled" />
          </el-form-item>
          <el-form-item label="表单按钮">
            <el-switch v-model="panelConf.formBtns" />
          </el-form-item>
          <el-form-item label="显示未选中组件边框">
            <el-switch v-model="panelConf.unFocusedComponentBorder" />
          </el-form-item>
        </el-form>
      </el-scrollbar>
    </div>

    <tree-node-dialog v-model:visible="treeDialogVisible" title="添加选项" @commit="addNode" />
    <icons-dialog v-model:visible="iconsVisible" :current="currentIconValue" @select="setIcon" />
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import type { Component } from 'vue'
import draggable from 'vuedraggable'
import {
  Circle,
  CircleMinus,
  CirclePlus,
  GripVertical,
  Link,
  Plus,
  Pointer,
  Trash2,
  X
} from 'lucide-vue-next'
import TreeNodeDialog from './TreeNodeDialog.vue'
import IconsDialog from './IconsDialog.vue'
import { isNumberStr } from '@/utils/generator/utils'
import {
  inputComponents,
  selectComponents
} from '@/utils/generator/config'
import type { FormConf, FormItemConfig, FormOption } from '@/utils/generator/types'
import { resolveMenuIcon } from '@/layout/utils/menuIcon'

defineOptions({
  name: 'RightPanel'
})

const props = defineProps<{
  showField: boolean
  activeData: FormItemConfig
  formConf: FormConf
}>()

const panelData = computed<FormItemConfig>(() => props.activeData)
const panelConf = computed<FormConf>(() => props.formConf)

const emit = defineEmits<{
  (e: 'tag-change', tag: FormItemConfig | undefined): void
}>()

interface DateTypeOption {
  label: string
  value: string
}

interface JustifyOption {
  label: string
  value: string
}

interface TagGroup {
  label: string
  options: FormItemConfig[]
}

const dateTimeFormat: Record<string, string> = {
  date: 'yyyy-MM-dd',
  week: 'yyyy 第 WW 周',
  month: 'yyyy-MM',
  year: 'yyyy',
  datetime: 'yyyy-MM-dd HH:mm:ss',
  daterange: 'yyyy-MM-dd',
  monthrange: 'yyyy-MM',
  datetimerange: 'yyyy-MM-dd HH:mm:ss'
}

const currentTab = ref<string>('field')
const treeDialogVisible = ref(false)
const iconsVisible = ref(false)
const currentIconModel = ref('')
const currentNode = ref<FormOption[]>([])

const dateTypeOptions: DateTypeOption[] = [
  { label: '日(date)', value: 'date' },
  { label: '周(week)', value: 'week' },
  { label: '月(month)', value: 'month' },
  { label: '年(year)', value: 'year' },
  { label: '日期时间(datetime)', value: 'datetime' }
]

const dateRangeTypeOptions: DateTypeOption[] = [
  { label: '日期范围(daterange)', value: 'daterange' },
  { label: '月范围(monthrange)', value: 'monthrange' },
  { label: '日期时间范围(datetimerange)', value: 'datetimerange' }
]

const colorFormatOptions: DateTypeOption[] = [
  { label: 'hex', value: 'hex' },
  { label: 'rgb', value: 'rgb' },
  { label: 'rgba', value: 'rgba' },
  { label: 'hsv', value: 'hsv' },
  { label: 'hsl', value: 'hsl' }
]

const justifyOptions: JustifyOption[] = [
  { label: 'start', value: 'start' },
  { label: 'end', value: 'end' },
  { label: 'center', value: 'center' },
  { label: 'space-around', value: 'space-around' },
  { label: 'space-between', value: 'space-between' }
]

const layoutTreeProps = {
  label(data: FormItemConfig): string {
    return data.componentName || `${data.label}: ${data.vModel}`
  }
}

const documentLink = computed(() => {
  return (
    panelData.value.document
    || 'https://element.eleme.cn/#/zh-CN/component/installation'
  )
})

const dateOptions = computed<DateTypeOption[]>(() => {
  if (
    panelData.value.type !== undefined
    && panelData.value.tag === 'el-date-picker'
  ) {
    if (panelData.value['start-placeholder'] === undefined) {
      return dateTypeOptions
    }
    return dateRangeTypeOptions
  }
  return []
})

const tagList = computed<TagGroup[]>(() => [
  {
    label: '输入型组件',
    options: inputComponents
  },
  {
    label: '选择型组件',
    options: selectComponents
  }
])

const currentIconValue = computed<string | undefined>(() => {
  const val = panelData.value[currentIconModel.value]
  return typeof val === 'string' ? val : undefined
})

const selectableRange = computed<string>({
  get: () => panelData.value['picker-options']?.selectableRange ?? '',
  set: (val: string) => {
    const data = panelData.value
    const pickerOptions = data['picker-options'] ?? {}
    pickerOptions.selectableRange = val
    data['picker-options'] = pickerOptions
  }
})

const cascaderMultiple = computed<boolean>({
  get: () => panelData.value.props?.props?.multiple ?? false,
  set: (val: boolean) => {
    const data = panelData.value
    if (!data.props) {
      data.props = {}
    }
    if (!data.props.props) {
      data.props.props = {}
    }
    data.props.props.multiple = val
  }
})

const optionsModel = computed<FormOption[]>({
  get: () => panelData.value.options ?? [],
  set: (val: FormOption[]) => {
    panelData.value.options = val
  }
})

const optionKeyMap = new WeakMap<FormOption, number>()
let optionKeySeed = 0

function optionKey(item: FormOption): number {
  let key = optionKeyMap.get(item)
  if (key === undefined) {
    key = ++optionKeySeed
    optionKeyMap.set(item, key)
  }
  return key
}

function numberValue(val: unknown): number {
  return typeof val === 'number' ? val : 0
}

function numberOrNull(val: unknown): number | null | undefined {
  if (typeof val === 'number') return val
  if (val === null) return null
  return undefined
}

function setField(key: string, val: unknown): void {
  panelData.value[key] = val
}

function setFormConfNumber(key: 'labelWidth' | 'gutter', val: unknown): void {
  if (typeof val === 'number') {
    panelConf.value[key] = val
  }
}

function setAutosizeField(key: 'minRows' | 'maxRows', val: unknown): void {
  if (!panelData.value.autosize) return
  if (typeof val === 'number') {
    panelData.value.autosize[key] = val
  }
}

function setNumberFromInput(key: string, val: unknown): void {
  if (typeof val === 'string' && val !== '' && !Number.isNaN(Number(val))) {
    panelData.value[key] = Number(val)
  } else {
    panelData.value[key] = val
  }
}

function onSpanInput(val: number | number[]): void {
  panelData.value.span = Array.isArray(val) ? val[0] : val
}

function displayIcon(name?: string): Component {
  return resolveMenuIcon(name) ?? Circle
}

function treeIcon(data: unknown): Component {
  const item = data as FormItemConfig
  return displayIcon(item.tagIcon)
}

function addReg(): void {
  if (!panelData.value.regList) {
    panelData.value.regList = []
  }
  panelData.value.regList.push({
    pattern: '',
    message: ''
  })
}

function removeReg(index: number): void {
  panelData.value.regList?.splice(index, 1)
}

function addSelectItem(): void {
  if (!panelData.value.options) {
    panelData.value.options = []
  }
  panelData.value.options.push({
    label: '',
    value: ''
  })
}

function removeOption(index: number): void {
  panelData.value.options?.splice(index, 1)
}

function addTreeItem(): void {
  const options = panelData.value.options ?? []
  panelData.value.options = options
  treeDialogVisible.value = true
  currentNode.value = options
}

function append(data: unknown): void {
  const item = data as FormOption
  if (!item.children) {
    item.children = []
  }
  treeDialogVisible.value = true
  currentNode.value = item.children
}

function remove(node: unknown, data: unknown): void {
  const item = data as FormOption
  const nodeLike = node as { parent?: { data?: unknown } }
  const parentData = nodeLike.parent?.data
  let children: FormOption[] | undefined
  if (Array.isArray(parentData)) {
    children = parentData as FormOption[]
  } else if (parentData && typeof parentData === 'object') {
    children = (parentData as FormOption).children
  }
  if (!children) return
  const index = children.findIndex(d => d.id === item.id)
  if (index > -1) {
    children.splice(index, 1)
  }
}

function addNode(data: FormOption): void {
  currentNode.value.push(data)
}

function setOptionValue(item: FormOption, val: unknown): void {
  const str = String(val ?? '')
  item.value = isNumberStr(str) ? +str : str
}

function setDefaultValue(val: unknown): string {
  if (Array.isArray(val)) {
    return val.join(',')
  }
  if (typeof val === 'boolean') {
    return `${val}`
  }
  if (val === undefined || val === null) {
    return ''
  }
  return String(val)
}

function onDefaultValueInput(val: unknown): void {
  const str = String(val ?? '')
  const data = panelData.value
  if (Array.isArray(data.defaultValue)) {
    // 数组
    data.defaultValue = str.split(',').map(item => (isNumberStr(item) ? +item : item))
  } else if (['true', 'false'].indexOf(str) > -1) {
    // 布尔
    data.defaultValue = JSON.parse(str) as boolean
  } else {
    // 字符串和数字
    data.defaultValue = isNumberStr(str) ? +str : str
  }
}

function onSwitchValueInput(val: unknown, name: 'active-value' | 'inactive-value'): void {
  const str = String(val ?? '')
  if (['true', 'false'].indexOf(str) > -1) {
    panelData.value[name] = JSON.parse(str) as boolean
  } else {
    panelData.value[name] = isNumberStr(str) ? +str : str
  }
}

function setTimeValue(val: unknown, type?: string): void {
  const str = String(val ?? '')
  const data = panelData.value
  const valueFormat = type === 'week' ? dateTimeFormat.date : str
  data.defaultValue = null
  data['value-format'] = valueFormat
  data.format = str
}

function spanChange(val: number | number[]): void {
  panelConf.value.span = Array.isArray(val) ? val[0] : val
}

function multipleChange(val: unknown): void {
  panelData.value.defaultValue = val ? [] : ''
}

function dateTypeChange(val: unknown): void {
  const key = String(val ?? '')
  setTimeValue(dateTimeFormat[key] ?? '', key)
}

function rangeChange(val: unknown): void {
  panelData.value.defaultValue = val
    ? [panelData.value.min, panelData.value.max]
    : panelData.value.min
}

function rateTextChange(val: unknown): void {
  if (val) panelData.value['show-score'] = false
}

function rateScoreChange(val: unknown): void {
  if (val) panelData.value['show-text'] = false
}

function colorFormatChange(val: unknown): void {
  const str = String(val ?? '')
  panelData.value.defaultValue = null
  panelData.value['show-alpha'] = str.indexOf('a') > -1
  panelData.value.renderKey = +new Date() // 更新renderKey,重新渲染该组件
}

function openIconsDialog(model: string): void {
  iconsVisible.value = true
  currentIconModel.value = model
}

function setIcon(val: string): void {
  panelData.value[currentIconModel.value] = val
}

function tagChange(tagIcon: string): void {
  let target = inputComponents.find(item => item.tagIcon === tagIcon)
  if (!target) target = selectComponents.find(item => item.tagIcon === tagIcon)
  emit('tag-change', target)
}
</script>

<style lang="scss" scoped>
.right-board {
  width: 350px;
  position: absolute;
  right: 0;
  top: 0;
  padding-top: 3px;
  .field-box {
    position: relative;
    height: calc(100vh - 42px);
    box-sizing: border-box;
    overflow: hidden;
  }
  .el-scrollbar {
    height: 100%;
  }
}
.select-item {
  display: flex;
  border: 1px dashed var(--color-border);
  box-sizing: border-box;
  & .close-btn {
    cursor: pointer;
    color: var(--color-danger);
  }
  & .el-input + .el-input {
    margin-left: 4px;
  }
}
.select-item + .select-item {
  margin-top: 4px;
}
.select-item.sortable-chosen {
  border: 1px dashed var(--color-primary);
}
.select-line-icon {
  line-height: 32px;
  font-size: 22px;
  padding: 0 4px;
  color: var(--color-muted);
}
.option-drag {
  cursor: move;
}
.time-range {
  .el-date-editor {
    width: 227px;
  }
  :deep(.el-icon-time) {
    display: none;
  }
}
.document-link {
  position: absolute;
  display: block;
  width: 26px;
  height: 26px;
  top: 0;
  left: 0;
  cursor: pointer;
  background: var(--color-primary);
  z-index: 1;
  border-radius: 0 0 6px 0;
  text-align: center;
  line-height: 26px;
  color: var(--color-on-primary);
  font-size: 18px;
}
.node-label {
  font-size: 14px;
}
.node-icon {
  color: var(--color-muted);
}
.custom-tree-node {
  width: 100%;
  font-size: 14px;
  .node-operation {
    float: right;
  }
  .node-add {
    color: var(--color-primary);
  }
  .node-delete {
    color: var(--color-success);
  }
  .node-add + .node-delete {
    margin-left: 6px;
  }
}
</style>
