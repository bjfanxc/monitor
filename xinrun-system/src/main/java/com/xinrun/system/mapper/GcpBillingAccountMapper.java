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

    /**
     * 删除批次或项目时回滚已绑计数，避免"已绑/上限"永久虚高。
     */
    int decrementLinkedCount(Long id);

    int deleteByIds(Long[] ids);

    int deleteBySubjectIds(Long[] subjectIds);
}
