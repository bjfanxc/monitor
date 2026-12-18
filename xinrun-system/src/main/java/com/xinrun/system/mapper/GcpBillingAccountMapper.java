package com.xinrun.system.mapper;

import com.xinrun.system.domain.GcpBillingAccount;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface GcpBillingAccountMapper {
    GcpBillingAccount selectGcpBillingAccountById(Long id);

    GcpBillingAccount selectBySubjectAndName(@Param("subjectId") Long subjectId,
                                             @Param("billingAccountName") String billingAccountName);

    List<GcpBillingAccount> selectGcpBillingAccountList(GcpBillingAccount query);

    List<GcpBillingAccount> selectAvailableBySubjectId(Long subjectId);

    int insertGcpBillingAccount(GcpBillingAccount account);

    int updateGcpBillingAccount(GcpBillingAccount account);

    int incrementLinkedCount(Long id);

    int deleteBySubjectIds(Long[] subjectIds);
}
