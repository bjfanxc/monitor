package com.xinrun.system.service;

import com.xinrun.system.domain.GcpBatchTask;
import com.xinrun.system.domain.GcpProjectItem;

import java.util.List;

public interface IGcpProvisionService {
    GcpBatchTask selectTaskById(Long id);

    List<GcpBatchTask> selectTaskList(GcpBatchTask query);

    List<GcpProjectItem> selectItemList(GcpProjectItem query);

    GcpProjectItem selectItemById(Long id);

    GcpBatchTask createBatchTask(GcpBatchTask task);

    void executeBatchTaskAsync(Long taskId);

    void retryFailedItemsAsync(Long taskId);

    void retrySingleItemAsync(Long itemId);

    GcpProjectItem verifySingleItem(Long itemId);

    int deleteTaskByIds(Long[] ids);

    String getDecryptedItemKeyJson(Long itemId);

    String buildTaskManifestJson(Long taskId);

    byte[] buildTaskZipBytes(Long taskId);
}
