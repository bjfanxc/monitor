package com.xinrun.system.mapper;

import com.xinrun.system.domain.GcpBatchTask;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface GcpBatchTaskMapper {
    GcpBatchTask selectGcpBatchTaskById(Long id);

    List<GcpBatchTask> selectGcpBatchTaskList(GcpBatchTask query);

    int insertGcpBatchTask(GcpBatchTask task);

    int updateGcpBatchTask(GcpBatchTask task);

    int updateTaskProgress(@Param("id") Long id,
                           @Param("successCount") Integer successCount,
                           @Param("failCount") Integer failCount,
                           @Param("taskStatus") String taskStatus);

    /**
     * 按状态查询批次任务，用于启动时回收残留 RUNNING 任务。
     */
    List<GcpBatchTask> selectTasksByStatus(@Param("taskStatus") String taskStatus);

    /**
     * 更新任务状态并追加备注（不覆盖原有备注时传 null）。
     */
    int updateTaskStatus(@Param("id") Long id,
                         @Param("taskStatus") String taskStatus,
                         @Param("remark") String remark);

    int deleteGcpBatchTaskByIds(Long[] ids);
}
