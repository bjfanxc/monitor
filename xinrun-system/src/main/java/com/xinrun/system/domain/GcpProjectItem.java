package com.xinrun.system.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.xinrun.common.core.domain.BaseEntity;

/**
 * Provisioned GCP Project item and encrypted SA JSON artifact.
 */
public class GcpProjectItem extends BaseEntity {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long taskId;
    private Long subjectId;
    private Long billingAccountId;
    private String billingAccountName;
    private String projectId;
    private String projectName;
    private String projectNumber;
    private String saEmail;
    private String stepStatus;
    private String lastSuccessStep;
    private String verifyStatus;
    private String verifyMsg;

    @JsonIgnore
    private String saKeyJsonEnc;

    private Boolean hasKeyJson;
    private String errorMsg;
    private Integer retryCount;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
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

    public String getBillingAccountName() {
        return billingAccountName;
    }

    public void setBillingAccountName(String billingAccountName) {
        this.billingAccountName = billingAccountName;
    }

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getProjectNumber() {
        return projectNumber;
    }

    public void setProjectNumber(String projectNumber) {
        this.projectNumber = projectNumber;
    }

    public String getSaEmail() {
        return saEmail;
    }

    public void setSaEmail(String saEmail) {
        this.saEmail = saEmail;
    }

    public String getStepStatus() {
        return stepStatus;
    }

    public void setStepStatus(String stepStatus) {
        this.stepStatus = stepStatus;
    }

    public String getLastSuccessStep() {
        return lastSuccessStep;
    }

    public void setLastSuccessStep(String lastSuccessStep) {
        this.lastSuccessStep = lastSuccessStep;
    }

    public String getVerifyStatus() {
        return verifyStatus;
    }

    public void setVerifyStatus(String verifyStatus) {
        this.verifyStatus = verifyStatus;
    }

    public String getVerifyMsg() {
        return verifyMsg;
    }

    public void setVerifyMsg(String verifyMsg) {
        this.verifyMsg = verifyMsg;
    }

    public String getSaKeyJsonEnc() {
        return saKeyJsonEnc;
    }

    public void setSaKeyJsonEnc(String saKeyJsonEnc) {
        this.saKeyJsonEnc = saKeyJsonEnc;
    }

    public Boolean getHasKeyJson() {
        return hasKeyJson != null ? hasKeyJson : (saKeyJsonEnc != null && !saKeyJsonEnc.isEmpty());
    }

    public void setHasKeyJson(Boolean hasKeyJson) {
        this.hasKeyJson = hasKeyJson;
    }

    public String getErrorMsg() {
        return errorMsg;
    }

    public void setErrorMsg(String errorMsg) {
        this.errorMsg = errorMsg;
    }

    public Integer getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(Integer retryCount) {
        this.retryCount = retryCount;
    }
}
