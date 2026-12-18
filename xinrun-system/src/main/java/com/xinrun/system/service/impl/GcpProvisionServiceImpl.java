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
            throw new ServiceException("检测到该主体受组织密钥策略禁用限制，请先在主体管理页点击“一键尝试豁免”");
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
        task.setVerifyLocation(StringUtils.defaultIfEmpty(StringUtils.trimToEmpty(task.getVerifyLocation()), DEFAULT_LOCATION));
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
            item.setCreateBy(task.getCreateBy());
            items.add(item);
        }
        itemMapper.batchInsertGcpProjectItems(items);
        return task;
    }

    @Override
    public void executeBatchTaskAsync(Long taskId) {
        taskExecutor.execute(() -> {
            GcpBatchTask task = taskMapper.selectGcpBatchTaskById(taskId);
            if (task == null) {
                return;
            }
            List<GcpProjectItem> items = itemMapper.selectItemsByTaskId(taskId);
            runItemsConcurrently(task, items);
        });
    }

    @Override
    public void retryFailedItemsAsync(Long taskId) {
        GcpBatchTask task = taskMapper.selectGcpBatchTaskById(taskId);
        if (task == null) {
            throw new ServiceException("批次任务不存在");
        }
        List<GcpProjectItem> failedItems = itemMapper.selectFailedItemsByTaskId(taskId);
        if (failedItems.isEmpty()) {
            throw new ServiceException("该批次没有失败的项目可重试");
        }
        taskMapper.updateTaskProgress(taskId, task.getSuccessCount(), task.getFailCount(), "RUNNING");
        for (GcpProjectItem item : failedItems) {
            prepareItemForRetry(item);
        }
        taskExecutor.execute(() -> runItemsConcurrently(task, failedItems));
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
        prepareItemForRetry(item);
        taskMapper.updateTaskProgress(task.getId(), task.getSuccessCount(), task.getFailCount(), "RUNNING");
        taskExecutor.execute(() -> runItemsConcurrently(task, List.of(item)));
    }

    @Override
    public GcpProjectItem verifySingleItem(Long itemId) {
        GcpProjectItem item = itemMapper.selectGcpProjectItemById(itemId);
        if (item == null) {
            throw new ServiceException("项目明细不存在");
        }
        if (StringUtils.isEmpty(item.getSaKeyJsonEnc())) {
            throw new ServiceException("该项目尚未生成 SA 密钥 JSON，无法验收");
        }
        GcpBatchTask task = taskMapper.selectGcpBatchTaskById(item.getTaskId());
        String model = task != null ? task.getVerifyModel() : DEFAULT_MODEL;
        String location = task != null ? task.getVerifyLocation() : DEFAULT_LOCATION;
        String childSaJson = cryptoService.decrypt(item.getSaKeyJsonEnc());

        GcpProjectItem update = new GcpProjectItem();
        update.setId(item.getId());
        try {
            String reply = gcpRestClient.verifyVertexGemini(childSaJson, item.getProjectId(), location, model);
            update.setVerifyStatus("PASS");
            update.setVerifyMsg(StringUtils.substring(reply, 0, 480));
        } catch (Exception e) {
            update.setVerifyStatus("FAIL");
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
        itemMapper.deleteByTaskIds(ids);
        return taskMapper.deleteGcpBatchTaskByIds(ids);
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
            entry.put("projectId", item.getProjectId());
            entry.put("projectNumber", item.getProjectNumber());
            entry.put("serviceAccount", item.getSaEmail());
            entry.put("verifyStatus", item.getVerifyStatus());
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

            // Step 2: Link Billing Account
            if (needsStep(item.getLastSuccessStep(), Step.BILLING_LINKED)) {
                GcpBillingAccount billing = resolveBillingForItem(task);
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
            }

            // Step 3: Batch Enable APIs (IAM + Vertex AI etc.)
            if (needsStep(item.getLastSuccessStep(), Step.API_ENABLED)) {
                gcpRestClient.batchEnableServices(masterToken, item.getProjectId(), enableApis);
                advanceItemStep(item, Step.API_ENABLED);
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

            // Step 5: Create Service Account Key JSON
            String childSaJson;
            if (needsStep(item.getLastSuccessStep(), Step.KEY_CREATED)) {
                childSaJson = gcpRestClient.createServiceAccountKeyJson(masterToken, item.getProjectId(), item.getSaEmail());
                item.setSaKeyJsonEnc(cryptoService.encrypt(childSaJson));
                advanceItemStep(item, Step.KEY_CREATED);
            } else {
                childSaJson = cryptoService.decrypt(item.getSaKeyJsonEnc());
            }

            // Step 6: Optional Vertex AI Gemini Verification
            if (Integer.valueOf(1).equals(task.getAutoVerify())) {
                try {
                    String verifyReply = gcpRestClient.verifyVertexGemini(
                            childSaJson,
                            item.getProjectId(),
                            task.getVerifyLocation(),
                            task.getVerifyModel()
                    );
                    item.setVerifyStatus("PASS");
                    item.setVerifyMsg(StringUtils.substring(verifyReply, 0, 480));
                } catch (Exception verifyEx) {
                    item.setVerifyStatus("FAIL");
                    item.setVerifyMsg(StringUtils.substring(verifyEx.getMessage(), 0, 480));
                }
            } else {
                item.setVerifyStatus("SKIPPED");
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
        itemMapper.updateGcpProjectItem(update);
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
            throw new ServiceException("该主体下没有可用（开启且未达上限）的结算单");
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

    private void validateBillingSelection(Long subjectId, Long billingAccountId) {
        if (billingAccountId != null) {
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
        } else {
            List<GcpBillingAccount> available = billingAccountMapper.selectAvailableBySubjectId(subjectId);
            if (available.isEmpty()) {
                throw new ServiceException("该主体尚未同步或配置可用结算单，请先在主体管理页同步结算单");
            }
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
