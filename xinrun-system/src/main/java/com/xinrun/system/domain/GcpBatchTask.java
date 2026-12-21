package com.xinrun.system.domain;

import com.xinrun.common.core.domain.BaseEntity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * GCP Batch Project Provisioning Task entity.
 */
public class GcpBatchTask extends BaseEntity {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String taskNo;

    @NotNull(message = "请选择所属主体")
    private Long subjectId;

    private Long billingAccountId;
    private String parentResource;

    @NotBlank(message = "项目ID前缀不能为空")
    @Pattern(regexp = "^[a-z][a-z0-9-]{1,15}$", message = "项目前缀须以小写字母开头，仅含小写字母/数字/连字符，长度2-16位")
    private String projectPrefix;

    @NotNull(message = "创建数量不能为空")
    @Min(value = 1, message = "创建数量至少为1")
    @Max(value = 100, message = "单次批量上限为100个项目")
    private Integer targetCount;

    private String enableApis;
    private String saNamePrefix;
    private String grantRole;
    private Integer autoVerify;
    private String verifyModel;
    private String verifyLocation;
    private Integer successCount;
    private Integer failCount;
    private String taskStatus;

    /**
     * 认证方式：JSON_KEY（默认）/ ADC / WIF。
     * 文档 06 章：组织禁止创建密钥时应改用 ADC 或工作负载身份，而不是关闭组织安全策略。
     */
    private String authMode;

    /**
     * 是否创建 JSON 密钥。authMode=JSON_KEY 且组织策略允许时为 1。
     */
    private Integer createKey;

    /**
     * 验收前置校验开关（结算账号 + Vertex API 启用状态）。
     */
    private Integer precheckVerify;

    /**
     * 是否在项目创建后自动配置预算告警（文档 04 章步骤 2）。
     */
    private Integer budgetEnabled;

    /**
     * 预算金额（以 budgetCurrency 计），budgetEnabled=1 时生效。
     */
    private java.math.BigDecimal budgetAmount;

    /**
     * 预算币种，默认 USD。
     */
    private String budgetCurrency;

    /**
     * 告警阈值百分比，逗号分隔，默认 50,90,100。
     */
    private String budgetThresholds;

    /**
     * 密钥有效期天数，用于到期轮换提醒；0 表示不跟踪。
     */
    private Integer keyValidityDays;

    /**
     * Display fields from joined tables.
     */
    private String subjectName;
    private String billingDisplayName;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTaskNo() {
        return taskNo;
    }

    public void setTaskNo(String taskNo) {
        this.taskNo = taskNo;
    }

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public Long getBillingAccountId() {
        return billingAccountId;
    }

    public void setBillingAccountId(Long billingAccountId) {
        this.billingAccountId = billingAccountId;
    }

    public String getParentResource() {
        return parentResource;
    }

    public void setParentResource(String parentResource) {
        this.parentResource = parentResource;
    }

    public String getProjectPrefix() {
        return projectPrefix;
    }

    public void setProjectPrefix(String projectPrefix) {
        this.projectPrefix = projectPrefix;
    }

    public Integer getTargetCount() {
        return targetCount;
    }

    public void setTargetCount(Integer targetCount) {
        this.targetCount = targetCount;
    }

    public String getEnableApis() {
        return enableApis;
    }

    public void setEnableApis(String enableApis) {
        this.enableApis = enableApis;
    }

    public String getSaNamePrefix() {
        return saNamePrefix;
    }

    public void setSaNamePrefix(String saNamePrefix) {
        this.saNamePrefix = saNamePrefix;
    }

    public String getGrantRole() {
        return grantRole;
    }

    public void setGrantRole(String grantRole) {
        this.grantRole = grantRole;
    }

    public Integer getAutoVerify() {
        return autoVerify;
    }

    public void setAutoVerify(Integer autoVerify) {
        this.autoVerify = autoVerify;
    }

    public String getVerifyModel() {
        return verifyModel;
    }

    public void setVerifyModel(String verifyModel) {
        this.verifyModel = verifyModel;
    }

    public String getVerifyLocation() {
        return verifyLocation;
    }

    public void setVerifyLocation(String verifyLocation) {
        this.verifyLocation = verifyLocation;
    }

    public Integer getSuccessCount() {
        return successCount;
    }

    public void setSuccessCount(Integer successCount) {
        this.successCount = successCount;
    }

    public Integer getFailCount() {
        return failCount;
    }

    public void setFailCount(Integer failCount) {
        this.failCount = failCount;
    }

    public String getTaskStatus() {
        return taskStatus;
    }

    public void setTaskStatus(String taskStatus) {
        this.taskStatus = taskStatus;
    }

    public String getAuthMode() {
        return authMode;
    }

    public void setAuthMode(String authMode) {
        this.authMode = authMode;
    }

    public Integer getCreateKey() {
        return createKey;
    }

    public void setCreateKey(Integer createKey) {
        this.createKey = createKey;
    }

    public Integer getPrecheckVerify() {
        return precheckVerify;
    }

    public void setPrecheckVerify(Integer precheckVerify) {
        this.precheckVerify = precheckVerify;
    }

    public Integer getBudgetEnabled() {
        return budgetEnabled;
    }

    public void setBudgetEnabled(Integer budgetEnabled) {
        this.budgetEnabled = budgetEnabled;
    }

    public java.math.BigDecimal getBudgetAmount() {
        return budgetAmount;
    }

    public void setBudgetAmount(java.math.BigDecimal budgetAmount) {
        this.budgetAmount = budgetAmount;
    }

    public String getBudgetCurrency() {
        return budgetCurrency;
    }

    public void setBudgetCurrency(String budgetCurrency) {
        this.budgetCurrency = budgetCurrency;
    }

    public String getBudgetThresholds() {
        return budgetThresholds;
    }

    public void setBudgetThresholds(String budgetThresholds) {
        this.budgetThresholds = budgetThresholds;
    }

    public Integer getKeyValidityDays() {
        return keyValidityDays;
    }

    public void setKeyValidityDays(Integer keyValidityDays) {
        this.keyValidityDays = keyValidityDays;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName;
    }

    public String getBillingDisplayName() {
        return billingDisplayName;
    }

    public void setBillingDisplayName(String billingDisplayName) {
        this.billingDisplayName = billingDisplayName;
    }
}
