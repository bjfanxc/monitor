package com.xinrun.system.mapper;

import com.xinrun.system.domain.GcpProjectItem;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

public interface GcpProjectItemMapper {
    GcpProjectItem selectGcpProjectItemById(Long id);

    List<GcpProjectItem> selectGcpProjectItemList(GcpProjectItem query);

    List<GcpProjectItem> selectItemsByTaskId(Long taskId);

    List<GcpProjectItem> selectFailedItemsByTaskId(Long taskId);

    /**
     * 查询未完成的项目（含中断时停在中途步骤的明细），用于中断任务续跑。
     */
    List<GcpProjectItem> selectResumableItemsByTaskId(Long taskId);

    int insertGcpProjectItem(GcpProjectItem item);

    int batchInsertGcpProjectItems(@Param("items") List<GcpProjectItem> items);

    int updateGcpProjectItem(GcpProjectItem item);

    /**
     * 吊销密钥：清空密文并置 key_status=REVOKED。
     */
    int revokeItemKey(@Param("id") Long id, @Param("updateBy") String updateBy);

    /**
     * 查询到期时间早于指定时刻的 ACTIVE 密钥，用于轮换提醒。
     */
    List<GcpProjectItem> selectKeyRotationCandidates(@Param("deadline") Date deadline);

    int deleteByTaskIds(Long[] taskIds);
}
