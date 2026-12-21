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

    /**
     * 结算方式：SELF（自助扣款）/ MONTHLY（月结发票）/ CONTRACT（合同或合作伙伴）。
     * 文档 03 章：财务先确定由哪个公司主体付款，再选结算方式。
     */
    private String settlementType;

    /**
     * 结算国家/地区（ISO 3166-1 alpha-2），文档 03 章"真实结算国家"。
     */
    private String settlementCountry;

    /**
     * 付款资料（Google Payments）核对状态：UNVERIFIED / VERIFIED / MISMATCH。
     */
    private String paymentProfileStatus;

    /**
     * 月结资格登记：是否满足公开条件（注册满一年、年支出≥USD 40,000、国家支持月结）。
     */
    private Integer monthlyEligible;

    /**
     * 是否为手动录入（母体 SA 无 billingAccounts.list 权限时使用）。
     */
    private Integer manualEntry;

    /**
     * 是否为母体结算账号（masterBillingAccount）。
     */
    private Integer masterBilling;

    /**
     * 验收备注：结算账号 ID 与状态核对、发票信息核对结果。
     */
    private String acceptNote;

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

    public String getSettlementType() {
        return settlementType;
    }

    public void setSettlementType(String settlementType) {
        this.settlementType = settlementType;
    }

    public String getSettlementCountry() {
        return settlementCountry;
    }

    public void setSettlementCountry(String settlementCountry) {
        this.settlementCountry = settlementCountry;
    }

    public String getPaymentProfileStatus() {
        return paymentProfileStatus;
    }

    public void setPaymentProfileStatus(String paymentProfileStatus) {
        this.paymentProfileStatus = paymentProfileStatus;
    }

    public Integer getMonthlyEligible() {
        return monthlyEligible;
    }

    public void setMonthlyEligible(Integer monthlyEligible) {
        this.monthlyEligible = monthlyEligible;
    }

    public Integer getManualEntry() {
        return manualEntry;
    }

    public void setManualEntry(Integer manualEntry) {
        this.manualEntry = manualEntry;
    }

    public Integer getMasterBilling() {
        return masterBilling;
    }

    public void setMasterBilling(Integer masterBilling) {
        this.masterBilling = masterBilling;
    }

    public String getAcceptNote() {
        return acceptNote;
    }

    public void setAcceptNote(String acceptNote) {
        this.acceptNote = acceptNote;
    }
}
