package com.xinrun.system.service;

import com.xinrun.system.domain.GcpBillingAccount;
import com.xinrun.system.domain.GcpSubject;

import java.util.List;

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
}
