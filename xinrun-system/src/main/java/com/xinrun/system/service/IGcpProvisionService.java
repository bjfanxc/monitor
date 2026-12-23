package com.xinrun.system.service;

import com.xinrun.system.domain.GcpBatchTask;
import com.xinrun.system.domain.GcpProjectItem;
import com.xinrun.system.service.gcp.GcpRestClient;

import java.util.List;
import java.util.Map;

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

    /**
     * 批量验收选中项目或整批项目。
     */
    Map<String, Object> verifyBatch(Long taskId, List<Long> itemIds);

    /**
     * 验收前置校验：结算账号、Vertex API 启用状态与数据驻留提示。
     */
    GcpRestClient.VerifyPrecheck precheckItem(Long itemId);

    int deleteTaskByIds(Long[] ids);

    String getDecryptedItemKeyJson(Long itemId);

    String buildTaskManifestJson(Long taskId);

    byte[] buildTaskZipBytes(Long taskId);

    /**
     * 吊销指定项目的 SA 密钥 JSON（同时尝试删除 GCP 云端密钥）。
     */
    GcpProjectItem revokeItemKey(Long itemId, String operator);

    /**
     * 查询到期轮换候选密钥。
     */
    List<GcpProjectItem> selectKeyRotationCandidates(Integer withinDays);

    /**
     * 为指定项目配置预算与阈值告警（文档 04 章步骤 2）。
     */
    Map<String, Object> applyProjectBudget(Long itemId, String amount, String currency,
                                           String thresholds, String operator);

    /**
     * 为选中的项目批量手动绑定结算单，返回成功/失败/跳过数量及失败明细。
     */
    Map<String, Object> bindItemsBilling(Long taskId, List<Long> itemIds, Long billingAccountId, String operator);

    /**
     * 读取指定项目已配置的预算列表。
     */
    List<GcpRestClient.BudgetInfo> listProjectBudgets(Long itemId);

    /**
     * 生成跨平台本地认证脚本（.ps1 / .sh / README），文档 07 章。
     */
    byte[] buildAuthScriptsZipBytes(Long taskId);

    /**
     * 启动恢复：把上次进程残留的 RUNNING/PENDING 任务标记为 INTERRUPTED。
     */
    int recoverInterruptedTasks();
}
