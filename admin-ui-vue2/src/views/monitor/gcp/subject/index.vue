<template>
  <div class="app-container">
    <el-alert
      title="企业主体接入提示：上传母体 Service Account JSON 并配置 Organization ID / Folder ID。系统默认支持对新组织常见的禁用密钥策略（constraints/iam.disableServiceAccountKeyCreation）进行体检与一键尝试豁免。"
      type="info"
      show-icon
      :closable="false"
      style="margin-bottom: 16px"
    />

    <el-form ref="queryForm" :model="queryParams" size="small" :inline="true" v-show="showSearch" label-width="90px">
      <el-form-item label="主体名称" prop="subjectName">
        <el-input v-model="queryParams.subjectName" placeholder="请输入主体名称" clearable style="width: 200px" @keyup.enter.native="handleQuery" />
      </el-form-item>
      <el-form-item label="组织ID" prop="orgId">
        <el-input v-model="queryParams.orgId" placeholder="请输入 Organization ID" clearable style="width: 200px" @keyup.enter.native="handleQuery" />
      </el-form-item>
      <el-form-item label="密钥策略" prop="orgPolicyStatus">
        <el-select v-model="queryParams.orgPolicyStatus" placeholder="全部状态" clearable style="width: 150px">
          <el-option label="允许创建(ALLOWED)" value="ALLOWED" />
          <el-option label="受限拦截(BLOCKED)" value="BLOCKED" />
          <el-option label="未检测(UNKNOWN)" value="UNKNOWN" />
          <el-option label="检测异常(ERROR)" value="ERROR" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="el-icon-search" size="mini" @click="handleQuery">搜索</el-button>
        <el-button icon="el-icon-refresh" size="mini" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="el-icon-plus" size="mini" @click="handleAdd" v-hasPermi="['monitor:gcp:subject:add']">新增企业主体</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="el-icon-delete" size="mini" :disabled="multiple" @click="handleDelete" v-hasPermi="['monitor:gcp:subject:remove']">删除</el-button>
      </el-col>
      <right-toolbar :showSearch.sync="showSearch" @queryTable="getList" />
    </el-row>

    <el-table v-loading="loading" :data="subjectList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="50" align="center" />
      <el-table-column label="ID" align="center" prop="id" width="70" />
      <el-table-column label="主体名称" align="left" prop="subjectName" min-width="150" show-overflow-tooltip />
      <el-table-column label="父级资源 (Org / Folder)" align="left" prop="parentResource" min-width="180">
        <template slot-scope="scope">
          <span v-if="scope.row.parentResource">{{ scope.row.parentResource }}</span>
          <el-tag v-else type="info" size="mini">未绑定层级</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="母体服务账号" align="left" prop="masterSaEmail" min-width="220" show-overflow-tooltip />
      <el-table-column label="密钥创建策略" align="center" prop="orgPolicyStatus" width="140">
        <template slot-scope="scope">
          <el-tooltip :content="scope.row.orgPolicyMsg || '尚未执行组织策略体检'" placement="top">
            <el-tag :type="policyTagType(scope.row.orgPolicyStatus)" size="small">
              {{ policyLabel(scope.row.orgPolicyStatus) }}
            </el-tag>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="状态" align="center" prop="status" width="80">
        <template slot-scope="scope">
          <dict-tag :options="dict.type.sys_normal_disable" :value="scope.row.status" />
        </template>
      </el-table-column>
      <el-table-column label="最后体检时间" align="center" prop="lastCheckTime" width="160" />
      <el-table-column label="操作" align="center" width="330" fixed="right">
        <template slot-scope="scope">
          <el-button size="mini" type="text" icon="el-icon-bank-card" @click="openBillingDrawer(scope.row)" v-hasPermi="['monitor:gcp:subject:query']">结算单</el-button>
          <el-button size="mini" type="text" icon="el-icon-first-aid-kit" @click="handleCheckPolicy(scope.row)" v-hasPermi="['monitor:gcp:subject:sync']">检测策略</el-button>
          <el-button size="mini" type="text" icon="el-icon-unlock" @click="handleExemptPolicy(scope.row)" v-hasPermi="['monitor:gcp:subject:sync']">一键豁免</el-button>
          <el-button size="mini" type="text" icon="el-icon-edit" @click="handleUpdate(scope.row)" v-hasPermi="['monitor:gcp:subject:edit']">修改</el-button>
          <el-button size="mini" type="text" icon="el-icon-delete" @click="handleDelete(scope.row)" v-hasPermi="['monitor:gcp:subject:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" :page.sync="queryParams.pageNum" :limit.sync="queryParams.pageSize" @pagination="getList" />

    <!-- 新增/修改主体弹窗 -->
    <el-dialog :title="title" :visible.sync="open" width="680px" append-to-body>
      <el-form ref="form" :model="form" :rules="rules" label-width="130px">
        <el-form-item label="主体名称" prop="subjectName">
          <el-input v-model="form.subjectName" placeholder="例如：XX公司GCP主组织" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="Organization ID" prop="orgId">
              <el-input v-model="form.orgId" placeholder="例如：123456789012" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="默认 Folder ID" prop="folderId">
              <el-input v-model="form.folderId" placeholder="可选，填写则优先建在该文件夹下" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="读取 JSON 文件">
          <input ref="saFileInput" type="file" accept=".json,application/json" style="display: none" @change="handleSaFileChange" />
          <el-button size="small" icon="el-icon-upload2" @click="$refs.saFileInput.click()">从本地选择母体 SA JSON</el-button>
          <span class="el-form-item__tip" style="margin-left: 10px; color: #909399; font-size: 12px">
            JSON 将使用 AES-GCM 加密入库
          </span>
        </el-form-item>
        <el-form-item label="母体 SA JSON" prop="masterSaJson">
          <el-input
            v-model="form.masterSaJson"
            type="textarea"
            :rows="7"
            :placeholder="form.id ? '留空表示保持原母体 JSON 不变，如需更换请粘贴新的 service_account JSON' : '请粘贴完整的 Google Cloud Service Account JSON（type 为 service_account）'"
          />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio v-for="dict in dict.type.sys_normal_disable" :key="dict.value" :label="dict.value">{{ dict.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="可记录主体权限、结算主体说明等" />
        </el-form-item>
      </el-form>
      <div slot="footer" class="dialog-footer">
        <el-button type="primary" @click="submitForm">确 定</el-button>
        <el-button @click="cancel">取 消</el-button>
      </div>
    </el-dialog>

    <!-- 结算单管理抽屉 -->
    <el-drawer :title="'结算单管理 - ' + currentSubject.subjectName" :visible.sync="billingDrawerVisible" size="65%">
      <div style="padding: 0 20px 20px 20px">
        <div style="margin-bottom: 12px; display: flex; justify-content: space-between; align-items: center">
          <span style="color: #606266; font-size: 13px">
            母体：{{ currentSubject.masterSaEmail || '-' }}
          </span>
          <el-button
            type="primary"
            size="small"
            icon="el-icon-refresh"
            :loading="syncingBilling"
            @click="handleSyncBilling"
            v-hasPermi="['monitor:gcp:subject:sync']"
          >
            从 GCP 同步结算单
          </el-button>
        </div>

        <el-table v-loading="billingLoading" :data="billingList" border>
          <el-table-column label="结算账号 ID" prop="billingAccountId" min-width="170" />
          <el-table-column label="显示名称" prop="displayName" min-width="150" show-overflow-tooltip />
          <el-table-column label="币种" prop="currencyCode" width="75" align="center" />
          <el-table-column label="GCP 状态" prop="isOpen" width="95" align="center">
            <template slot-scope="scope">
              <el-tag :type="scope.row.isOpen === 1 ? 'success' : 'danger'" size="mini">
                {{ scope.row.isOpen === 1 ? '开启' : '关闭' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="已绑/上限" width="110" align="center">
            <template slot-scope="scope">
              {{ scope.row.linkedCount }} / {{ scope.row.maxProjectLimit === 0 ? '不限' : scope.row.maxProjectLimit }}
            </template>
          </el-table-column>
          <el-table-column label="绑定上限(0不限)" width="140" align="center">
            <template slot-scope="scope">
              <el-input-number v-model="scope.row.maxProjectLimit" :min="0" :step="1" size="mini" style="width: 110px" />
            </template>
          </el-table-column>
          <el-table-column label="优先级" width="120" align="center">
            <template slot-scope="scope">
              <el-input-number v-model="scope.row.priority" :min="1" :step="1" size="mini" style="width: 95px" />
            </template>
          </el-table-column>
          <el-table-column label="启用" width="80" align="center">
            <template slot-scope="scope">
              <el-switch v-model="scope.row.status" active-value="0" inactive-value="1" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90" align="center">
            <template slot-scope="scope">
              <el-button type="text" size="mini" @click="handleSaveBillingConfig(scope.row)" v-hasPermi="['monitor:gcp:subject:edit']">保存</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>

<script>
import {
  listGcpSubject,
  getGcpSubject,
  addGcpSubject,
  updateGcpSubject,
  delGcpSubject,
  listGcpBilling,
  syncGcpBilling,
  updateGcpBilling,
  checkGcpOrgPolicy,
  exemptGcpOrgPolicy
} from "@/api/monitor/gcp"

export default {
  name: "GcpSubject",
  dicts: ["sys_normal_disable"],
  data() {
    const validateSaJson = (rule, value, callback) => {
      if (!this.form.id && !value) {
        callback(new Error("请填写或上传母体 SA JSON"))
        return
      }
      if (value) {
        try {
          const parsed = JSON.parse(value)
          if (parsed.type !== "service_account" || !parsed.client_email || !parsed.private_key) {
            callback(new Error("JSON 必须包含 type=service_account、client_email 和 private_key"))
            return
          }
        } catch (e) {
          callback(new Error("母体 SA JSON 格式错误"))
          return
        }
      }
      callback()
    }

    return {
      loading: false,
      ids: [],
      multiple: true,
      showSearch: true,
      total: 0,
      subjectList: [],
      title: "",
      open: false,
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        subjectName: undefined,
        orgId: undefined,
        orgPolicyStatus: undefined
      },
      form: {},
      rules: {
        subjectName: [{ required: true, message: "主体名称不能为空", trigger: "blur" }],
        masterSaJson: [{ validator: validateSaJson, trigger: "blur" }]
      },
      billingDrawerVisible: false,
      billingLoading: false,
      syncingBilling: false,
      currentSubject: {},
      billingList: []
    }
  },
  created() {
    this.getList()
  },
  methods: {
    getList() {
      this.loading = true
      listGcpSubject(this.queryParams).then(res => {
        this.subjectList = res.rows || []
        this.total = res.total || 0
        this.loading = false
      }).catch(() => {
        this.loading = false
      })
    },
    policyTagType(status) {
      if (status === "ALLOWED") return "success"
      if (status === "BLOCKED") return "danger"
      if (status === "ERROR") return "warning"
      return "info"
    },
    policyLabel(status) {
      const map = {
        ALLOWED: "允许建Key",
        BLOCKED: "策略拦截",
        ERROR: "检测异常",
        UNKNOWN: "未体检"
      }
      return map[status] || status || "未体检"
    },
    handleQuery() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    resetQuery() {
      this.resetForm("queryForm")
      this.handleQuery()
    },
    handleSelectionChange(selection) {
      this.ids = selection.map(item => item.id)
      this.multiple = !selection.length
    },
    reset() {
      this.form = {
        id: undefined,
        subjectName: undefined,
        orgId: undefined,
        folderId: undefined,
        masterSaJson: undefined,
        status: "0",
        remark: undefined
      }
      this.resetForm("form")
    },
    handleAdd() {
      this.reset()
      this.open = true
      this.title = "新增企业主体"
    },
    handleUpdate(row) {
      this.reset()
      getGcpSubject(row.id).then(res => {
        this.form = {
          ...res.data,
          masterSaJson: undefined
        }
        this.open = true
        this.title = "修改企业主体"
      })
    },
    handleSaFileChange(event) {
      const file = event.target.files && event.target.files[0]
      if (!file) return
      const reader = new FileReader()
      reader.onload = e => {
        this.$set(this.form, "masterSaJson", e.target.result)
        this.$modal.msgSuccess("已读取 JSON 文件：" + file.name)
      }
      reader.readAsText(file)
      event.target.value = ""
    },
    submitForm() {
      this.$refs["form"].validate(valid => {
        if (!valid) return
        if (this.form.id) {
          updateGcpSubject(this.form).then(() => {
            this.$modal.msgSuccess("修改成功")
            this.open = false
            this.getList()
          })
        } else {
          addGcpSubject(this.form).then(() => {
            this.$modal.msgSuccess("新增成功，建议接着点击“结算单”同步并“检测策略”")
            this.open = false
            this.getList()
          })
        }
      })
    },
    cancel() {
      this.open = false
      this.reset()
    },
    handleDelete(row) {
      const ids = row && row.id ? row.id : this.ids
      this.$modal.confirm('确认删除选中的企业主体吗？').then(() => {
        return delGcpSubject(ids)
      }).then(() => {
        this.getList()
        this.$modal.msgSuccess("删除成功")
      }).catch(() => {})
    },
    handleCheckPolicy(row) {
      const loading = this.$loading({ text: "正在向 GCP 检测密钥策略...", spinner: "el-icon-loading" })
      checkGcpOrgPolicy(row.id).then(res => {
        loading.close()
        const updated = res.data || {}
        this.$alert(updated.orgPolicyMsg || "检测完成", "策略检测结果：" + this.policyLabel(updated.orgPolicyStatus), {
          type: updated.orgPolicyStatus === "ALLOWED" ? "success" : "warning"
        })
        this.getList()
      }).catch(() => {
        loading.close()
      })
    },
    handleExemptPolicy(row) {
      this.$modal.confirm("将尝试通过 Org Policy API v2 在该主体的 Organization/Folder 上设置 iam.disableServiceAccountKeyCreation = enforce:false，是否继续？").then(() => {
        const loading = this.$loading({ text: "正在尝试一键豁免密钥策略...", spinner: "el-icon-loading" })
        return exemptGcpOrgPolicy(row.id).then(res => {
          loading.close()
          const updated = res.data || {}
          this.$alert(updated.orgPolicyMsg || "操作完成", "一键豁免结果：" + this.policyLabel(updated.orgPolicyStatus), {
            type: updated.orgPolicyStatus === "ALLOWED" ? "success" : "warning"
          })
          this.getList()
        }).catch(() => {
          loading.close()
        })
      }).catch(() => {})
    },
    openBillingDrawer(row) {
      this.currentSubject = row
      this.billingDrawerVisible = true
      this.loadBillingList()
    },
    loadBillingList() {
      if (!this.currentSubject.id) return
      this.billingLoading = true
      listGcpBilling({ subjectId: this.currentSubject.id }).then(res => {
        this.billingList = res.data || []
        this.billingLoading = false
      }).catch(() => {
        this.billingLoading = false
      })
    },
    handleSyncBilling() {
      this.syncingBilling = true
      syncGcpBilling(this.currentSubject.id).then(res => {
        this.billingList = res.data || []
        this.syncingBilling = false
        this.$modal.msgSuccess("已同步 " + this.billingList.length + " 个结算单")
      }).catch(() => {
        this.syncingBilling = false
      })
    },
    handleSaveBillingConfig(row) {
      updateGcpBilling({
        id: row.id,
        maxProjectLimit: row.maxProjectLimit,
        priority: row.priority,
        status: row.status
      }).then(() => {
        this.$modal.msgSuccess("结算单配置已更新")
      })
    }
  }
}
</script>
