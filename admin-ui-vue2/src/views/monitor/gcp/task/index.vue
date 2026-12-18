<template>
  <div class="app-container">
    <el-row :gutter="16">
      <!-- 左侧：批量任务列表 -->
      <el-col :span="10">
        <el-card shadow="never">
          <div slot="header" style="display: flex; justify-content: space-between; align-items: center">
            <span style="font-weight: 600">批量开通批次</span>
            <div>
              <el-button type="primary" size="mini" icon="el-icon-plus" @click="openCreateDialog" v-hasPermi="['monitor:gcp:task:add']">发起批量开通</el-button>
              <el-button size="mini" icon="el-icon-refresh" @click="getTaskList">刷新</el-button>
            </div>
          </div>

          <el-form :model="taskQuery" size="mini" :inline="true" style="margin-bottom: 10px">
            <el-form-item>
              <el-select v-model="taskQuery.subjectId" placeholder="按主体筛选" clearable style="width: 150px" @change="getTaskList">
                <el-option v-for="s in subjectOptions" :key="s.id" :label="s.subjectName" :value="s.id" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-select v-model="taskQuery.taskStatus" placeholder="任务状态" clearable style="width: 120px" @change="getTaskList">
                <el-option label="执行中" value="RUNNING" />
                <el-option label="全部完成" value="DONE" />
                <el-option label="部分失败" value="PARTIAL_FAIL" />
                <el-option label="失败" value="FAILED" />
              </el-select>
            </el-form-item>
          </el-form>

          <el-table
            v-loading="taskLoading"
            :data="taskList"
            highlight-current-row
            size="small"
            @current-change="handleSelectTask"
          >
            <el-table-column label="任务编号 / 主体" min-width="150">
              <template slot-scope="scope">
                <div style="font-weight: 600; color: #303133">{{ scope.row.taskNo }}</div>
                <div style="font-size: 12px; color: #909399">{{ scope.row.subjectName || '-' }} · {{ scope.row.projectPrefix }}</div>
              </template>
            </el-table-column>
            <el-table-column label="进度" width="100" align="center">
              <template slot-scope="scope">
                <span style="color: #67C23A; font-weight: 600">{{ scope.row.successCount }}</span>
                <span> / {{ scope.row.targetCount }}</span>
                <div v-if="scope.row.failCount > 0" style="font-size: 12px; color: #F56C6C">失败 {{ scope.row.failCount }}</div>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90" align="center">
              <template slot-scope="scope">
                <el-tag :type="taskTagType(scope.row.taskStatus)" size="mini">{{ taskStatusLabel(scope.row.taskStatus) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="95" align="center">
              <template slot-scope="scope">
                <el-button
                  v-if="scope.row.failCount > 0"
                  type="text"
                  size="mini"
                  @click.stop="handleRetryFailed(scope.row)"
                  v-hasPermi="['monitor:gcp:task:retry']"
                >续跑</el-button>
                <el-button
                  type="text"
                  size="mini"
                  style="color: #F56C6C"
                  @click.stop="handleDeleteTask(scope.row)"
                  v-hasPermi="['monitor:gcp:task:remove']"
                >删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <pagination
            v-show="taskTotal > 0"
            :total="taskTotal"
            :page.sync="taskQuery.pageNum"
            :limit.sync="taskQuery.pageSize"
            layout="total, prev, pager, next"
            @pagination="getTaskList"
          />
        </el-card>
      </el-col>

      <!-- 右侧：选中批次的项目明细与 JSON 产物 -->
      <el-col :span="14">
        <el-card shadow="never">
          <div slot="header" style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px">
            <div>
              <span style="font-weight: 600">项目明细与 JSON 产物</span>
              <el-tag v-if="selectedTask" size="mini" style="margin-left: 8px">{{ selectedTask.taskNo }}</el-tag>
            </div>
            <div v-if="selectedTask">
              <el-button
                size="mini"
                type="success"
                plain
                icon="el-icon-download"
                @click="handleExportZip"
                v-hasPermi="['monitor:gcp:task:export']"
              >打包下载 ZIP</el-button>
              <el-button
                size="mini"
                type="primary"
                plain
                icon="el-icon-document"
                @click="handleExportManifest"
                v-hasPermi="['monitor:gcp:task:export']"
              >导出 Manifest JSON</el-button>
              <el-button size="mini" icon="el-icon-refresh" @click="getItemList">刷新</el-button>
            </div>
          </div>

          <div v-if="!selectedTask" style="text-align: center; padding: 60px 0; color: #909399">
            请在左侧选择一个批次任务，或点击“发起批量开通”
          </div>

          <template v-else>
            <el-table v-loading="itemLoading" :data="itemList" size="small" border>
              <el-table-column label="Project ID / Number" min-width="190">
                <template slot-scope="scope">
                  <div style="font-family: monospace; font-weight: 600">{{ scope.row.projectId }}</div>
                  <div style="font-size: 12px; color: #909399">
                    No: {{ scope.row.projectNumber || '-' }}
                    <span v-if="scope.row.billingAccountName"> · 结算: {{ scope.row.billingAccountName.replace('billingAccounts/', '') }}</span>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="流水线阶段" width="130" align="center">
                <template slot-scope="scope">
                  <el-tag :type="stepTagType(scope.row.stepStatus)" size="mini">{{ stepLabel(scope.row.stepStatus) }}</el-tag>
                  <div v-if="scope.row.stepStatus === 'FAILED'" style="font-size: 11px; color: #909399">
                    断点: {{ stepLabel(scope.row.lastSuccessStep) }}
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="Vertex 验收" width="110" align="center">
                <template slot-scope="scope">
                  <el-tooltip :content="scope.row.verifyMsg || '未验收'" placement="top">
                    <el-tag :type="verifyTagType(scope.row.verifyStatus)" size="mini">{{ scope.row.verifyStatus }}</el-tag>
                  </el-tooltip>
                </template>
              </el-table-column>
              <el-table-column label="错误信息" prop="errorMsg" min-width="150" show-overflow-tooltip />
              <el-table-column label="操作" width="210" align="center" fixed="right">
                <template slot-scope="scope">
                  <el-button
                    v-if="scope.row.hasKeyJson"
                    type="text"
                    size="mini"
                    @click="handlePreviewJson(scope.row)"
                    v-hasPermi="['monitor:gcp:task:export']"
                  >查看JSON</el-button>
                  <el-button
                    v-if="scope.row.hasKeyJson"
                    type="text"
                    size="mini"
                    @click="handleDownloadItemJson(scope.row)"
                    v-hasPermi="['monitor:gcp:task:export']"
                  >下载</el-button>
                  <el-button
                    v-if="scope.row.hasKeyJson"
                    type="text"
                    size="mini"
                    @click="handleVerifyItem(scope.row)"
                    v-hasPermi="['monitor:gcp:task:retry']"
                  >验收</el-button>
                  <el-button
                    v-if="scope.row.stepStatus === 'FAILED'"
                    type="text"
                    size="mini"
                    style="color: #E6A23C"
                    @click="handleRetryItem(scope.row)"
                    v-hasPermi="['monitor:gcp:task:retry']"
                  >断点续跑</el-button>
                </template>
              </el-table-column>
            </el-table>

            <pagination
              v-show="itemTotal > 0"
              :total="itemTotal"
              :page.sync="itemQuery.pageNum"
              :limit.sync="itemQuery.pageSize"
              @pagination="getItemList"
            />
          </template>
        </el-card>
      </el-col>
    </el-row>

    <!-- 发起批量开通弹窗 -->
    <el-dialog title="发起 GCP 批量开通任务" :visible.sync="createOpen" width="660px" append-to-body>
      <el-form ref="createForm" :model="createForm" :rules="createRules" label-width="135px">
        <el-form-item label="企业主体" prop="subjectId">
          <el-select v-model="createForm.subjectId" placeholder="请选择企业主体" style="width: 100%" @change="handleSubjectChange">
            <el-option
              v-for="s in subjectOptions"
              :key="s.id"
              :label="s.subjectName + ' (' + (s.parentResource || '无Org') + ')'"
              :value="s.id"
            />
          </el-select>
          <div v-if="selectedSubjectInfo && selectedSubjectInfo.orgPolicyStatus === 'BLOCKED'" style="color: #F56C6C; font-size: 12px; margin-top: 4px">
            注意：该主体密钥创建策略处于受限拦截(BLOCKED)，请先在“企业主体与结算单”页面点击“一键豁免”。
          </div>
        </el-form-item>

        <el-form-item label="绑定结算单" prop="billingAccountId">
          <el-select v-model="createForm.billingAccountId" placeholder="留空则按优先级自动选择可用结算单" clearable style="width: 100%">
            <el-option
              v-for="b in billingOptions"
              :key="b.id"
              :label="b.displayName + ' (' + b.billingAccountId + ') 已绑 ' + b.linkedCount + (b.maxProjectLimit > 0 ? '/' + b.maxProjectLimit : '')"
              :value="b.id"
              :disabled="b.isOpen !== 1 || b.status !== '0'"
            />
          </el-select>
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="项目ID前缀" prop="projectPrefix">
              <el-input v-model="createForm.projectPrefix" placeholder="例如 corp-gemini" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="批量创建数量" prop="targetCount">
              <el-input-number v-model="createForm.targetCount" :min="1" :max="100" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="目标父级(可选)" prop="parentResource">
          <el-input v-model="createForm.parentResource" placeholder="留空默认使用主体的 Org/Folder，可填 folders/123456" />
        </el-form-item>

        <el-form-item label="启用 API 服务" prop="enableApis">
          <el-input v-model="createForm.enableApis" placeholder='JSON数组或逗号分隔，默认 ["iam.googleapis.com","aiplatform.googleapis.com"]' />
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="SA 名称前缀" prop="saNamePrefix">
              <el-input v-model="createForm.saNamePrefix" placeholder="默认 vertex-gemini-runner" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="授予项目角色" prop="grantRole">
              <el-input v-model="createForm.grantRole" placeholder="默认 roles/aiplatform.user" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="生成后自动验收">
              <el-switch v-model="createForm.autoVerify" :active-value="1" :inactive-value="0" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="验收模型" label-width="80px">
              <el-input v-model="createForm.verifyModel" placeholder="gemini-3.8-flash" :disabled="createForm.autoVerify !== 1" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="端点地区" label-width="80px">
              <el-input v-model="createForm.verifyLocation" placeholder="global" :disabled="createForm.autoVerify !== 1" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <div slot="footer" class="dialog-footer">
        <el-button type="primary" :loading="submitting" @click="submitCreateTask">立即发起</el-button>
        <el-button @click="createOpen = false">取 消</el-button>
      </div>
    </el-dialog>

    <!-- JSON 预览弹窗 -->
    <el-dialog :title="'SA 密钥 JSON - ' + previewData.projectId" :visible.sync="previewOpen" width="660px" append-to-body>
      <div style="margin-bottom: 10px; font-size: 13px; color: #606266">
        Service Account: {{ previewData.saEmail }}
      </div>
      <el-input v-model="previewData.json" type="textarea" :rows="16" readonly style="font-family: monospace" />
      <div slot="footer" class="dialog-footer">
        <el-button type="primary" icon="el-icon-document-copy" @click="copyPreviewJson">复制 JSON</el-button>
        <el-button @click="previewOpen = false">关 闭</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import {
  getGcpSubjectOptions,
  listGcpBilling,
  listGcpTask,
  createGcpTask,
  delGcpTask,
  retryGcpTaskFailed,
  listGcpItems,
  retryGcpItem,
  verifyGcpItem,
  getGcpItemKeyJson,
  downloadGcpItemJson,
  exportGcpTaskZip,
  exportGcpTaskManifest
} from "@/api/monitor/gcp"

export default {
  name: "GcpProvisionTask",
  data() {
    return {
      subjectOptions: [],
      billingOptions: [],
      taskLoading: false,
      taskList: [],
      taskTotal: 0,
      taskQuery: {
        pageNum: 1,
        pageSize: 10,
        subjectId: undefined,
        taskStatus: undefined
      },
      selectedTask: null,
      itemLoading: false,
      itemList: [],
      itemTotal: 0,
      itemQuery: {
        pageNum: 1,
        pageSize: 20,
        taskId: undefined
      },
      createOpen: false,
      submitting: false,
      createForm: {},
      createRules: {
        subjectId: [{ required: true, message: "请选择企业主体", trigger: "change" }],
        projectPrefix: [
          { required: true, message: "请输入项目ID前缀", trigger: "blur" },
          { pattern: /^[a-z][a-z0-9-]{1,15}$/, message: "须以小写字母开头，仅含小写字母/数字/连字符(2-16位)", trigger: "blur" }
        ],
        targetCount: [{ required: true, message: "请输入创建数量", trigger: "blur" }]
      },
      previewOpen: false,
      previewData: {
        projectId: "",
        saEmail: "",
        json: ""
      },
      pollTimer: null
    }
  },
  computed: {
    selectedSubjectInfo() {
      return this.subjectOptions.find(s => s.id === this.createForm.subjectId) || null
    }
  },
  created() {
    this.loadSubjectOptions()
    this.getTaskList()
  },
  beforeDestroy() {
    this.stopPolling()
  },
  methods: {
    loadSubjectOptions() {
      getGcpSubjectOptions().then(res => {
        this.subjectOptions = res.data || []
      })
    },
    getTaskList() {
      this.taskLoading = true
      listGcpTask(this.taskQuery).then(res => {
        this.taskList = res.rows || []
        this.taskTotal = res.total || 0
        this.taskLoading = false
        if (this.selectedTask) {
          const updated = this.taskList.find(t => t.id === this.selectedTask.id)
          if (updated) {
            this.selectedTask = updated
          }
        } else if (this.taskList.length > 0) {
          this.handleSelectTask(this.taskList[0])
        }
        this.syncPollingState()
      }).catch(() => {
        this.taskLoading = false
      })
    },
    handleSelectTask(row) {
      if (!row) return
      this.selectedTask = row
      this.itemQuery.taskId = row.id
      this.itemQuery.pageNum = 1
      this.getItemList()
    },
    getItemList() {
      if (!this.selectedTask) return
      this.itemLoading = true
      listGcpItems(this.itemQuery).then(res => {
        this.itemList = res.rows || []
        this.itemTotal = res.total || 0
        this.itemLoading = false
      }).catch(() => {
        this.itemLoading = false
      })
    },
    syncPollingState() {
      const hasRunning = this.taskList.some(t => t.taskStatus === "RUNNING" || t.taskStatus === "PENDING")
      if (hasRunning && !this.pollTimer) {
        this.pollTimer = setInterval(() => {
          this.getTaskList()
          if (this.selectedTask) {
            this.getItemList()
          }
        }, 4000)
      } else if (!hasRunning) {
        this.stopPolling()
      }
    },
    stopPolling() {
      if (this.pollTimer) {
        clearInterval(this.pollTimer)
        this.pollTimer = null
      }
    },
    openCreateDialog() {
      this.loadSubjectOptions()
      this.billingOptions = []
      this.createForm = {
        subjectId: undefined,
        billingAccountId: undefined,
        parentResource: undefined,
        projectPrefix: "corp-gemini",
        targetCount: 5,
        enableApis: '["iam.googleapis.com","aiplatform.googleapis.com"]',
        saNamePrefix: "vertex-gemini-runner",
        grantRole: "roles/aiplatform.user",
        autoVerify: 1,
        verifyModel: "gemini-3.8-flash",
        verifyLocation: "global"
      }
      this.createOpen = true
      this.$nextTick(() => {
        this.$refs.createForm && this.$refs.createForm.clearValidate()
      })
    },
    handleSubjectChange(subjectId) {
      this.createForm.billingAccountId = undefined
      if (!subjectId) {
        this.billingOptions = []
        return
      }
      listGcpBilling({ subjectId }).then(res => {
        this.billingOptions = res.data || []
      })
    },
    submitCreateTask() {
      this.$refs.createForm.validate(valid => {
        if (!valid) return
        this.submitting = true
        createGcpTask(this.createForm).then(res => {
          this.submitting = false
          this.createOpen = false
          this.$modal.msgSuccess("批量开通任务已发起，后台异步执行中")
          this.selectedTask = res.data
          this.getTaskList()
          if (res.data && res.data.id) {
            this.itemQuery.taskId = res.data.id
            this.getItemList()
          }
        }).catch(() => {
          this.submitting = false
        })
      })
    },
    handleRetryFailed(row) {
      retryGcpTaskFailed(row.id).then(() => {
        this.$modal.msgSuccess("已提交失败项断点续跑")
        this.getTaskList()
        if (this.selectedTask && this.selectedTask.id === row.id) {
          this.getItemList()
        }
      })
    },
    handleRetryItem(row) {
      retryGcpItem(row.id).then(() => {
        this.$modal.msgSuccess("已提交单项目断点续跑")
        this.getTaskList()
        this.getItemList()
      })
    },
    handleVerifyItem(row) {
      const loading = this.$loading({ text: "正在调用 Vertex Gemini 验证连通性...", spinner: "el-icon-loading" })
      verifyGcpItem(row.id).then(res => {
        loading.close()
        const updated = res.data || {}
        this.$modal.msg(updated.verifyStatus === "PASS" ? "验收通过：" + updated.verifyMsg : "验收未通过：" + updated.verifyMsg)
        this.getItemList()
      }).catch(() => {
        loading.close()
      })
    },
    handlePreviewJson(row) {
      getGcpItemKeyJson(row.id).then(res => {
        const d = res.data || {}
        try {
          d.json = JSON.stringify(JSON.parse(d.json), null, 2)
        } catch (e) {
          // keep raw
        }
        this.previewData = d
        this.previewOpen = true
      })
    },
    copyPreviewJson() {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(this.previewData.json).then(() => {
          this.$modal.msgSuccess("JSON 已复制到剪贴板")
        })
      } else {
        this.$modal.msgWarning("当前浏览器不支持剪贴板 API，请手动复制")
      }
    },
    handleDownloadItemJson(row) {
      downloadGcpItemJson(row.id, row.projectId)
    },
    handleExportZip() {
      if (!this.selectedTask) return
      exportGcpTaskZip(this.selectedTask.id, this.selectedTask.taskNo)
    },
    handleExportManifest() {
      if (!this.selectedTask) return
      exportGcpTaskManifest(this.selectedTask.id, this.selectedTask.taskNo)
    },
    handleDeleteTask(row) {
      this.$modal.confirm("确认删除批次任务 " + row.taskNo + " 及其项目记录吗？（不会删除 GCP 云上已创建的项目）").then(() => {
        return delGcpTask(row.id)
      }).then(() => {
        if (this.selectedTask && this.selectedTask.id === row.id) {
          this.selectedTask = null
          this.itemList = []
        }
        this.getTaskList()
        this.$modal.msgSuccess("删除成功")
      }).catch(() => {})
    },
    taskTagType(status) {
      if (status === "DONE") return "success"
      if (status === "RUNNING" || status === "PENDING") return ""
      if (status === "PARTIAL_FAIL") return "warning"
      return "danger"
    },
    taskStatusLabel(status) {
      const map = {
        PENDING: "排队中",
        RUNNING: "执行中",
        DONE: "已完成",
        PARTIAL_FAIL: "部分失败",
        FAILED: "失败"
      }
      return map[status] || status
    },
    stepTagType(step) {
      if (step === "SUCCESS") return "success"
      if (step === "FAILED") return "danger"
      if (step === "INIT") return "info"
      return ""
    },
    stepLabel(step) {
      const map = {
        INIT: "初始化",
        PROJECT_CREATED: "已建项目",
        BILLING_LINKED: "已绑结算",
        API_ENABLED: "已开API",
        SA_CREATED: "已建SA",
        KEY_CREATED: "已出Key",
        SUCCESS: "已完成",
        FAILED: "失败"
      }
      return map[step] || step
    },
    verifyTagType(status) {
      if (status === "PASS") return "success"
      if (status === "FAIL") return "danger"
      if (status === "SKIPPED") return "info"
      return "warning"
    }
  }
}
</script>
