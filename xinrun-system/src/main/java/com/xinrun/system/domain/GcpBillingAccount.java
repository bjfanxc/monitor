package com.xinrun.system.domain;

import com.xinrun.common.core.domain.BaseEntity;

/**
 * GCP Cloud Billing Account entity under a Subject.
 */
public class GcpBillingAccount extends BaseEntity {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long subjectId;
    private String billingAccountName;
    private String billingAccountId;
    private String displayName;
    private String currencyCode;
    private Integer isOpen;
    private Integer linkedCount;
    private Integer maxProjectLimit;
    private Integer priority;
    private String status;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public String getBillingAccountName() {
        return billingAccountName;
    }

    public void setBillingAccountName(String billingAccountName) {
        this.billingAccountName = billingAccountName;
    }

    public String getBillingAccountId() {
        return billingAccountId;
    }

    public void setBillingAccountId(String billingAccountId) {
        this.billingAccountId = billingAccountId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode) {
        this.currencyCode = currencyCode;
    }

    public Integer getIsOpen() {
        return isOpen;
    }

    public void setIsOpen(Integer isOpen) {
        this.isOpen = isOpen;
    }

    public Integer getLinkedCount() {
        return linkedCount;
    }

    public void setLinkedCount(Integer linkedCount) {
        this.linkedCount = linkedCount;
    }

    public Integer getMaxProjectLimit() {
        return maxProjectLimit;
    }

    public void setMaxProjectLimit(Integer maxProjectLimit) {
        this.maxProjectLimit = maxProjectLimit;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
