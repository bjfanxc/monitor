package com.xinrun.system.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONWriter;
import com.xinrun.common.exception.ServiceException;
import com.xinrun.common.utils.StringUtils;
import com.xinrun.system.domain.GcpBatchTask;
import com.xinrun.system.domain.GcpBillingAccount;
import com.xinrun.system.domain.GcpProjectItem;
import com.xinrun.system.domain.GcpSubject;
import com.xinrun.system.mapper.GcpBatchTaskMapper;
import com.xinrun.system.mapper.GcpBillingAccountMapper;
import com.xinrun.system.mapper.GcpProjectItemMapper;
import com.xinrun.system.mapper.GcpSubjectMapper;
import com.xinrun.system.service.IGcpProvisionService;
import com.xinrun.system.service.gcp.GcpApiException;
import com.xinrun.system.service.gcp.GcpCryptoService;
import com.xinrun.system.service.gcp.GcpRestClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadLocalRandom;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class GcpProvisionServiceImpl implements IGcpProvisionService {
    private static final Logger log = LoggerFactory.getLogger(GcpProvisionServiceImpl.class);

    private static final int MAX_CONCURRENT_PER_SUBJECT = 3;
    private static final String DEFAULT_APIS = "[\"iam.googleapis.com\",\"aiplatform.googleapis.com\"]";
    private static final String DEFAULT_SA_PREFIX = "vertex-gemini-runner";
    private static final String DEFAULT_ROLE = "roles/aiplatform.user";
    private static final String DEFAULT_MODEL = "gemini-3.8-flash";
    private static final String DEFAULT_LOCATION = "global";
    private static final String DEFAULT_BUDGET_THRESHOLDS = "50,90,100";

    /**
     * 密钥有效期默认 90 天，用于到期轮换提醒。
     */
    private static final int DEFAULT_KEY_VALIDITY_DAYS = 90;

    /**
     * 认证方式枚举值。
     */
    public static final String AUTH_MODE_JSON_KEY = "JSON_KEY";
    public static final String AUTH_MODE_ADC = "ADC";
    public static final String AUTH_MODE_WIF = "WIF";

    private enum Step {
        INIT(0),
        PROJECT_CREATED(1),
        BILLING_LINKED(2),
        API_ENABLED(3),
        SA_CREATED(4),
        KEY_CREATED(5),
        SUCCESS(6);

        private final int order;

        Step(int order) {
            this.order = order;
        }

        static Step fromName(String name) {
            if (StringUtils.isEmpty(name)) {
                return INIT;
            }
            try {
                return Step.valueOf(name);
            } catch (IllegalArgumentException e) {
                return INIT;
            }
        }
    }

    @Autowired
    private GcpBatchTaskMapper taskMapper;

    @Autowired
    private GcpProjectItemMapper itemMapper;

    @Autowired
    private GcpSubjectMapper subjectMapper;

    @Autowired
    private GcpBillingAccountMapper billingAccountMapper;

    @Autowired
    private GcpCryptoService cryptoService;

    @Autowired
    private GcpRestClient gcpRestClient;

    @Autowired
    @Qualifier("threadPoolTaskExecutor")
    private ThreadPoolTaskExecutor taskExecutor;

    private final ConcurrentHashMap<Long, Semaphore> subjectSemaphores = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Object> taskLocks = new ConcurrentHashMap<>();

    /**
     * 正在执行的批次任务ID集合。续跑/重试入口先占位，避免重复点击导致同一批 item 被并发处理。
     */
    private final Set<Long> runningTaskIds = ConcurrentHashMap.newKeySet();

    /**
     * 正在执行的单个项目ID集合，粒度更细，保护 retrySingleItemAsync。
     */
    private final Set<Long> runningItemIds = ConcurrentHashMap.newKeySet();

    /**
     * 应用启动后回收上次进程残留的 RUNNING 任务，标记为 INTERRUPTED 交给人工续跑，
     * 避免前端无限轮询且任务永久卡死。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            recoverInterruptedTasks();
        } catch (Exception e) {
            log.warn("Recover interrupted GCP tasks on startup failed: {}", e.getMessage());
        }
    }

    @Override
    public GcpBatchTask selectTaskById(Long id) {
        return taskMapper.selectGcpBatchTaskById(id);
    }

    @Override
    public List<GcpBatchTask> selectTaskList(GcpBatchTask query) {
        return taskMapper.selectGcpBatchTaskList(query);
    }

    @Override
    public List<GcpProjectItem> selectItemList(GcpProjectItem query) {
        return itemMapper.selectGcpProjectItemList(query);
    }

    @Override
    public GcpProjectItem selectItemById(Long id) {
        return itemMapper.selectGcpProjectItemById(id);
    }

    @Override
    @Transactional
    public GcpBatchTask createBatchTask(GcpBatchTask task) {
        GcpSubject subject = subjectMapper.selectGcpSubjectById(task.getSubjectId());
        if (subject == null || !"0".equals(subject.getStatus())) {
            throw new ServiceException("所选企业主体不存在或已停用");
        }
        if (StringUtils.isEmpty(subject.getMasterSaJsonEnc())) {
            throw new ServiceException("所选主体未配置母体 SA JSON");
        }
        if ("BLOCKED".equals(subject.getOrgPolicyStatus())) {
            // 文档 06/07 章：不要仅为通过开通而关闭组织安全策略。
            // 未显式选择非 JSON 认证方式时才阻断，避免把"改用 ADC"这条合法路径也堵死。
            String requestedMode = StringUtils.trimToEmpty(task.getAuthMode()).toUpperCase(Locale.ROOT);
            boolean jsonKeyMode = StringUtils.isEmpty(requestedMode) || AUTH_MODE_JSON_KEY.equals(requestedMode);
            if (jsonKeyMode) {
                throw new ServiceException("该主体受组织密钥策略禁用限制（BLOCKED）。"
                        + "可先在主体管理页点击“一键尝试豁免”，或改用认证方式 ADC / WIF 后重新发起。");
            }
        }

        validateBillingSelection(subject.getId(), task.getBillingAccountId());

        String parentResource = StringUtils.trimToEmpty(task.getParentResource());
        if (StringUtils.isEmpty(parentResource)) {
            parentResource = StringUtils.trimToEmpty(subject.getParentResource());
        }
        task.setParentResource(parentResource);
        task.setTaskNo(generateTaskNo());
        task.setEnableApis(normalizeApiListJson(task.getEnableApis()));
        task.setSaNamePrefix(normalizeSaPrefix(task.getSaNamePrefix()));
        task.setGrantRole(StringUtils.defaultIfEmpty(StringUtils.trimToEmpty(task.getGrantRole()), DEFAULT_ROLE));
        if (task.getAutoVerify() == null) {
            task.setAutoVerify(1);
        }
        task.setVerifyModel(StringUtils.defaultIfEmpty(StringUtils.trimToEmpty(task.getVerifyModel()), DEFAULT_MODEL));
        task.setVerifyLocation(normalizeVerifyLocation(task.getVerifyLocation()));
        task.setAuthMode(normalizeAuthMode(task.getAuthMode(), task.getCreateKey(), subject));
        // 必须基于规范化后的 authMode 计算，否则 BLOCKED 主体自动降级为 ADC 时仍会去建 Key。
        task.setCreateKey(resolveCreateKey(task.getCreateKey(), task.getAuthMode()));
        if (task.getPrecheckVerify() == null) {
            task.setPrecheckVerify(1);
        }
        task.setBudgetEnabled(normalizeBudgetEnabled(task.getBudgetEnabled()));
        if (Integer.valueOf(1).equals(task.getBudgetEnabled())) {
            if (task.getBudgetAmount() == null || task.getBudgetAmount().signum() <= 0) {
                throw new ServiceException("开启预算告警时必须填写大于 0 的预算金额");
            }
            task.setBudgetCurrency(StringUtils.defaultIfEmpty(StringUtils.trimToEmpty(task.getBudgetCurrency()), "USD"));
            task.setBudgetThresholds(normalizeBudgetThresholds(task.getBudgetThresholds()));
        } else {
            task.setBudgetThresholds(StringUtils.defaultIfEmpty(StringUtils.trimToEmpty(task.getBudgetThresholds()),
                    DEFAULT_BUDGET_THRESHOLDS));
        }
        if (task.getKeyValidityDays() == null || task.getKeyValidityDays() < 0) {
            task.setKeyValidityDays(DEFAULT_KEY_VALIDITY_DAYS);
        }
        task.setSuccessCount(0);
        task.setFailCount(0);
        task.setTaskStatus("RUNNING");

        taskMapper.insertGcpBatchTask(task);

        String dateTag = new SimpleDateFormat("yyMMdd").format(new Date());
        List<GcpProjectItem> items = new ArrayList<>(task.getTargetCount());
        for (int i = 1; i <= task.getTargetCount(); i++) {
            String seq = String.format("%02d", i);
            String projectId = buildProjectId(task.getProjectPrefix(), dateTag, seq);
            GcpProjectItem item = new GcpProjectItem();
            item.setTaskId(task.getId());
            item.setSubjectId(subject.getId());
            item.setProjectId(projectId);
            item.setProjectName(projectId);
            item.setStepStatus(Step.INIT.name());
            item.setLastSuccessStep(Step.INIT.name());
            item.setVerifyStatus(task.getAutoVerify() == 1 ? "PENDING" : "SKIPPED");
            item.setVerifyMsg("");
            item.setErrorMsg("");
            item.setRetryCount(0);
            item.setKeyStatus("NONE");
            item.setCreateBy(task.getCreateBy());
            items.add(item);
        }
        itemMapper.batchInsertGcpProjectItems(items);
        return task;
    }

    @Override
    public void executeBatchTaskAsync(Long taskId) {
        if (!runningTaskIds.add(taskId)) {
            log.info("Batch task {} is already running, skip duplicate dispatch", taskId);
            return;
        }
        try {
            taskExecutor.execute(() -> {
                try {
                    GcpBatchTask task = taskMapper.selectGcpBatchTaskById(taskId);
                    if (task == null) {
                        return;
                    }
                    List<GcpProjectItem> items = itemMapper.selectItemsByTaskId(taskId);
                    runItemsConcurrently(task, items);
                } finally {
                    runningTaskIds.remove(taskId);
                }
            });
        } catch (RuntimeException e) {
            runningTaskIds.remove(taskId);
            throw e;
        }
    }

    @Override
    public void retryFailedItemsAsync(Long taskId) {
        GcpBatchTask task = taskMapper.selectGcpBatchTaskById(taskId);
        if (task == null) {
            throw new ServiceException("批次任务不存在");
        }
        List<GcpProjectItem> candidates = itemMapper.selectFailedItemsByTaskId(taskId);
        // INTERRUPTED 任务的明细停在中途步骤而非 FAILED，需按"未完成"口径重新挑选。
        if (candidates.isEmpty() || "INTERRUPTED".equals(task.getTaskStatus())) {
            List<GcpProjectItem> resumable = itemMapper.selectResumableItemsByTaskId(taskId);
            if (!resumable.isEmpty()) {
                candidates = resumable;
            }
        }
        if (candidates.isEmpty()) {
            throw new ServiceException("该批次没有失败的项目可重试");
        }
        final List<GcpProjectItem> failedItems = candidates;
        // 幂等保护：任务或任一目标项目正在执行时直接拒绝，避免并发重复建 Key。
        if (!runningTaskIds.add(taskId)) {
            throw new ServiceException("该批次任务正在执行中，请等待当前轮次结束再续跑");
        }
        List<Long> claimed = new ArrayList<>();
        try {
            for (GcpProjectItem item : failedItems) {
                if (!runningItemIds.add(item.getId())) {
                    throw new ServiceException("项目 " + item.getProjectId() + " 正在执行中，请稍后再试");
                }
                claimed.add(item.getId());
            }
            taskMapper.updateTaskProgress(taskId, task.getSuccessCount(), task.getFailCount(), "RUNNING");
            for (GcpProjectItem item : failedItems) {
                prepareItemForRetry(item);
            }
            taskExecutor.execute(() -> {
                try {
                    runItemsConcurrently(task, failedItems);
                } finally {
                    claimed.forEach(runningItemIds::remove);
                    runningTaskIds.remove(taskId);
                }
            });
        } catch (RuntimeException e) {
            claimed.forEach(runningItemIds::remove);
            runningTaskIds.remove(taskId);
            throw e;
        }
    }

    @Override
    public void retrySingleItemAsync(Long itemId) {
        GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
        if (item == null) {
            throw new ServiceException("项目明细不存在");
        }
        if ("SUCCESS".equals(item.getStepStatus())) {
            throw new ServiceException("该项目已开通成功，无需重复开通");
        }
        GcpBatchTask task = taskMapper.selectGcpBatchTaskById(item.getTaskId());
        if (task == null) {
            throw new ServiceException("关联批次任务不存在");
        }
        if (!runningItemIds.add(itemId)) {
            throw new ServiceException("该项目正在执行中，请勿重复提交");
        }
        try {
            prepareItemForRetry(item);
            taskMapper.updateTaskProgress(task.getId(), task.getSuccessCount(), task.getFailCount(), "RUNNING");
            taskExecutor.execute(() -> {
                try {
                    runItemsConcurrently(task, List.of(item));
                } finally {
                    runningItemIds.remove(itemId);
                }
            });
        } catch (RuntimeException e) {
            runningItemIds.remove(itemId);
            throw e;
        }
    }

    @Override
    public GcpProjectItem verifySingleItem(Long itemId) {
        GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
        if (item == null) {
            throw new ServiceException("项目明细不存在");
        }
        if (StringUtils.isEmpty(item.getSaKeyJsonEnc())) {
            throw new ServiceException("该项目尚未生成 SA 密钥 JSON，无法验收；如使用 ADC/工作负载身份请按文档 07 章本地验证");
        }
        GcpBatchTask task = taskMapper.selectGcpBatchTaskById(item.getTaskId());
        String model = task != null ? task.getVerifyModel() : DEFAULT_MODEL;
        String location = task != null ? task.getVerifyLocation() : DEFAULT_LOCATION;
        String childSaJson = cryptoService.decrypt(item.getSaKeyJsonEnc());

        GcpProjectItem update = new GcpProjectItem();
        update.setId(item.getId());

        // 验收前置校验（文档 05 章步骤 1-2）：先确认结算与 API，再发提示词。
        if (task != null && Integer.valueOf(1).equals(task.getPrecheckVerify())) {
            GcpSubject subject = subjectMapper.selectGcpSubjectById(item.getSubjectId());
            if (subject != null && StringUtils.isNotEmpty(subject.getMasterSaJsonEnc())) {
                try {
                    String masterToken = gcpRestClient.getAccessToken(cryptoService.decrypt(subject.getMasterSaJsonEnc()));
                    GcpRestClient.VerifyPrecheck precheck = gcpRestClient.precheckVerify(
                            masterToken, item.getProjectId(), location, item.getBillingAccountName());
                    if (!precheck.isPassed()) {
                        update.setVerifyStatus("FAIL");
                        update.setVerifyErrorType(classifyVerifyError(precheck.getMessage()));
                        update.setVerifyMsg(StringUtils.substring("前置校验未通过：" + precheck.getMessage(), 0, 480));
                        itemMapper.updateGcpProjectItem(update);
                        return itemMapper.selectGcpProjectItemById(itemId);
                    }
                } catch (Exception preEx) {
                    log.warn("Precheck failed for project {}: {}", item.getProjectId(), preEx.getMessage());
                }
            }
        }

        try {
            String reply = gcpRestClient.verifyVertexGemini(childSaJson, item.getProjectId(), location, model);
            update.setVerifyStatus("PASS");
            update.setVerifyErrorType("NONE");
            update.setVerifyMsg(StringUtils.substring(reply, 0, 480));
        } catch (Exception e) {
            update.setVerifyStatus("FAIL");
            update.setVerifyErrorType(classifyVerifyError(e.getMessage()));
            update.setVerifyMsg(StringUtils.substring(e.getMessage(), 0, 480));
        }
        itemMapper.updateGcpProjectItem(update);
        return itemMapper.selectGcpProjectItemById(itemId);
    }

    @Override
    @Transactional
    public int deleteTaskByIds(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return 0;
        }
        // 删除前回滚结算单已绑计数，避免"已绑/上限"永久虚高。
        for (Long taskId : ids) {
            for (GcpProjectItem item : itemMapper.selectItemsByTaskId(taskId)) {
                if (item.getBillingAccountId() != null) {
                    billingAccountMapper.decrementLinkedCount(item.getBillingAccountId());
                }
            }
        }
        itemMapper.deleteByTaskIds(ids);
        return taskMapper.deleteGcpBatchTaskByIds(ids);
    }

    @Override
    public Map<String, Object> verifyBatch(Long taskId, List<Long> itemIds) {
        List<GcpProjectItem> targets;
        if (itemIds != null && !itemIds.isEmpty()) {
            targets = new ArrayList<>();
            for (Long itemId : itemIds) {
                GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
                if (item == null) {
                    continue;
                }
                if (taskId != null && !taskId.equals(item.getTaskId())) {
                    continue;
                }
                targets.add(item);
            }
        } else {
            if (taskId == null) {
                throw new ServiceException("请指定批次任务或选择要验收的项目");
            }
            targets = itemMapper.selectItemsByTaskId(taskId);
        }
        if (targets.isEmpty()) {
            throw new ServiceException("没有可验收的项目");
        }

        int pass = 0;
        int fail = 0;
        int skipped = 0;
        List<Map<String, Object>> details = new ArrayList<>();
        for (GcpProjectItem item : targets) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", item.getId());
            row.put("projectId", item.getProjectId());
            try {
                GcpProjectItem updated = verifySingleItem(item.getId());
                row.put("verifyStatus", updated.getVerifyStatus());
                row.put("verifyErrorType", updated.getVerifyErrorType());
                row.put("verifyMsg", updated.getVerifyMsg());
                if ("PASS".equals(updated.getVerifyStatus())) {
                    pass++;
                } else if ("SKIPPED".equals(updated.getVerifyStatus())) {
                    skipped++;
                } else {
                    fail++;
                }
            } catch (Exception e) {
                fail++;
                row.put("verifyStatus", "FAIL");
                row.put("verifyMsg", e.getMessage());
            }
            details.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", targets.size());
        result.put("passCount", pass);
        result.put("failCount", fail);
        result.put("skippedCount", skipped);
        result.put("details", details);
        return result;
    }

    @Override
    public GcpRestClient.VerifyPrecheck precheckItem(Long itemId) {
        GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
        if (item == null) {
            throw new ServiceException("项目明细不存在");
        }
        GcpBatchTask task = taskMapper.selectGcpBatchTaskById(item.getTaskId());
        GcpSubject subject = subjectMapper.selectGcpSubjectById(item.getSubjectId());
        if (subject == null || StringUtils.isEmpty(subject.getMasterSaJsonEnc())) {
            throw new ServiceException("主体不存在或未配置母体 SA JSON，无法执行前置校验");
        }
        String masterSaJson = cryptoService.decrypt(subject.getMasterSaJsonEnc());
        String location = task != null ? task.getVerifyLocation() : DEFAULT_LOCATION;
        String token;
        try {
            token = gcpRestClient.getAccessToken(masterSaJson);
        } catch (GcpApiException e) {
            throw new ServiceException("母体 SA 鉴权失败: " + e.getMessage());
        }
        return gcpRestClient.precheckVerify(token, item.getProjectId(), location, item.getBillingAccountName());
    }

    @Override
    public GcpProjectItem revokeItemKey(Long itemId, String operator) {
        GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
        if (item == null) {
            throw new ServiceException("项目明细不存在");
        }
        // 已吊销的记录仍保留 keyId 作为审计线索，因此不能只凭 keyId 判断可吊销性。
        if ("REVOKED".equals(item.getKeyStatus())) {
            throw new ServiceException("该项目密钥已吊销，无需重复操作");
        }
        if (StringUtils.isEmpty(item.getSaKeyJsonEnc()) && StringUtils.isEmpty(item.getKeyId())) {
            throw new ServiceException("该项目没有可吊销的密钥");
        }
        GcpSubject subject = subjectMapper.selectGcpSubjectById(item.getSubjectId());
        String remoteError = null;
        if (subject != null && StringUtils.isNotEmpty(subject.getMasterSaJsonEnc())
                && StringUtils.isNotEmpty(item.getKeyId()) && StringUtils.isNotEmpty(item.getSaEmail())) {
            try {
                String token = gcpRestClient.getAccessToken(cryptoService.decrypt(subject.getMasterSaJsonEnc()));
                gcpRestClient.deleteServiceAccountKey(token, item.getProjectId(), item.getSaEmail(), item.getKeyId());
            } catch (Exception e) {
                // 云端删除失败不阻断本地吊销，但需把原因回写供人工跟进。
                remoteError = e.getMessage();
                log.warn("Revoke remote key failed for project {} key {}: {}",
                        item.getProjectId(), item.getKeyId(), e.getMessage());
            }
        }
        itemMapper.revokeItemKey(itemId, operator);
        if (StringUtils.isNotEmpty(remoteError)) {
            GcpProjectItem update = new GcpProjectItem();
            update.setId(itemId);
            update.setErrorMsg(StringUtils.substring("云端密钥删除失败，请到 GCP 控制台手动删除: " + remoteError, 0, 1900));
            itemMapper.updateGcpProjectItem(update);
        }
        return itemMapper.selectGcpProjectItemById(itemId);
    }

    @Override
    public List<GcpProjectItem> selectKeyRotationCandidates(Integer withinDays) {
        int days = withinDays == null || withinDays < 0 ? DEFAULT_KEY_VALIDITY_DAYS : withinDays;
        Date deadline = new Date(System.currentTimeMillis() + days * 24L * 60L * 60L * 1000L);
        return itemMapper.selectKeyRotationCandidates(deadline);
    }

    @Override
    public Map<String, Object> applyProjectBudget(Long itemId, String amount, String currency,
                                                  String thresholds, String operator) {
        GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
        if (item == null) {
            throw new ServiceException("项目明细不存在");
        }
        if (StringUtils.isEmpty(item.getProjectNumber())) {
            throw new ServiceException("该项目尚未获取 Project Number，无法配置预算");
        }
        if (StringUtils.isEmpty(item.getBillingAccountName())) {
            throw new ServiceException("该项目尚未绑定结算账号，无法配置预算");
        }
        if (StringUtils.isEmpty(amount)) {
            throw new ServiceException("预算金额不能为空");
        }
        GcpSubject subject = subjectMapper.selectGcpSubjectById(item.getSubjectId());
        if (subject == null || StringUtils.isEmpty(subject.getMasterSaJsonEnc())) {
            throw new ServiceException("主体不存在或未配置母体 SA JSON");
        }
        String token;
        try {
            token = gcpRestClient.getAccessToken(cryptoService.decrypt(subject.getMasterSaJsonEnc()));
        } catch (GcpApiException e) {
            throw new ServiceException("母体 SA 鉴权失败: " + e.getMessage());
        }
        List<Integer> parsed = parseThresholds(thresholds);
        if (parsed.isEmpty()) {
            parsed = parseThresholds(DEFAULT_BUDGET_THRESHOLDS);
        }
        GcpRestClient.BudgetInfo info;
        try {
            info = gcpRestClient.upsertProjectBudget(
                    token,
                    item.getBillingAccountName(),
                    item.getProjectNumber(),
                    "gcp-" + item.getProjectId() + "-budget",
                    amount,
                    StringUtils.defaultIfEmpty(StringUtils.trimToEmpty(currency), "USD"),
                    parsed,
                    subject.getMasterProjectId()
            );
        } catch (GcpApiException e) {
            throw new ServiceException("配置预算失败(" + e.getHttpStatus() + "): " + e.getMessage());
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("itemId", itemId);
        result.put("projectId", item.getProjectId());
        result.put("budgetName", info.getName());
        result.put("displayName", info.getDisplayName());
        result.put("amountUnits", info.getAmountUnits());
        result.put("currencyCode", info.getCurrencyCode());
        result.put("thresholdRules", info.getThresholdRules());
        result.put("operator", operator);
        return result;
    }

    @Override
    public Map<String, Object> bindItemsBilling(Long taskId, List<Long> itemIds, Long billingAccountId, String operator) {
        if (itemIds == null || itemIds.isEmpty()) {
            throw new ServiceException("请选择需要绑定结算单的项目");
        }
        if (billingAccountId == null) {
            throw new ServiceException("请选择要绑定的结算单");
        }
        GcpBillingAccount billing = billingAccountMapper.selectGcpBillingAccountById(billingAccountId);
        if (billing == null) {
            throw new ServiceException("所选结算单不存在");
        }
        if (!Integer.valueOf(1).equals(billing.getIsOpen()) || !"0".equals(billing.getStatus())) {
            throw new ServiceException("所选结算单未启用或已关闭");
        }

        List<GcpProjectItem> targets = new ArrayList<>();
        int skipped = 0;
        for (Long itemId : itemIds) {
            GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
            if (item == null) {
                throw new ServiceException("项目明细不存在: " + itemId);
            }
            if (taskId != null && !taskId.equals(item.getTaskId())) {
                throw new ServiceException("存在不属于当前批次的项目，请刷新后重试");
            }
            if (runningTaskIds.contains(item.getTaskId()) || runningItemIds.contains(item.getId())) {
                throw new ServiceException("批次任务正在执行中，请等待任务结束后再绑定结算单");
            }
            if (Step.fromName(item.getLastSuccessStep()).order < Step.PROJECT_CREATED.order) {
                throw new ServiceException("项目 " + StringUtils.defaultIfEmpty(item.getProjectId(), String.valueOf(itemId))
                        + " 尚未创建成功，无法绑定结算单");
            }
            if (item.getBillingAccountId() != null || StringUtils.isNotEmpty(item.getBillingAccountName())) {
                skipped++;
                continue;
            }
            targets.add(item);
        }
        if (targets.isEmpty()) {
            throw new ServiceException("所选项目均已绑定结算单，无需重复绑定");
        }

        Long subjectId = targets.get(0).getSubjectId();
        for (GcpProjectItem item : targets) {
            if (subjectId == null || !subjectId.equals(item.getSubjectId())) {
                throw new ServiceException("所选项目不属于同一企业主体，无法批量绑定同一结算单");
            }
        }
        if (!subjectId.equals(billing.getSubjectId())) {
            throw new ServiceException("所选结算单不属于项目对应的企业主体");
        }
        int maxLimit = billing.getMaxProjectLimit() != null ? billing.getMaxProjectLimit() : 0;
        int linked = billing.getLinkedCount() != null ? billing.getLinkedCount() : 0;
        if (maxLimit > 0 && linked + targets.size() > maxLimit) {
            throw new ServiceException("所选结算单剩余可绑定项目数不足（剩余 " + Math.max(0, maxLimit - linked) + " 个）");
        }

        GcpSubject subject = subjectMapper.selectGcpSubjectById(subjectId);
        if (subject == null || StringUtils.isEmpty(subject.getMasterSaJsonEnc())) {
            throw new ServiceException("企业主体不存在或未配置母体 SA JSON");
        }
        String masterToken;
        try {
            masterToken = gcpRestClient.getAccessToken(cryptoService.decrypt(subject.getMasterSaJsonEnc()));
        } catch (GcpApiException e) {
            throw new ServiceException("母体 SA 鉴权失败: " + e.getMessage());
        }

        int success = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        for (GcpProjectItem item : targets) {
            try {
                gcpRestClient.linkBillingAccount(masterToken, item.getProjectId(), billing.getBillingAccountName());
                GcpProjectItem update = new GcpProjectItem();
                update.setId(item.getId());
                update.setBillingAccountId(billing.getId());
                update.setBillingAccountName(billing.getBillingAccountName());
                if (needsStep(item.getLastSuccessStep(), Step.BILLING_LINKED)) {
                    update.setLastSuccessStep(Step.BILLING_LINKED.name());
                }
                itemMapper.updateGcpProjectItem(update);
                billingAccountMapper.incrementLinkedCount(billing.getId());
                success++;
            } catch (Exception e) {
                log.warn("Manual bind billing failed for project {}: {}", item.getProjectId(), e.getMessage());
                Map<String, Object> failure = new LinkedHashMap<>();
                failure.put("itemId", item.getId());
                failure.put("projectId", item.getProjectId());
                failure.put("message", StringUtils.defaultString(e.getMessage(), "绑定失败"));
                failures.add(failure);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", itemIds.size());
        result.put("successCount", success);
        result.put("failCount", failures.size());
        result.put("skippedCount", skipped);
        result.put("operator", operator);
        result.put("failures", failures);
        return result;
    }

    @Override
    public List<GcpRestClient.BudgetInfo> listProjectBudgets(Long itemId) {
        GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
        if (item == null) {
            throw new ServiceException("项目明细不存在");
        }
        if (StringUtils.isEmpty(item.getBillingAccountName())) {
            return new ArrayList<>();
        }
        GcpSubject subject = subjectMapper.selectGcpSubjectById(item.getSubjectId());
        if (subject == null || StringUtils.isEmpty(subject.getMasterSaJsonEnc())) {
            throw new ServiceException("主体不存在或未配置母体 SA JSON");
        }
        String token;
        try {
            token = gcpRestClient.getAccessToken(cryptoService.decrypt(subject.getMasterSaJsonEnc()));
        } catch (GcpApiException e) {
            throw new ServiceException("母体 SA 鉴权失败: " + e.getMessage());
        }
        List<GcpRestClient.BudgetInfo> all = gcpRestClient.listBudgets(
                token, item.getBillingAccountName(), subject.getMasterProjectId());
        // 只保留命中本项目编号的预算
        String marker = "projects/" + item.getProjectNumber();
        List<GcpRestClient.BudgetInfo> result = new ArrayList<>();
        for (GcpRestClient.BudgetInfo info : all) {
            if (StringUtils.isEmpty(item.getProjectNumber())
                    || StringUtils.defaultString(info.getBudgetFilter(), "").contains(marker)) {
                result.add(info);
            }
        }
        return result;
    }

    @Override
    public byte[] buildAuthScriptsZipBytes(Long taskId) {
        GcpBatchTask task = taskMapper.selectGcpBatchTaskById(taskId);
        if (task == null) {
            throw new ServiceException("批次任务不存在");
        }
        List<GcpProjectItem> items = itemMapper.selectItemsByTaskId(taskId);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            int exported = 0;
            for (GcpProjectItem item : items) {
                if (StringUtils.isEmpty(item.getSaKeyJsonEnc())) {
                    continue;
                }
                String baseName = item.getProjectId();
                String json = cryptoService.decrypt(item.getSaKeyJsonEnc());
                putZipEntry(zos, baseName + ".json", json);
                putZipEntry(zos, baseName + "_setup.ps1",
                        buildWindowsAuthScript(baseName, item.getProjectId(), task.getVerifyLocation()));
                putZipEntry(zos, baseName + "_setup.sh",
                        buildUnixAuthScript(baseName, item.getProjectId(), task.getVerifyLocation()));
                exported++;
            }
            if (exported == 0) {
                throw new ServiceException("该批次暂无可生成认证脚本的 JSON 凭据");
            }
            putZipEntry(zos, "README.md", buildAuthReadme(task, exported));
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("打包认证脚本失败: " + e.getMessage());
        }
        return baos.toByteArray();
    }

    private void putZipEntry(ZipOutputStream zos, String entryName, String content) throws Exception {
        zos.putNextEntry(new ZipEntry(entryName));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    /**
     * 文档 07 章 Windows PowerShell 脚本：受控目录 + 环境变量 + venv + google-genai。
     */
    private String buildWindowsAuthScript(String baseName, String projectId, String location) {
        String credDir = "$HOME\\.config\\gcp";
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(projectId).append(" - Vertex Gemini 本地认证脚本（文档 07 章）\n");
        sb.append("# 环境变量只对当前 PowerShell 窗口生效，重新打开窗口后需再次设置。\n");
        sb.append("New-Item -ItemType Directory -Force \"").append(credDir).append("\" | Out-Null\n");
        sb.append("$credPath = \"").append(credDir).append("\\").append(baseName).append(".json\"\n");
        sb.append("Copy-Item -Path \"").append(baseName).append(".json\" -Destination $credPath -Force\n");
        sb.append("$env:GOOGLE_APPLICATION_CREDENTIALS = $credPath\n");
        sb.append("py -m venv .venv\n");
        sb.append(". \\.\\.venv\\scripts\\Activate.ps1\n");
        sb.append("python -m pip install --upgrade google-genai\n");
        sb.append("# 组织禁止创建密钥时，改用 ADC（先清除环境变量）：\n");
        sb.append("# Remove-Item Env:GOOGLE_APPLICATION_CREDENTIALS -ErrorAction SilentlyContinue\n");
        sb.append("# gcloud auth application-default login\n");
        sb.append("# gcloud auth application-default set-quota-project ").append(projectId).append("\n");
        sb.append(buildPythonTestSnippet(projectId, location));
        return sb.toString();
    }

    /**
     * 文档 07 章 macOS/Linux 脚本：chmod 600 保证仅当前用户可读。
     */
    private String buildUnixAuthScript(String baseName, String projectId, String location) {
        StringBuilder sb = new StringBuilder();
        sb.append("#!/usr/bin/env bash\n");
        sb.append("# ").append(projectId).append(" - Vertex Gemini 本地认证脚本（文档 07 章）\n");
        sb.append("set -euo pipefail\n");
        sb.append("mkdir -p \"$HOME/.config/gcp\"\n");
        sb.append("cp \"").append(baseName).append(".json\" \"$HOME/.config/gcp/").append(baseName).append(".json\"\n");
        sb.append("chmod 600 \"$HOME/.config/gcp/").append(baseName).append(".json\"\n");
        sb.append("export GOOGLE_APPLICATION_CREDENTIALS=\"$HOME/.config/gcp/").append(baseName).append(".json\"\n");
        sb.append("python3 -m venv .venv\n");
        sb.append("source .venv/bin/activate\n");
        sb.append("python -m pip install --upgrade google-genai\n");
        sb.append("# 组织禁止创建密钥时，改用 ADC（先清除环境变量）：\n");
        sb.append("# unset GOOGLE_APPLICATION_CREDENTIALS\n");
        sb.append("# gcloud auth application-default login\n");
        sb.append("# gcloud auth application-default set-quota-project ").append(projectId).append("\n");
        sb.append(buildPythonTestSnippet(projectId, location));
        return sb.toString();
    }

    private String buildPythonTestSnippet(String projectId, String location) {
        String loc = StringUtils.defaultIfEmpty(location, DEFAULT_LOCATION);
        StringBuilder sb = new StringBuilder();
        sb.append("# 保存为 test_gemini.py 后运行：python test_gemini.py\n");
        sb.append("# from google import genai\n");
        sb.append("# client = genai.Client(vertexai=True, project=\"").append(projectId)
                .append("\", location=\"").append(loc).append("\")\n");
        sb.append("# print(client.models.generate_content(model=\"").append(DEFAULT_MODEL)
                .append("\", contents=\"Reply with exactly OK\").text)\n");
        return sb.toString();
    }

    private String buildAuthReadme(GcpBatchTask task, int exported) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(task.getTaskNo()).append(" 认证交接说明\n\n");
        sb.append("- 导出项目数：").append(exported).append("\n");
        sb.append("- 模型：").append(StringUtils.defaultIfEmpty(task.getVerifyModel(), DEFAULT_MODEL)).append("\n");
        sb.append("- 端点地区：").append(StringUtils.defaultIfEmpty(task.getVerifyLocation(), DEFAULT_LOCATION)).append("\n");
        sb.append("- 认证方式：").append(StringUtils.defaultIfEmpty(task.getAuthMode(), AUTH_MODE_JSON_KEY)).append("\n\n");
        sb.append("## 使用方式\n\n");
        sb.append("1. 把对应项目的 `.json` 与 `_setup.ps1` / `_setup.sh` 放到同一目录。\n");
        sb.append("2. Windows 执行 `_setup.ps1`；macOS/Linux 执行 `bash _setup.sh`。\n");
        sb.append("3. 脚本会建立独立虚拟环境并安装 `google-genai`。\n\n");
        sb.append("## 注意\n\n");
        sb.append("- JSON 密钥是 Cloud IAM 服务账号的长期私钥，不是 Google AI Studio 的 API Key。\n");
        sb.append("- 不要提交到代码库，也不要放进网页、移动端或公开桌面应用。\n");
        sb.append("- 组织禁止创建密钥时，改用 ADC 或工作负载身份联合，不要仅为通过测试而关闭组织安全策略。\n");
        sb.append("- global 端点不提供数据驻留保证；有驻留要求请改用区域端点。\n");
        return sb.toString();
    }

    @Override
    public int recoverInterruptedTasks() {
        List<GcpBatchTask> stuck = taskMapper.selectTasksByStatus("RUNNING");
        int count = 0;
        for (GcpBatchTask task : stuck) {
            String note = "服务重启导致任务中断，请点击“续跑”恢复。原备注：" + StringUtils.defaultString(task.getRemark(), "");
            taskMapper.updateTaskStatus(task.getId(), "INTERRUPTED", StringUtils.substring(note, 0, 500));
            count++;
        }
        if (count > 0) {
            log.warn("Recovered {} interrupted GCP batch task(s) on startup", count);
        }
        return count;
    }

    @Override
    public String getDecryptedItemKeyJson(Long itemId) {
        GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
        if (item == null) {
            throw new ServiceException("项目明细不存在");
        }
        if (StringUtils.isEmpty(item.getSaKeyJsonEnc())) {
            throw new ServiceException("该项目尚未生成 SA 密钥 JSON");
        }
        return cryptoService.decrypt(item.getSaKeyJsonEnc());
    }

    @Override
    public String buildTaskManifestJson(Long taskId) {
        GcpBatchTask task = taskMapper.selectGcpBatchTaskById(taskId);
        if (task == null) {
            throw new ServiceException("批次任务不存在");
        }
        GcpSubject subject = subjectMapper.selectGcpSubjectById(task.getSubjectId());
        List<GcpProjectItem> items = itemMapper.selectItemsByTaskId(taskId);
        JSONArray manifest = new JSONArray();
        for (GcpProjectItem item : items) {
            if (StringUtils.isEmpty(item.getSaKeyJsonEnc())) {
                continue;
            }
            JSONObject entry = new JSONObject(new LinkedHashMap<>());
            entry.put("orgId", subject != null ? subject.getOrgId() : "");
            entry.put("parentResource", task.getParentResource());
            entry.put("billingAccountName", item.getBillingAccountName());
            entry.put("billingAccountId", resolveBillingAccountId(item.getBillingAccountName()));
            entry.put("projectId", item.getProjectId());
            entry.put("projectNumber", item.getProjectNumber());
            entry.put("serviceAccount", item.getSaEmail());
            entry.put("keyId", item.getKeyId());
            entry.put("keyStatus", item.getKeyStatus());
            entry.put("keyCreateTime", formatDate(item.getKeyCreateTime()));
            entry.put("keyExpireTime", formatDate(item.getKeyExpireTime()));
            entry.put("authMode", task.getAuthMode());
            entry.put("verifyStatus", item.getVerifyStatus());
            entry.put("verifyErrorType", item.getVerifyErrorType());
            entry.put("verifyModel", task.getVerifyModel());
            entry.put("verifyLocation", task.getVerifyLocation());
            entry.put("credentials", JSON.parseObject(cryptoService.decrypt(item.getSaKeyJsonEnc())));
            manifest.add(entry);
        }
        return JSON.toJSONString(manifest, JSONWriter.Feature.PrettyFormat);
    }

    @Override
    public byte[] buildTaskZipBytes(Long taskId) {
        GcpBatchTask task = taskMapper.selectGcpBatchTaskById(taskId);
        if (task == null) {
            throw new ServiceException("批次任务不存在");
        }
        List<GcpProjectItem> items = itemMapper.selectItemsByTaskId(taskId);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            int exported = 0;
            for (GcpProjectItem item : items) {
                if (StringUtils.isEmpty(item.getSaKeyJsonEnc())) {
                    continue;
                }
                String rawJson = cryptoService.decrypt(item.getSaKeyJsonEnc());
                ZipEntry entry = new ZipEntry(item.getProjectId() + ".json");
                zos.putNextEntry(entry);
                zos.write(rawJson.getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
                exported++;
            }
            if (exported == 0) {
                throw new ServiceException("该批次暂无可导出的成功 JSON 凭据");
            }
            String manifestJson = buildTaskManifestJson(taskId);
            zos.putNextEntry(new ZipEntry("_manifest.json"));
            zos.write(manifestJson.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("打包导出 ZIP 失败: " + e.getMessage());
        }
        return baos.toByteArray();
    }

    private void runItemsConcurrently(GcpBatchTask task, List<GcpProjectItem> items) {
        GcpSubject subject = subjectMapper.selectGcpSubjectById(task.getSubjectId());
        if (subject == null || StringUtils.isEmpty(subject.getMasterSaJsonEnc())) {
            markRemainingFailed(task.getId(), items, "主体不存在或未配置母体 SA JSON");
            return;
        }
        String masterSaJson = cryptoService.decrypt(subject.getMasterSaJsonEnc());
        Semaphore semaphore = subjectSemaphores.computeIfAbsent(subject.getId(), k -> new Semaphore(MAX_CONCURRENT_PER_SUBJECT));
        List<String> enableApis = parseApiList(task.getEnableApis());

        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (GcpProjectItem item : items) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                boolean acquired = false;
                try {
                    semaphore.acquire();
                    acquired = true;
                    processSingleItem(task, item, masterSaJson, enableApis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    markItemFailed(item, "任务线程被中断");
                } finally {
                    if (acquired) {
                        semaphore.release();
                    }
                    refreshTaskProgress(task.getId(), true);
                }
            }, taskExecutor);
            futures.add(future);
        }
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        refreshTaskProgress(task.getId(), false);
    }

    private void processSingleItem(GcpBatchTask task, GcpProjectItem item, String masterSaJson, List<String> enableApis) {
        try {
            String masterToken = gcpRestClient.getAccessToken(masterSaJson);

            // Step 1: Create GCP Project
            if (needsStep(item.getLastSuccessStep(), Step.PROJECT_CREATED)) {
                String projectNumber = gcpRestClient.createProject(
                        masterToken,
                        item.getProjectId(),
                        item.getProjectName(),
                        task.getParentResource()
                );
                item.setProjectNumber(projectNumber);
                advanceItemStep(item, Step.PROJECT_CREATED);
            }

            // Step 2: Link Billing Account（无可用结算单时跳过，允许创建后手动绑定）
            if (needsStep(item.getLastSuccessStep(), Step.BILLING_LINKED)) {
                GcpBillingAccount billing = resolveBillingForItem(task);
                if (billing != null) {
                    try {
                        gcpRestClient.linkBillingAccount(masterToken, item.getProjectId(), billing.getBillingAccountName());
                    } catch (GcpApiException linkEx) {
                        if (task.getBillingAccountId() == null && isBillingQuotaError(linkEx)) {
                            GcpBillingAccount fallback = resolveFallbackBilling(task.getSubjectId(), billing.getId());
                            if (fallback == null) {
                                throw linkEx;
                            }
                            billing = fallback;
                            gcpRestClient.linkBillingAccount(masterToken, item.getProjectId(), billing.getBillingAccountName());
                        } else {
                            throw linkEx;
                        }
                    }
                    billingAccountMapper.incrementLinkedCount(billing.getId());
                    item.setBillingAccountId(billing.getId());
                    item.setBillingAccountName(billing.getBillingAccountName());
                    advanceItemStep(item, Step.BILLING_LINKED);
                } else {
                    log.info("No available billing account for subject {}, skip billing link for project {}",
                            task.getSubjectId(), item.getProjectId());
                }
            }

            // Step 3: Batch Enable APIs (IAM + Vertex AI etc.)
            if (needsStep(item.getLastSuccessStep(), Step.API_ENABLED)) {
                gcpRestClient.batchEnableServices(masterToken, item.getProjectId(), enableApis);
                advanceItemStep(item, Step.API_ENABLED);
            }

            // Step 3.5: 预算与阈值告警（文档 04 章步骤 2），失败不阻断开通主流程
            if (Integer.valueOf(1).equals(task.getBudgetEnabled()) && StringUtils.isNotEmpty(item.getProjectNumber())) {
                try {
                    applyBudgetForItem(task, item, masterToken);
                } catch (Exception budgetEx) {
                    log.warn("Apply budget failed for project {}: {}", item.getProjectId(), budgetEx.getMessage());
                }
            }

            // Step 4: Create Service Account & Grant Project IAM Role
            if (needsStep(item.getLastSuccessStep(), Step.SA_CREATED)) {
                String accountId = task.getSaNamePrefix();
                String saEmail = gcpRestClient.createServiceAccount(
                        masterToken,
                        item.getProjectId(),
                        accountId,
                        accountId
                );
                gcpRestClient.grantProjectIamRole(masterToken, item.getProjectId(), saEmail, task.getGrantRole());
                item.setSaEmail(saEmail);
                advanceItemStep(item, Step.SA_CREATED);
            }

            // Step 5: Create Service Account Key JSON（authMode=ADC/WIF 时跳过，文档 06/07 章）
            String childSaJson = null;
            boolean needKey = Integer.valueOf(1).equals(task.getCreateKey());
            if (needKey) {
                if (needsStep(item.getLastSuccessStep(), Step.KEY_CREATED)) {
                    GcpRestClient.ServiceAccountKeyInfo keyInfo = gcpRestClient.createServiceAccountKey(
                            masterToken, item.getProjectId(), item.getSaEmail());
                    childSaJson = keyInfo.getPrivateKeyJson();
                    item.setSaKeyJsonEnc(cryptoService.encrypt(childSaJson));
                    item.setKeyId(keyInfo.getKeyId());
                    item.setKeyCreateTime(new Date());
                    item.setKeyStatus("ACTIVE");
                    int validityDays = task.getKeyValidityDays() == null
                            ? DEFAULT_KEY_VALIDITY_DAYS : task.getKeyValidityDays();
                    if (validityDays > 0) {
                        item.setKeyExpireTime(new Date(System.currentTimeMillis()
                                + validityDays * 24L * 60L * 60L * 1000L));
                    }
                    advanceItemStep(item, Step.KEY_CREATED);
                } else if (StringUtils.isNotEmpty(item.getSaKeyJsonEnc())) {
                    childSaJson = cryptoService.decrypt(item.getSaKeyJsonEnc());
                }
            }

            // Step 6: Optional Vertex AI Gemini Verification
            if (Integer.valueOf(1).equals(task.getAutoVerify())) {
                if (StringUtils.isEmpty(childSaJson)) {
                    item.setVerifyStatus("SKIPPED");
                    item.setVerifyErrorType("NONE");
                    item.setVerifyMsg("认证方式为 " + StringUtils.defaultIfEmpty(task.getAuthMode(), AUTH_MODE_JSON_KEY)
                            + "，未生成 JSON 密钥；请按文档 07 章使用 ADC 或工作负载身份本地验证");
                } else if (item.getBillingAccountId() == null
                        && StringUtils.isEmpty(item.getBillingAccountName())) {
                    item.setVerifyStatus("SKIPPED");
                    item.setVerifyErrorType("NONE");
                    item.setVerifyMsg("项目尚未绑定结算单，已跳过自动验收；请手动绑定结算单后再验收");
                } else {
                    try {
                        // 验收前置校验（文档 05 章步骤 1-2）
                        if (Integer.valueOf(1).equals(task.getPrecheckVerify())) {
                            GcpRestClient.VerifyPrecheck precheck = gcpRestClient.precheckVerify(
                                    masterToken,
                                    item.getProjectId(),
                                    task.getVerifyLocation(),
                                    item.getBillingAccountName()
                            );
                            if (!precheck.isPassed()) {
                                item.setVerifyStatus("FAIL");
                                item.setVerifyErrorType(classifyVerifyError(precheck.getMessage()));
                                item.setVerifyMsg(StringUtils.substring("前置校验未通过：" + precheck.getMessage(), 0, 480));
                                item.setStepStatus(Step.SUCCESS.name());
                                item.setLastSuccessStep(Step.SUCCESS.name());
                                item.setErrorMsg("");
                                itemMapper.updateGcpProjectItem(item);
                                return;
                            }
                        }
                        String verifyReply = gcpRestClient.verifyVertexGemini(
                                childSaJson,
                                item.getProjectId(),
                                task.getVerifyLocation(),
                                task.getVerifyModel()
                        );
                        item.setVerifyStatus("PASS");
                        item.setVerifyErrorType("NONE");
                        item.setVerifyMsg(StringUtils.substring(verifyReply, 0, 480));
                    } catch (Exception verifyEx) {
                        item.setVerifyStatus("FAIL");
                        item.setVerifyErrorType(classifyVerifyError(verifyEx.getMessage()));
                        item.setVerifyMsg(StringUtils.substring(verifyEx.getMessage(), 0, 480));
                    }
                }
            } else {
                item.setVerifyStatus("SKIPPED");
                item.setVerifyErrorType("NONE");
            }

            item.setStepStatus(Step.SUCCESS.name());
            item.setLastSuccessStep(Step.SUCCESS.name());
            item.setErrorMsg("");
            itemMapper.updateGcpProjectItem(item);
        } catch (Exception e) {
            log.warn("Provision failed for project {} at step {}: {}", item.getProjectId(), item.getLastSuccessStep(), e.getMessage());
            markItemFailed(item, e.getMessage());
        }
    }

    /**
     * 为单个项目配置预算与阈值告警。
     */
    private void applyBudgetForItem(GcpBatchTask task, GcpProjectItem item, String masterToken) {
        String billingName = StringUtils.defaultIfEmpty(item.getBillingAccountName(), "");
        if (StringUtils.isEmpty(billingName)) {
            GcpBillingAccount billing = billingAccountMapper.selectGcpBillingAccountById(item.getBillingAccountId());
            billingName = billing != null ? billing.getBillingAccountName() : "";
        }
        if (StringUtils.isEmpty(billingName) || StringUtils.isEmpty(item.getProjectNumber())) {
            return;
        }
        List<Integer> thresholds = parseThresholds(task.getBudgetThresholds());
        gcpRestClient.upsertProjectBudget(
                masterToken,
                billingName,
                item.getProjectNumber(),
                "gcp-" + item.getProjectId() + "-budget",
                task.getBudgetAmount() != null ? task.getBudgetAmount().toPlainString() : "0",
                task.getBudgetCurrency(),
                thresholds,
                task.getSubjectId() != null ? resolveQuotaProject(task) : null
        );
    }

    /**
     * 用母体 SA 所属项目作为 x-goog-user-project，满足 Budget API 的配额项目要求。
     */
    private String resolveQuotaProject(GcpBatchTask task) {
        GcpSubject subject = subjectMapper.selectGcpSubjectById(task.getSubjectId());
        return subject != null ? subject.getMasterProjectId() : null;
    }

    private void advanceItemStep(GcpProjectItem item, Step step) {
        item.setStepStatus(step.name());
        item.setLastSuccessStep(step.name());
        item.setErrorMsg("");
        itemMapper.updateGcpProjectItem(item);
    }

    private void markItemFailed(GcpProjectItem item, String message) {
        GcpProjectItem update = new GcpProjectItem();
        update.setId(item.getId());
        update.setStepStatus("FAILED");
        update.setLastSuccessStep(StringUtils.defaultIfEmpty(item.getLastSuccessStep(), Step.INIT.name()));
        update.setErrorMsg(StringUtils.substring(StringUtils.defaultString(message, "未知错误"), 0, 1900));
        update.setVerifyErrorType(classifyVerifyError(message));
        itemMapper.updateGcpProjectItem(update);
    }

    /**
     * 从 billingAccounts/XXXX-XXXX-XXXX-XXXX 资源名解析出结算账号 ID。
     */
    private String resolveBillingAccountId(String billingAccountName) {
        if (StringUtils.isEmpty(billingAccountName)) {
            return "";
        }
        return billingAccountName.startsWith("billingAccounts/")
                ? billingAccountName.substring("billingAccounts/".length())
                : billingAccountName;
    }

    private String formatDate(Date date) {
        return date == null ? "" : new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date);
    }

    private void markRemainingFailed(Long taskId, List<GcpProjectItem> items, String message) {
        for (GcpProjectItem item : items) {
            markItemFailed(item, message);
        }
        refreshTaskProgress(taskId, false);
    }

    private void prepareItemForRetry(GcpProjectItem item) {
        GcpProjectItem update = new GcpProjectItem();
        update.setId(item.getId());
        String resumeStep = StringUtils.defaultIfEmpty(item.getLastSuccessStep(), Step.INIT.name());
        update.setStepStatus(resumeStep);
        update.setErrorMsg("");
        update.setRetryCount((item.getRetryCount() == null ? 0 : item.getRetryCount()) + 1);
        itemMapper.updateGcpProjectItem(update);
        item.setStepStatus(resumeStep);
        item.setErrorMsg("");
        item.setRetryCount(update.getRetryCount());
    }

    private void refreshTaskProgress(Long taskId, boolean stillRunning) {
        Object lock = taskLocks.computeIfAbsent(taskId, k -> new Object());
        synchronized (lock) {
            List<GcpProjectItem> allItems = itemMapper.selectItemsByTaskId(taskId);
            int success = 0;
            int fail = 0;
            for (GcpProjectItem it : allItems) {
                if ("SUCCESS".equals(it.getStepStatus())) {
                    success++;
                } else if ("FAILED".equals(it.getStepStatus())) {
                    fail++;
                }
            }
            String status;
            if (stillRunning && (success + fail) < allItems.size()) {
                status = "RUNNING";
            } else if (fail == 0 && success == allItems.size()) {
                status = "DONE";
            } else if (success > 0 && fail > 0) {
                status = "PARTIAL_FAIL";
            } else if (fail > 0) {
                status = "FAILED";
            } else {
                status = "RUNNING";
            }
            taskMapper.updateTaskProgress(taskId, success, fail, status);
        }
    }

    private synchronized GcpBillingAccount resolveBillingForItem(GcpBatchTask task) {
        if (task.getBillingAccountId() != null) {
            GcpBillingAccount pinned = billingAccountMapper.selectGcpBillingAccountById(task.getBillingAccountId());
            if (pinned == null || !Integer.valueOf(1).equals(pinned.getIsOpen()) || !"0".equals(pinned.getStatus())) {
                throw new ServiceException("指定的结算单不可用或已关闭");
            }
            if (pinned.getMaxProjectLimit() != null && pinned.getMaxProjectLimit() > 0
                    && pinned.getLinkedCount() >= pinned.getMaxProjectLimit()) {
                throw new ServiceException("指定结算单已达到系统设定的项目上限(" + pinned.getMaxProjectLimit() + ")");
            }
            return pinned;
        }
        List<GcpBillingAccount> available = billingAccountMapper.selectAvailableBySubjectId(task.getSubjectId());
        if (available.isEmpty()) {
            // 没有可用结算单时跳过自动绑定，允许先完成项目创建，后续手动绑定。
            return null;
        }
        return available.get(0);
    }

    private synchronized GcpBillingAccount resolveFallbackBilling(Long subjectId, Long excludeId) {
        List<GcpBillingAccount> available = billingAccountMapper.selectAvailableBySubjectId(subjectId);
        for (GcpBillingAccount acc : available) {
            if (!acc.getId().equals(excludeId)) {
                return acc;
            }
        }
        return null;
    }

    private boolean isBillingQuotaError(GcpApiException ex) {
        String msg = StringUtils.defaultString(ex.getMessage(), "").toLowerCase(Locale.ROOT);
        return msg.contains("quota") || msg.contains("billing") && msg.contains("limit");
    }

    private boolean needsStep(String lastSuccessStep, Step target) {
        return Step.fromName(lastSuccessStep).order < target.order;
    }

    /**
     * 校验并规范化端点地区。文档 05 章：global 端点不提供数据驻留保证，区域端点必须在支持列表内。
     */
    private String normalizeVerifyLocation(String location) {
        String loc = StringUtils.trimToEmpty(location);
        if (StringUtils.isEmpty(loc)) {
            return DEFAULT_LOCATION;
        }
        try {
            return gcpRestClient.normalizeLocation(loc);
        } catch (GcpApiException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    /**
     * 规范化认证方式。文档 06 章：组织禁止创建密钥时应改用 ADC 或工作负载身份。
     */
    private String normalizeAuthMode(String authMode, Integer createKey, GcpSubject subject) {
        String mode = StringUtils.trimToEmpty(authMode).toUpperCase(Locale.ROOT);
        if (StringUtils.isEmpty(mode)) {
            // 未显式指定时按主体策略状态推断：BLOCKED 则默认 ADC，避免强制关闭组织安全策略。
            if (subject != null && "BLOCKED".equals(subject.getOrgPolicyStatus())) {
                return AUTH_MODE_ADC;
            }
            return AUTH_MODE_JSON_KEY;
        }
        if (!AUTH_MODE_JSON_KEY.equals(mode) && !AUTH_MODE_ADC.equals(mode) && !AUTH_MODE_WIF.equals(mode)) {
            throw new ServiceException("认证方式仅支持 " + AUTH_MODE_JSON_KEY + " / " + AUTH_MODE_ADC + " / " + AUTH_MODE_WIF);
        }
        return mode;
    }

    /**
     * 是否创建 JSON 密钥：仅 JSON_KEY 模式且显式未关闭时创建。
     */
    private Integer resolveCreateKey(Integer createKey, String rawAuthMode) {
        String mode = StringUtils.trimToEmpty(rawAuthMode).toUpperCase(Locale.ROOT);
        if (AUTH_MODE_ADC.equals(mode) || AUTH_MODE_WIF.equals(mode)) {
            return 0;
        }
        if (createKey == null) {
            return 1;
        }
        return createKey;
    }

    private Integer normalizeBudgetEnabled(Integer budgetEnabled) {
        if (budgetEnabled == null) {
            return 0;
        }
        return budgetEnabled == 1 ? 1 : 0;
    }

    /**
     * 规范化预算阈值：仅接受 1-100 的整数百分比，默认 50,90,100。
     */
    private String normalizeBudgetThresholds(String thresholds) {
        List<Integer> parsed = parseThresholds(thresholds);
        if (parsed.isEmpty()) {
            parsed = parseThresholds(DEFAULT_BUDGET_THRESHOLDS);
        }
        StringBuilder sb = new StringBuilder();
        for (Integer pct : parsed) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(pct);
        }
        return sb.toString();
    }

    private List<Integer> parseThresholds(String thresholds) {
        List<Integer> result = new ArrayList<>();
        String raw = StringUtils.trimToEmpty(thresholds);
        if (StringUtils.isEmpty(raw)) {
            return result;
        }
        for (String part : raw.split("[,\\s]+")) {
            String token = StringUtils.trimToEmpty(part);
            if (StringUtils.isEmpty(token)) {
                continue;
            }
            try {
                int pct = Integer.parseInt(token);
                if (pct > 0 && pct <= 100 && !result.contains(pct)) {
                    result.add(pct);
                }
            } catch (NumberFormatException ignored) {
                // 忽略非法阈值，避免单个错误值阻断整批任务
            }
        }
        return result;
    }

    /**
     * 按文档 08 章"常见错误"表把验收异常归类，便于聚合统计与针对性重试。
     */
    private String classifyVerifyError(String message) {
        if (StringUtils.isEmpty(message)) {
            return "NONE";
        }
        String msg = message.toLowerCase(Locale.ROOT);
        if (msg.contains("401") || msg.contains("unauthenticated") || msg.contains("invalid_grant")) {
            return "401";
        }
        if (msg.contains("403") || msg.contains("permission_denied") || msg.contains("permission denied")) {
            return "403";
        }
        if (msg.contains("404") || msg.contains("not_found") || msg.contains("not found")) {
            return "404";
        }
        if (msg.contains("429") || msg.contains("resource_exhausted") || msg.contains("quota")) {
            return "429";
        }
        return "OTHER";
    }

    private void validateBillingSelection(Long subjectId, Long billingAccountId) {
        // 未选择结算单时允许创建项目，后续可在项目明细中手动批量绑定结算单。
        if (billingAccountId == null) {
            return;
        }
        GcpBillingAccount acc = billingAccountMapper.selectGcpBillingAccountById(billingAccountId);
        if (acc == null || !subjectId.equals(acc.getSubjectId())) {
            throw new ServiceException("所选结算单不属于该主体");
        }
        if (!Integer.valueOf(1).equals(acc.getIsOpen()) || !"0".equals(acc.getStatus())) {
            throw new ServiceException("所选结算单未启用或已关闭");
        }
        if (acc.getMaxProjectLimit() != null && acc.getMaxProjectLimit() > 0
                && acc.getLinkedCount() >= acc.getMaxProjectLimit()) {
            throw new ServiceException("所选结算单已达到最大项目绑定上限");
        }
    }

    private String normalizeApiListJson(String enableApis) {
        Set<String> set = new LinkedHashSet<>();
        set.add("iam.googleapis.com");
        if (StringUtils.isEmpty(enableApis)) {
            set.add("aiplatform.googleapis.com");
        } else {
            String trimmed = enableApis.trim();
            if (trimmed.startsWith("[")) {
                JSONArray arr = JSON.parseArray(trimmed);
                if (arr != null) {
                    for (int i = 0; i < arr.size(); i++) {
                        String api = StringUtils.trimToEmpty(arr.getString(i));
                        if (StringUtils.isNotEmpty(api)) {
                            set.add(api);
                        }
                    }
                }
            } else {
                for (String part : trimmed.split("[,\\s]+")) {
                    String api = StringUtils.trimToEmpty(part);
                    if (StringUtils.isNotEmpty(api)) {
                        set.add(api);
                    }
                }
            }
        }
        return JSON.toJSONString(new ArrayList<>(set));
    }

    private List<String> parseApiList(String enableApisJson) {
        if (StringUtils.isEmpty(enableApisJson)) {
            return JSON.parseArray(DEFAULT_APIS, String.class);
        }
        return JSON.parseArray(enableApisJson, String.class);
    }

    private String normalizeSaPrefix(String saNamePrefix) {
        String raw = StringUtils.defaultIfEmpty(StringUtils.trimToEmpty(saNamePrefix), DEFAULT_SA_PREFIX)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9-]", "-");
        if (!raw.matches("^[a-z].*")) {
            raw = "sa-" + raw;
        }
        if (raw.length() < 6) {
            raw = raw + "-runner";
        }
        if (raw.length() > 28) {
            raw = raw.substring(0, 28);
        }
        return raw.replaceAll("-+$", "");
    }

    private String buildProjectId(String prefix, String dateTag, String seq) {
        String rand = randomAlnum(3);
        String candidate = prefix + "-" + dateTag + "-" + seq + "-" + rand;
        if (candidate.length() > 30) {
            int maxPrefix = Math.max(2, 30 - (1 + dateTag.length() + 1 + seq.length() + 1 + rand.length()));
            String trimmedPrefix = prefix.substring(0, Math.min(prefix.length(), maxPrefix)).replaceAll("-+$", "");
            candidate = trimmedPrefix + "-" + dateTag + "-" + seq + "-" + rand;
        }
        return candidate;
    }

    private String generateTaskNo() {
        return "GCP" + new SimpleDateFormat("yyyyMMddHHmmss").format(new Date()) + randomAlnum(4).toUpperCase(Locale.ROOT);
    }

    private String randomAlnum(int length) {
        final String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder sb = new StringBuilder(length);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}
