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

    int deleteGcpBatchTaskByIds(Long[] ids);
}
