package com.xinrun.system.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.xinrun.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Date;

/**
 * GCP Enterprise Subject entity (Organization / Folder + Master SA JSON).
 */
public class GcpSubject extends BaseEntity {
    private static final long serialVersionUID = 1L;

    private Long id;

    @NotBlank(message = "主体名称不能为空")
    @Size(max = 100, message = "主体名称不能超过100个字符")
    private String subjectName;

    @Size(max = 64, message = "Organization ID 不能超过64个字符")
    private String orgId;

    @Size(max = 64, message = "Folder ID 不能超过64个字符")
    private String folderId;

    private String parentResource;

    private String masterSaEmail;

    private String masterProjectId;

    /**
     * Encrypted Master Service Account JSON stored in DB. Never serialized out.
     */
    @JsonIgnore
    private String masterSaJsonEnc;

    /**
     * Write-only plaintext Master SA JSON accepted from create/update requests.
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String masterSaJson;

    private Boolean hasMasterSaJson;

    private String orgPolicyStatus;

    private String orgPolicyMsg;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date lastCheckTime;

    private String status;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName;
    }

    public String getOrgId() {
        return orgId;
    }

    public void setOrgId(String orgId) {
        this.orgId = orgId;
    }

    public String getFolderId() {
        return folderId;
    }

    public void setFolderId(String folderId) {
        this.folderId = folderId;
    }

    public String getParentResource() {
        return parentResource;
    }

    public void setParentResource(String parentResource) {
        this.parentResource = parentResource;
    }

    public String getMasterSaEmail() {
        return masterSaEmail;
    }

    public void setMasterSaEmail(String masterSaEmail) {
        this.masterSaEmail = masterSaEmail;
    }

    public String getMasterProjectId() {
        return masterProjectId;
    }

    public void setMasterProjectId(String masterProjectId) {
        this.masterProjectId = masterProjectId;
    }

    public String getMasterSaJsonEnc() {
        return masterSaJsonEnc;
    }

    public void setMasterSaJsonEnc(String masterSaJsonEnc) {
        this.masterSaJsonEnc = masterSaJsonEnc;
    }

    public String getMasterSaJson() {
        return masterSaJson;
    }

    public void setMasterSaJson(String masterSaJson) {
        this.masterSaJson = masterSaJson;
    }

    public Boolean getHasMasterSaJson() {
        return hasMasterSaJson != null ? hasMasterSaJson : (masterSaJsonEnc != null && !masterSaJsonEnc.isEmpty());
    }

    public void setHasMasterSaJson(Boolean hasMasterSaJson) {
        this.hasMasterSaJson = hasMasterSaJson;
    }

    public String getOrgPolicyStatus() {
        return orgPolicyStatus;
    }

    public void setOrgPolicyStatus(String orgPolicyStatus) {
        this.orgPolicyStatus = orgPolicyStatus;
    }

    public String getOrgPolicyMsg() {
        return orgPolicyMsg;
    }

    public void setOrgPolicyMsg(String orgPolicyMsg) {
        this.orgPolicyMsg = orgPolicyMsg;
    }

    public Date getLastCheckTime() {
        return lastCheckTime;
    }

    public void setLastCheckTime(Date lastCheckTime) {
        this.lastCheckTime = lastCheckTime;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
