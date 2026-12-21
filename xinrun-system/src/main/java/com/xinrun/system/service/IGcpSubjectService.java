package com.xinrun.system.service;

import com.xinrun.system.domain.GcpBillingAccount;
import com.xinrun.system.domain.GcpSubject;

import java.util.List;
import java.util.Map;

public interface IGcpSubjectService {
    GcpSubject selectGcpSubjectById(Long id);

    List<GcpSubject> selectGcpSubjectList(GcpSubject gcpSubject);

    List<GcpSubject> selectEnabledGcpSubjectOptions();

    int insertGcpSubject(GcpSubject gcpSubject);

    int updateGcpSubject(GcpSubject gcpSubject);

    int deleteGcpSubjectByIds(Long[] ids);

    List<GcpBillingAccount> selectBillingAccountList(GcpBillingAccount query);

    List<GcpBillingAccount> syncBillingAccounts(Long subjectId, String operator);

    int updateBillingAccountConfig(GcpBillingAccount account);

    GcpSubject checkOrgPolicy(Long subjectId, String operator);

    GcpSubject exemptOrgPolicy(Long subjectId, String operator);

    /**
     * 手动录入结算单（母体 SA 无 billingAccounts.list 权限时使用，文档 03 章步骤 3）。
     */
    GcpBillingAccount createManualBillingAccount(GcpBillingAccount account, String operator);

    /**
     * 删除结算单：存在运行中任务或已绑项目时拒绝。
     */
    int deleteBillingAccountByIds(Long[] ids);

    /**
     * 主体连通性自检：验证母体 SA 可换 token 并读取组织/项目信息。
     */
    Map<String, Object> checkSubjectConnectivity(Long subjectId, String operator);

    /**
     * 结算单验收核对：返回结算账号 ID、状态、付款资料与月结资格提示。
     */
    Map<String, Object> acceptBillingAccount(Long billingAccountId, String operator);
}
