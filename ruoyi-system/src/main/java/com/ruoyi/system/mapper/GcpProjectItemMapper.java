package com.ruoyi.system.mapper;

import com.ruoyi.system.domain.GcpProjectItem;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface GcpProjectItemMapper {
    GcpProjectItem selectGcpProjectItemById(Long id);

    List<GcpProjectItem> selectGcpProjectItemList(GcpProjectItem query);

    List<GcpProjectItem> selectItemsByTaskId(Long taskId);

    List<GcpProjectItem> selectFailedItemsByTaskId(Long taskId);

    int insertGcpProjectItem(GcpProjectItem item);

    int batchInsertGcpProjectItems(@Param("items") List<GcpProjectItem> items);

    int updateGcpProjectItem(GcpProjectItem item);

    int deleteByTaskIds(Long[] taskIds);
}
