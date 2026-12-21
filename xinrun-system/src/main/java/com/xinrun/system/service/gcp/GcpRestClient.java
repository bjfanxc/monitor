package com.xinrun.system.service.gcp;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.xinrun.common.utils.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight Google Cloud REST API client using Service Account JWT Bearer tokens.
 */
@Component
public class GcpRestClient {
    private static final Logger log = LoggerFactory.getLogger(GcpRestClient.class);

    private static final String CLOUD_PLATFORM_SCOPE = "https://www.googleapis.com/auth/cloud-platform";
    private static final String DEFAULT_TOKEN_URI = "https://oauth2.googleapis.com/token";
    private static final String KEY_CREATION_CONSTRAINT = "iam.disableServiceAccountKeyCreation";

    /**
     * 无数据驻留要求的全局端点。文档 05 章：global 端点不提供数据驻留保证。
     */
    public static final String LOCATION_GLOBAL = "global";

    /**
     * 支持数据驻留的区域端点白名单（Vertex Gemini 常用区域）。
     * 文档 05 章：有数据处理地区要求时应选择同时满足企业政策和模型支持范围的地区端点。
     */
    public static final List<String> RESIDENCY_LOCATIONS = List.of(
            "us-central1", "us-east1", "us-east4", "us-east5", "us-south1", "us-west1", "us-west4",
            "northamerica-northeast1",
            "southamerica-east1",
            "europe-west1", "europe-west2", "europe-west3", "europe-west4", "europe-west6",
            "europe-west8", "europe-west9", "europe-north1", "europe-central2",
            "asia-east1", "asia-east2", "asia-northeast1", "asia-northeast3",
            "asia-south1", "asia-southeast1", "asia-southeast2",
            "australia-southeast1", "me-central1", "me-central2", "africa-south1"
    );

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    private final ConcurrentHashMap<String, CachedToken> tokenCache = new ConcurrentHashMap<>();

    public static class ServiceAccountMeta {
        private String projectId;
        private String clientEmail;
        private String privateKey;
        private String tokenUri;

        public String getProjectId() {
            return projectId;
        }

        public void setProjectId(String projectId) {
            this.projectId = projectId;
        }

        public String getClientEmail() {
            return clientEmail;
        }

        public void setClientEmail(String clientEmail) {
            this.clientEmail = clientEmail;
        }

        public String getPrivateKey() {
            return privateKey;
        }

        public void setPrivateKey(String privateKey) {
            this.privateKey = privateKey;
        }

        public String getTokenUri() {
            return tokenUri;
        }

        public void setTokenUri(String tokenUri) {
            this.tokenUri = tokenUri;
        }
    }

    public static class BillingAccountInfo {
        private String name;
        private String billingAccountId;
        private String displayName;
        private String currencyCode;
        private boolean open;
        private boolean masterBilling;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getBillingAccountId() {
            return billingAccountId;
        }

        public void setBillingAccountId(String billingAccountId) {
            this.billingAccountId = billingAccountId;
        }

        public String getDisplayName() {
            return displayName;
        }

        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }

        public String getCurrencyCode() {
            return currencyCode;
        }

        public void setCurrencyCode(String currencyCode) {
            this.currencyCode = currencyCode;
        }

        public boolean isOpen() {
            return open;
        }

        public void setOpen(boolean open) {
            this.open = open;
        }

        public boolean isMasterBilling() {
            return masterBilling;
        }

        public void setMasterBilling(boolean masterBilling) {
            this.masterBilling = masterBilling;
        }
    }

    public static class PolicyCheckResult {
        private String status;
        private String message;

        public PolicyCheckResult(String status, String message) {
            this.status = status;
            this.message = message;
        }

        public String getStatus() {
            return status;
        }

        public String getMessage() {
            return message;
        }
    }

    /**
     * 服务账号密钥元数据（不含私钥），用于密钥治理：到期轮换、调用归属与吊销。
     */
    public static class ServiceAccountKeyInfo {
        private String name;
        private String keyId;
        private String keyAlgorithm;
        private String keyOrigin;
        private String validAfterTime;
        private String validBeforeTime;
        private boolean userManaged;
        private String privateKeyJson;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getKeyId() {
            return keyId;
        }

        public void setKeyId(String keyId) {
            this.keyId = keyId;
        }

        public String getKeyAlgorithm() {
            return keyAlgorithm;
        }

        public void setKeyAlgorithm(String keyAlgorithm) {
            this.keyAlgorithm = keyAlgorithm;
        }

        public String getKeyOrigin() {
            return keyOrigin;
        }

        public void setKeyOrigin(String keyOrigin) {
            this.keyOrigin = keyOrigin;
        }

        public String getValidAfterTime() {
            return validAfterTime;
        }

        public void setValidAfterTime(String validAfterTime) {
            this.validAfterTime = validAfterTime;
        }

        public String getValidBeforeTime() {
            return validBeforeTime;
        }

        public void setValidBeforeTime(String validBeforeTime) {
            this.validBeforeTime = validBeforeTime;
        }

        public boolean isUserManaged() {
            return userManaged;
        }

        public void setUserManaged(boolean userManaged) {
            this.userManaged = userManaged;
        }

        /**
         * 仅在创建密钥时携带私钥明文，列表/查询接口始终为 null，避免误泄漏。
         */
        public String getPrivateKeyJson() {
            return privateKeyJson;
        }

        public void setPrivateKeyJson(String privateKeyJson) {
            this.privateKeyJson = privateKeyJson;
        }
    }

    /**
     * 验收前置校验结果：项目结算账号、Vertex API 启用状态、端点地区驻留能力。
     */
    public static class VerifyPrecheck {
        private boolean passed;
        private String billingAccountName;
        private boolean billingLinked;
        private boolean vertexApiEnabled;
        private String enabledServiceName;
        private boolean residencyGuaranteed;
        private String message;

        public boolean isPassed() {
            return passed;
        }

        public void setPassed(boolean passed) {
            this.passed = passed;
        }

        public String getBillingAccountName() {
            return billingAccountName;
        }

        public void setBillingAccountName(String billingAccountName) {
            this.billingAccountName = billingAccountName;
        }

        public boolean isBillingLinked() {
            return billingLinked;
        }

        public void setBillingLinked(boolean billingLinked) {
            this.billingLinked = billingLinked;
        }

        public boolean isVertexApiEnabled() {
            return vertexApiEnabled;
        }

        public void setVertexApiEnabled(boolean vertexApiEnabled) {
            this.vertexApiEnabled = vertexApiEnabled;
        }

        public String getEnabledServiceName() {
            return enabledServiceName;
        }

        public void setEnabledServiceName(String enabledServiceName) {
            this.enabledServiceName = enabledServiceName;
        }

        public boolean isResidencyGuaranteed() {
            return residencyGuaranteed;
        }

        public void setResidencyGuaranteed(boolean residencyGuaranteed) {
            this.residencyGuaranteed = residencyGuaranteed;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    /**
     * Cloud Billing Budget 配置快照。
     */
    public static class BudgetInfo {
        private String name;
        private String displayName;
        private String amountUnits;
        private String currencyCode;
        private String budgetFilter;
        private String thresholdRules;
        private boolean exists;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDisplayName() {
            return displayName;
        }

        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }

        public String getAmountUnits() {
            return amountUnits;
        }

        public void setAmountUnits(String amountUnits) {
            this.amountUnits = amountUnits;
        }

        public String getCurrencyCode() {
            return currencyCode;
        }

        public void setCurrencyCode(String currencyCode) {
            this.currencyCode = currencyCode;
        }

        public String getBudgetFilter() {
            return budgetFilter;
        }

        public void setBudgetFilter(String budgetFilter) {
            this.budgetFilter = budgetFilter;
        }

        public String getThresholdRules() {
            return thresholdRules;
        }

        public void setThresholdRules(String thresholdRules) {
            this.thresholdRules = thresholdRules;
        }

        public boolean isExists() {
            return exists;
        }

        public void setExists(boolean exists) {
            this.exists = exists;
        }
    }

    private static class CachedToken {
        private final String accessToken;
        private final long expiresAtEpochSec;

        private CachedToken(String accessToken, long expiresAtEpochSec) {
            this.accessToken = accessToken;
            this.expiresAtEpochSec = expiresAtEpochSec;
        }
    }

    public ServiceAccountMeta parseServiceAccountJson(String saJson) {
        if (StringUtils.isEmpty(saJson)) {
            throw new GcpApiException(400, "INVALID_ARGUMENT", "服务账号 JSON 不能为空");
        }
        JSONObject obj;
        try {
            obj = JSON.parseObject(saJson);
        } catch (Exception e) {
            throw new GcpApiException(400, "INVALID_ARGUMENT", "服务账号 JSON 格式不合法");
        }
        if (obj == null || !"service_account".equals(obj.getString("type"))) {
            throw new GcpApiException(400, "INVALID_ARGUMENT", "JSON 中 type 必须为 service_account");
        }
        String clientEmail = obj.getString("client_email");
        String privateKey = obj.getString("private_key");
        String projectId = obj.getString("project_id");
        String tokenUri = obj.getString("token_uri");
        if (StringUtils.isEmpty(clientEmail) || StringUtils.isEmpty(privateKey)) {
            throw new GcpApiException(400, "INVALID_ARGUMENT", "服务账号 JSON 缺少 client_email 或 private_key");
        }
        ServiceAccountMeta meta = new ServiceAccountMeta();
        meta.setProjectId(StringUtils.trimToEmpty(projectId));
        meta.setClientEmail(clientEmail.trim());
        meta.setPrivateKey(privateKey);
        meta.setTokenUri(StringUtils.isEmpty(tokenUri) ? DEFAULT_TOKEN_URI : tokenUri.trim());
        return meta;
    }

    public String getAccessToken(String saJson) {
        ServiceAccountMeta meta = parseServiceAccountJson(saJson);
        long now = System.currentTimeMillis() / 1000L;
        String cacheKey = meta.getClientEmail() + "|" + meta.getTokenUri();
        CachedToken cached = tokenCache.get(cacheKey);
        if (cached != null && cached.expiresAtEpochSec - 180 > now) {
            return cached.accessToken;
        }
        String jwt = buildSignedJwt(meta, now);
        String form = "grant_type=" + urlEncode("urn:ietf:params:oauth:grant-type:jwt-bearer")
                + "&assertion=" + urlEncode(jwt);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(meta.getTokenUri()))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                .build();
        JSONObject resp = executeJson(req, null);
        String accessToken = resp.getString("access_token");
        long expiresIn = resp.getLongValue("expires_in", 3600L);
        if (StringUtils.isEmpty(accessToken)) {
            throw new GcpApiException(401, "AUTH_FAILED", "换取 Google OAuth2 Access Token 失败");
        }
        tokenCache.put(cacheKey, new CachedToken(accessToken, now + expiresIn));
        return accessToken;
    }

    public List<BillingAccountInfo> listBillingAccounts(String accessToken) {
        List<BillingAccountInfo> result = new ArrayList<>();
        String pageToken = null;
        do {
            String url = "https://cloudbilling.googleapis.com/v1/billingAccounts?pageSize=100";
            if (StringUtils.isNotEmpty(pageToken)) {
                url += "&pageToken=" + urlEncode(pageToken);
            }
            JSONObject resp = sendJson("GET", url, accessToken, null);
            JSONArray array = resp.getJSONArray("billingAccounts");
            if (array != null) {
                for (int i = 0; i < array.size(); i++) {
                    JSONObject item = array.getJSONObject(i);
                    String name = item.getString("name");
                    if (StringUtils.isEmpty(name)) {
                        continue;
                    }
                    BillingAccountInfo info = new BillingAccountInfo();
                    info.setName(name);
                    info.setBillingAccountId(name.startsWith("billingAccounts/") ? name.substring("billingAccounts/".length()) : name);
                    info.setDisplayName(StringUtils.defaultString(item.getString("displayName"), info.getBillingAccountId()));
                    info.setCurrencyCode(StringUtils.defaultString(item.getString("currencyCode"), ""));
                    info.setOpen(item.getBooleanValue("open"));
                    result.add(info);
                }
            }
            pageToken = resp.getString("nextPageToken");
        } while (StringUtils.isNotEmpty(pageToken));
        return result;
    }

    /**
     * 读取单个结算账号详情，用于验收核对（文档 03 章"验收"段）。
     */
    public BillingAccountInfo getBillingAccount(String accessToken, String billingAccountName) {
        JSONObject item = sendJsonWithRetry(
                "GET",
                "https://cloudbilling.googleapis.com/v1/" + billingAccountName,
                accessToken,
                null,
                2,
                1_500L
        );
        BillingAccountInfo info = new BillingAccountInfo();
        info.setName(StringUtils.defaultString(item.getString("name"), billingAccountName));
        info.setBillingAccountId(info.getName().startsWith("billingAccounts/")
                ? info.getName().substring("billingAccounts/".length()) : info.getName());
        info.setDisplayName(StringUtils.defaultString(item.getString("displayName"), info.getBillingAccountId()));
        info.setCurrencyCode(StringUtils.defaultString(item.getString("currencyCode"), ""));
        info.setOpen(item.getBooleanValue("open"));
        info.setMasterBilling(item.getBooleanValue("masterBillingAccount"));
        return info;
    }

    /**
     * 读取 Organization 信息，用于主体连通性自检（文档 02 章步骤 3）。
     */
    public JSONObject getOrganization(String accessToken, String orgId) {
        return sendJsonWithRetry(
                "GET",
                "https://cloudresourcemanager.googleapis.com/v3/organizations/" + orgId,
                accessToken,
                null,
                2,
                1_500L
        );
    }

    /**
     * 读取 Folder 信息，用于校验主体 Folder 是否可达。
     */
    public JSONObject getFolder(String accessToken, String folderId) {
        return sendJsonWithRetry(
                "GET",
                "https://cloudresourcemanager.googleapis.com/v3/folders/" + folderId,
                accessToken,
                null,
                2,
                1_500L
        );
    }

    /**
     * 列出父级资源下的项目，用于存量项目盘点（文档 01/04 章）。
     */
    public List<JSONObject> listProjectsUnder(String accessToken, String parentResource) {
        List<JSONObject> result = new ArrayList<>();
        String pageToken = null;
        do {
            String url = "https://cloudresourcemanager.googleapis.com/v3/projects?parent="
                    + urlEncode(parentResource) + "&pageSize=100";
            if (StringUtils.isNotEmpty(pageToken)) {
                url += "&pageToken=" + urlEncode(pageToken);
            }
            JSONObject resp = sendJsonWithRetry("GET", url, accessToken, null, 2, 1_500L);
            JSONArray projects = resp.getJSONArray("projects");
            if (projects != null) {
                for (int i = 0; i < projects.size(); i++) {
                    JSONObject item = projects.getJSONObject(i);
                    if (item != null) {
                        result.add(item);
                    }
                }
            }
            pageToken = resp.getString("nextPageToken");
        } while (StringUtils.isNotEmpty(pageToken));
        return result;
    }

    /**
     * 列出父级资源下的文件夹，用于选择目标文件夹。
     */
    public List<JSONObject> listFoldersUnder(String accessToken, String parentResource) {
        List<JSONObject> result = new ArrayList<>();
        String pageToken = null;
        do {
            String url = "https://cloudresourcemanager.googleapis.com/v3/folders?parent="
                    + urlEncode(parentResource) + "&pageSize=100";
            if (StringUtils.isNotEmpty(pageToken)) {
                url += "&pageToken=" + urlEncode(pageToken);
            }
            JSONObject resp = sendJsonWithRetry("GET", url, accessToken, null, 2, 1_500L);
            JSONArray folders = resp.getJSONArray("folders");
            if (folders != null) {
                for (int i = 0; i < folders.size(); i++) {
                    JSONObject item = folders.getJSONObject(i);
                    if (item != null) {
                        result.add(item);
                    }
                }
            }
            pageToken = resp.getString("nextPageToken");
        } while (StringUtils.isNotEmpty(pageToken));
        return result;
    }

    /**
     * Check whether constraints/iam.disableServiceAccountKeyCreation blocks key creation on the parent resource.
     */
    public PolicyCheckResult checkKeyCreationPolicy(String accessToken, String masterProjectId, String parentResource) {
        if (StringUtils.isEmpty(parentResource)) {
            return new PolicyCheckResult("UNKNOWN", "未配置 Organization 或 Folder，无法校验组织策略");
        }
        String url = "https://orgpolicy.googleapis.com/v2/" + parentResource + "/policies/" + KEY_CREATION_CONSTRAINT + ":getEffectivePolicy";
        try {
            JSONObject resp = executeOrgPolicyCall("GET", url, accessToken, masterProjectId, null);
            return interpretEffectivePolicy(resp, parentResource);
        } catch (GcpApiException e) {
            if (e.getHttpStatus() == 404) {
                // 404 表示 parent 资源不存在或母体 SA 无法读取该层策略，并不代表策略已放行。
                // 新组织（2024-05-03 之后创建）默认启用 disableServiceAccountKeyCreation，
                // 此时 getEffectivePolicy 会返回继承的 enforce=true，而不是 404。
                // 因此这里必须保持 UNKNOWN 让用户复核，不能乐观判定为 ALLOWED。
                return new PolicyCheckResult("UNKNOWN",
                        "无法确认密钥策略（" + parentResource + " 返回 404）：请核对 Organization ID / Folder ID 是否正确，"
                                + "以及母体 SA 是否具备 Org Policy Viewer (roles/orgpolicy.policyViewer) 权限。"
                                + "未确认前请勿批量建 Key，可改用 ADC 或工作负载身份认证。");
            }
            if (e.getHttpStatus() == 403) {
                return new PolicyCheckResult("ERROR", "检测受阻(403)：母体 SA 需具备 Org Policy Viewer 权限，且母体项目需启用 orgpolicy.googleapis.com。详情：" + e.getMessage());
            }
            return new PolicyCheckResult("ERROR", "检测异常(" + e.getHttpStatus() + ")：" + e.getMessage());
        }
    }

    /**
     * Attempt to exempt/disable constraints/iam.disableServiceAccountKeyCreation on the parent resource.
     */
    public PolicyCheckResult exemptKeyCreationPolicy(String accessToken, String masterProjectId, String parentResource) {
        if (StringUtils.isEmpty(parentResource)) {
            return new PolicyCheckResult("ERROR", "主体未配置 Organization ID 或 Folder ID，无法执行策略豁免");
        }
        String policyName = parentResource + "/policies/" + KEY_CREATION_CONSTRAINT;
        String policyUrl = "https://orgpolicy.googleapis.com/v2/" + policyName;

        try {
            JSONObject existing = null;
            try {
                existing = executeOrgPolicyCall("GET", policyUrl, accessToken, masterProjectId, null);
            } catch (GcpApiException getEx) {
                if (getEx.getHttpStatus() != 404) {
                    throw getEx;
                }
            }

            JSONObject rule = new JSONObject();
            rule.put("enforce", false);
            JSONArray rules = new JSONArray();
            rules.add(rule);

            JSONObject spec = new JSONObject();
            spec.put("inheritFromParent", false);
            spec.put("rules", rules);

            if (existing != null) {
                JSONObject existingSpec = existing.getJSONObject("spec");
                if (existingSpec != null && StringUtils.isNotEmpty(existingSpec.getString("etag"))) {
                    spec.put("etag", existingSpec.getString("etag"));
                }
                JSONObject body = new JSONObject();
                body.put("name", policyName);
                body.put("spec", spec);
                executeOrgPolicyCall("PATCH", policyUrl + "?updateMask=spec", accessToken, masterProjectId, body);
            } else {
                JSONObject body = new JSONObject();
                body.put("name", policyName);
                body.put("spec", spec);
                executeOrgPolicyCall("POST", "https://orgpolicy.googleapis.com/v2/" + parentResource + "/policies", accessToken, masterProjectId, body);
            }

            PolicyCheckResult verified = checkKeyCreationPolicy(accessToken, masterProjectId, parentResource);
            if ("ALLOWED".equals(verified.getStatus())) {
                return new PolicyCheckResult("ALLOWED", "豁免成功！已在 " + parentResource + " 放行服务账号密钥创建策略");
            }
            return verified;
        } catch (GcpApiException e) {
            if (e.getHttpStatus() == 403) {
                return new PolicyCheckResult("BLOCKED", "尝试豁免失败(403)：母体 SA 缺少 Org Policy Administrator (roles/orgpolicy.policyAdmin) 权限，或需要在 GCP 控制台由组织管理员手动关闭 Disable service account key creation。详情：" + e.getMessage());
            }
            return new PolicyCheckResult("ERROR", "尝试豁免失败(" + e.getHttpStatus() + ")：" + e.getMessage());
        }
    }

    private JSONObject executeOrgPolicyCall(String method, String url, String accessToken, String masterProjectId, JSONObject body) {
        try {
            return sendJsonWithQuotaProject(method, url, accessToken, masterProjectId, body);
        } catch (GcpApiException e) {
            if (e.getHttpStatus() == 403 && StringUtils.isNotEmpty(masterProjectId)
                    && e.getMessage() != null && e.getMessage().contains("orgpolicy.googleapis.com")) {
                log.info("orgpolicy.googleapis.com disabled on master project {}, trying to enable automatically", masterProjectId);
                try {
                    batchEnableServices(accessToken, masterProjectId, List.of("orgpolicy.googleapis.com"));
                    return sendJsonWithQuotaProject(method, url, accessToken, masterProjectId, body);
                } catch (Exception enableEx) {
                    log.warn("Auto enable orgpolicy.googleapis.com failed: {}", enableEx.getMessage());
                }
            }
            throw e;
        }
    }

    private PolicyCheckResult interpretEffectivePolicy(JSONObject resp, String parentResource) {
        JSONObject spec = resp.getJSONObject("spec");
        if (spec == null) {
            return new PolicyCheckResult("ALLOWED", parentResource + " 未启用拦截规则，允许创建 SA 密钥");
        }
        JSONArray rules = spec.getJSONArray("rules");
        if (rules == null || rules.isEmpty()) {
            return new PolicyCheckResult("ALLOWED", parentResource + " 策略规则为空，允许创建 SA 密钥");
        }
        boolean enforced = false;
        for (int i = 0; i < rules.size(); i++) {
            JSONObject rule = rules.getJSONObject(i);
            if (rule != null && Boolean.TRUE.equals(rule.getBoolean("enforce"))) {
                enforced = true;
                break;
            }
        }
        if (enforced) {
            return new PolicyCheckResult("BLOCKED", "检测到 " + parentResource + " 生效了 constraints/" + KEY_CREATION_CONSTRAINT + "（默认禁止创建 SA 密钥 JSON），请点击“一键尝试豁免”或联系组织管理员放行");
        }
        return new PolicyCheckResult("ALLOWED", parentResource + " 已明确放行 SA 密钥创建（enforce=false）");
    }

    public String createProject(String accessToken, String projectId, String displayName, String parentResource) {
        JSONObject body = new JSONObject();
        body.put("projectId", projectId);
        body.put("displayName", StringUtils.defaultIfEmpty(displayName, projectId));
        if (StringUtils.isNotEmpty(parentResource)) {
            body.put("parent", parentResource);
        }
        JSONObject lro = sendJson("POST", "https://cloudresourcemanager.googleapis.com/v3/projects", accessToken, body);
        String opName = lro.getString("name");
        if (Boolean.TRUE.equals(lro.getBoolean("done")) && lro.getJSONObject("response") != null) {
            return extractProjectNumber(lro.getJSONObject("response"), accessToken, projectId);
        }
        if (StringUtils.isEmpty(opName)) {
            return getProjectNumber(accessToken, projectId);
        }
        JSONObject doneOp = pollOperation("https://cloudresourcemanager.googleapis.com/v3/" + opName, accessToken, 90_000L, 2_000L);
        return extractProjectNumber(doneOp.getJSONObject("response"), accessToken, projectId);
    }

    public String getProjectNumber(String accessToken, String projectId) {
        JSONObject project = sendJson("GET", "https://cloudresourcemanager.googleapis.com/v3/projects/" + projectId, accessToken, null);
        return extractProjectNumber(project, accessToken, projectId);
    }

    private String extractProjectNumber(JSONObject projectObj, String accessToken, String projectId) {
        if (projectObj != null) {
            String name = projectObj.getString("name");
            if (StringUtils.isNotEmpty(name) && name.startsWith("projects/")) {
                return name.substring("projects/".length());
            }
        }
        if (StringUtils.isNotEmpty(accessToken)) {
            JSONObject project = sendJson("GET", "https://cloudresourcemanager.googleapis.com/v3/projects/" + projectId, accessToken, null);
            String name = project.getString("name");
            if (StringUtils.isNotEmpty(name) && name.startsWith("projects/")) {
                return name.substring("projects/".length());
            }
        }
        return "";
    }

    public void linkBillingAccount(String accessToken, String projectId, String billingAccountName) {
        JSONObject body = new JSONObject();
        body.put("billingAccountName", billingAccountName);
        sendJsonWithRetry("PUT", "https://cloudbilling.googleapis.com/v1/projects/" + projectId + "/billingInfo", accessToken, body, 3, 2_500L);
    }

    public void batchEnableServices(String accessToken, String projectId, List<String> serviceIds) {
        if (serviceIds == null || serviceIds.isEmpty()) {
            return;
        }
        JSONObject body = new JSONObject();
        body.put("serviceIds", serviceIds);
        JSONObject lro = sendJsonWithRetry(
                "POST",
                "https://serviceusage.googleapis.com/v1/projects/" + projectId + "/services:batchEnable",
                accessToken,
                body,
                3,
                2_500L
        );
        if (Boolean.TRUE.equals(lro.getBoolean("done"))) {
            return;
        }
        String opName = lro.getString("name");
        if (StringUtils.isNotEmpty(opName)) {
            pollOperation("https://serviceusage.googleapis.com/v1/" + opName, accessToken, 120_000L, 2_500L);
        }
    }

    public String createServiceAccount(String accessToken, String projectId, String accountId, String displayName) {
        JSONObject saObj = new JSONObject();
        saObj.put("displayName", StringUtils.defaultIfEmpty(displayName, accountId));
        JSONObject body = new JSONObject();
        body.put("accountId", accountId);
        body.put("serviceAccount", saObj);

        try {
            JSONObject created = sendJsonWithRetry(
                    "POST",
                    "https://iam.googleapis.com/v1/projects/" + projectId + "/serviceAccounts",
                    accessToken,
                    body,
                    3,
                    2_500L
            );
            return created.getString("email");
        } catch (GcpApiException e) {
            if (e.getHttpStatus() == 409) {
                String expectedEmail = accountId + "@" + projectId + ".iam.gserviceaccount.com";
                JSONObject existing = sendJson(
                        "GET",
                        "https://iam.googleapis.com/v1/projects/" + projectId + "/serviceAccounts/" + expectedEmail,
                        accessToken,
                        null
                );
                return existing.getString("email");
            }
            throw e;
        }
    }

    public void grantProjectIamRole(String accessToken, String projectId, String saEmail, String role) {
        String member = "serviceAccount:" + saEmail;
        String targetRole = StringUtils.defaultIfEmpty(role, "roles/aiplatform.user");
        int maxAttempts = 5;
        GcpApiException lastEx = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                JSONObject getBody = new JSONObject();
                JSONObject options = new JSONObject();
                options.put("requestedPolicyVersion", 3);
                getBody.put("options", options);

                JSONObject policy = sendJson(
                        "POST",
                        "https://cloudresourcemanager.googleapis.com/v3/projects/" + projectId + ":getIamPolicy",
                        accessToken,
                        getBody
                );
                if (policy == null) {
                    policy = new JSONObject();
                }
                policy.put("version", 3);
                JSONArray bindings = policy.getJSONArray("bindings");
                if (bindings == null) {
                    bindings = new JSONArray();
                    policy.put("bindings", bindings);
                }

                boolean foundRole = false;
                boolean alreadyMember = false;
                for (int i = 0; i < bindings.size(); i++) {
                    JSONObject binding = bindings.getJSONObject(i);
                    if (binding != null && targetRole.equals(binding.getString("role")) && binding.getJSONObject("condition") == null) {
                        foundRole = true;
                        JSONArray members = binding.getJSONArray("members");
                        if (members == null) {
                            members = new JSONArray();
                            binding.put("members", members);
                        }
                        if (!members.contains(member)) {
                            members.add(member);
                        } else {
                            alreadyMember = true;
                        }
                        break;
                    }
                }
                if (alreadyMember) {
                    return;
                }
                if (!foundRole) {
                    JSONObject newBinding = new JSONObject();
                    newBinding.put("role", targetRole);
                    JSONArray members = new JSONArray();
                    members.add(member);
                    newBinding.put("members", members);
                    bindings.add(newBinding);
                }

                JSONObject setBody = new JSONObject();
                setBody.put("policy", policy);
                sendJson(
                        "POST",
                        "https://cloudresourcemanager.googleapis.com/v3/projects/" + projectId + ":setIamPolicy",
                        accessToken,
                        setBody
                );
                return;
            } catch (GcpApiException e) {
                lastEx = e;
                if ((e.getHttpStatus() == 409 || e.getHttpStatus() == 404 || e.isRetryableHttpError()) && attempt < maxAttempts) {
                    sleepQuietly(2_000L * attempt);
                    continue;
                }
                throw e;
            }
        }
        if (lastEx != null) {
            throw lastEx;
        }
    }

    public String createServiceAccountKeyJson(String accessToken, String projectId, String saEmail) {
        return createServiceAccountKey(accessToken, projectId, saEmail).getPrivateKeyJson();
    }

    /**
     * 创建 SA 密钥并同时返回密钥资源名，便于后续轮换与吊销。
     */
    public ServiceAccountKeyInfo createServiceAccountKey(String accessToken, String projectId, String saEmail) {
        JSONObject body = new JSONObject();
        body.put("privateKeyType", "TYPE_GOOGLE_CREDENTIALS_FILE");
        body.put("keyAlgorithm", "KEY_ALG_RSA_2048");
        JSONObject resp = sendJsonWithRetry(
                "POST",
                "https://iam.googleapis.com/v1/projects/" + projectId + "/serviceAccounts/" + saEmail + "/keys",
                accessToken,
                body,
                3,
                2_000L
        );
        String privateKeyData = resp.getString("privateKeyData");
        if (StringUtils.isEmpty(privateKeyData)) {
            throw new GcpApiException(500, "EMPTY_KEY_DATA", "GCP 未返回 privateKeyData");
        }
        ServiceAccountKeyInfo info = new ServiceAccountKeyInfo();
        String keyName = StringUtils.defaultString(resp.getString("name"), "");
        info.setName(keyName);
        info.setKeyId(extractKeyId(keyName));
        info.setKeyAlgorithm(StringUtils.defaultString(resp.getString("keyAlgorithm"), "KEY_ALG_RSA_2048"));
        info.setKeyOrigin(StringUtils.defaultString(resp.getString("keyOrigin"), "GOOGLE_PROVIDED"));
        info.setValidAfterTime(StringUtils.defaultString(resp.getString("validAfterTime"), ""));
        info.setValidBeforeTime(StringUtils.defaultString(resp.getString("validBeforeTime"), ""));
        info.setUserManaged(true);
        info.setPrivateKeyJson(new String(Base64.getDecoder().decode(privateKeyData), StandardCharsets.UTF_8));
        return info;
    }

    /**
     * 列出服务账号下的用户自管密钥（用于密钥治理体检）。
     */
    public List<ServiceAccountKeyInfo> listServiceAccountKeys(String accessToken, String projectId, String saEmail) {
        List<ServiceAccountKeyInfo> result = new ArrayList<>();
        String url = "https://iam.googleapis.com/v1/projects/" + projectId + "/serviceAccounts/" + saEmail
                + "/keys?keyTypes=USER_MANAGED";
        JSONObject resp = sendJsonWithRetry("GET", url, accessToken, null, 2, 1_500L);
        JSONArray keys = resp.getJSONArray("keys");
        if (keys == null) {
            return result;
        }
        for (int i = 0; i < keys.size(); i++) {
            JSONObject item = keys.getJSONObject(i);
            if (item == null) {
                continue;
            }
            ServiceAccountKeyInfo info = new ServiceAccountKeyInfo();
            String keyName = StringUtils.defaultString(item.getString("name"), "");
            info.setName(keyName);
            info.setKeyId(extractKeyId(keyName));
            info.setKeyAlgorithm(StringUtils.defaultString(item.getString("keyAlgorithm"), ""));
            info.setKeyOrigin(StringUtils.defaultString(item.getString("keyOrigin"), ""));
            info.setValidAfterTime(StringUtils.defaultString(item.getString("validAfterTime"), ""));
            info.setValidBeforeTime(StringUtils.defaultString(item.getString("validBeforeTime"), ""));
            info.setUserManaged(true);
            result.add(info);
        }
        return result;
    }

    /**
     * 吊销（删除）指定的用户自管密钥。文档 06 章"密钥治理"要求可回收异常/过期密钥。
     */
    public void deleteServiceAccountKey(String accessToken, String projectId, String saEmail, String keyId) {
        if (StringUtils.isEmpty(keyId)) {
            throw new GcpApiException(400, "INVALID_ARGUMENT", "密钥ID不能为空");
        }
        String url = "https://iam.googleapis.com/v1/projects/" + projectId + "/serviceAccounts/" + saEmail
                + "/keys/" + keyId;
        sendJsonWithRetry("DELETE", url, accessToken, null, 2, 1_500L);
    }

    private String extractKeyId(String keyName) {
        if (StringUtils.isEmpty(keyName)) {
            return "";
        }
        int idx = keyName.lastIndexOf('/');
        return idx >= 0 ? keyName.substring(idx + 1) : keyName;
    }

    /**
     * 验收前置校验（文档 05 章步骤 1-2）：
     * 确认项目已关联预期结算账号、Vertex API 已启用，并判定端点地区是否具备数据驻留保证。
     */
    public VerifyPrecheck precheckVerify(String accessToken, String projectId, String location, String expectedBillingName) {
        VerifyPrecheck result = new VerifyPrecheck();
        List<String> problems = new ArrayList<>();

        // 1. 结算账号
        try {
            JSONObject billingInfo = sendJsonWithRetry(
                    "GET",
                    "https://cloudbilling.googleapis.com/v1/projects/" + projectId + "/billingInfo",
                    accessToken,
                    null,
                    2,
                    1_500L
            );
            String actualBilling = StringUtils.defaultString(billingInfo.getString("billingAccountName"), "");
            result.setBillingAccountName(actualBilling);
            boolean linked = StringUtils.isNotEmpty(actualBilling);
            result.setBillingLinked(linked);
            if (!linked) {
                problems.add("项目未关联结算账号");
            } else if (StringUtils.isNotEmpty(expectedBillingName) && !expectedBillingName.equals(actualBilling)) {
                problems.add("项目结算账号为 " + actualBilling + "，与本批次记录 " + expectedBillingName + " 不一致");
            }
        } catch (GcpApiException e) {
            result.setBillingLinked(false);
            problems.add("读取项目结算信息失败(" + e.getHttpStatus() + ")：" + e.getMessage());
        }

        // 2. Vertex API 启用状态
        try {
            JSONObject service = sendJsonWithRetry(
                    "GET",
                    "https://serviceusage.googleapis.com/v1/projects/" + projectId
                            + "/services/aiplatform.googleapis.com",
                    accessToken,
                    null,
                    2,
                    1_500L
            );
            String state = StringUtils.defaultString(service.getString("state"), "");
            result.setEnabledServiceName(state);
            boolean enabled = "ENABLED".equals(state);
            result.setVertexApiEnabled(enabled);
            if (!enabled) {
                problems.add("aiplatform.googleapis.com 当前状态为 " + StringUtils.defaultIfEmpty(state, "UNKNOWN") + "，尚未启用");
            }
        } catch (GcpApiException e) {
            result.setVertexApiEnabled(false);
            problems.add("查询 aiplatform.googleapis.com 启用状态失败(" + e.getHttpStatus() + ")：" + e.getMessage());
        }

        // 3. 数据驻留
        String loc = StringUtils.defaultIfEmpty(location, LOCATION_GLOBAL);
        boolean residency = !LOCATION_GLOBAL.equalsIgnoreCase(loc);
        result.setResidencyGuaranteed(residency);

        result.setPassed(problems.isEmpty());
        StringBuilder msg = new StringBuilder();
        if (problems.isEmpty()) {
            msg.append("前置校验通过：结算账号 ").append(StringUtils.defaultIfEmpty(result.getBillingAccountName(), "-"))
                    .append("，Vertex API 已启用");
        } else {
            msg.append(String.join("；", problems));
        }
        if (!residency) {
            msg.append("。注意：global 端点不提供数据驻留保证，如有驻留要求请改用区域端点");
        }
        result.setMessage(msg.toString());
        return result;
    }

    /**
     * 校验端点地区是否在支持列表内，返回规范化后的地区名。
     */
    public String normalizeLocation(String location) {
        String loc = StringUtils.trimToEmpty(location);
        if (StringUtils.isEmpty(loc)) {
            return LOCATION_GLOBAL;
        }
        if (LOCATION_GLOBAL.equalsIgnoreCase(loc)) {
            return LOCATION_GLOBAL;
        }
        if (RESIDENCY_LOCATIONS.contains(loc)) {
            return loc;
        }
        throw new GcpApiException(400, "INVALID_ARGUMENT",
                "不支持的端点地区: " + loc + "。可选 global 或 " + String.join("/", RESIDENCY_LOCATIONS));
    }

    /**
     * 读取结算账号下的预算配置（文档 04 章步骤 2：Budgets & alerts）。
     */
    public List<BudgetInfo> listBudgets(String accessToken, String billingAccountName, String quotaProjectId) {
        List<BudgetInfo> result = new ArrayList<>();
        String url = "https://billingbudgets.googleapis.com/v1/" + billingAccountName + "/budgets?pageSize=100";
        String pageToken = null;
        do {
            String requestUrl = StringUtils.isNotEmpty(pageToken) ? url + "&pageToken=" + urlEncode(pageToken) : url;
            JSONObject resp = sendJsonWithQuotaProject("GET", requestUrl, accessToken, quotaProjectId, null);
            JSONArray budgets = resp.getJSONArray("budgets");
            if (budgets != null) {
                for (int i = 0; i < budgets.size(); i++) {
                    JSONObject item = budgets.getJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    BudgetInfo info = new BudgetInfo();
                    info.setExists(true);
                    info.setName(StringUtils.defaultString(item.getString("name"), ""));
                    info.setDisplayName(StringUtils.defaultString(item.getString("displayName"), ""));
                    JSONObject amount = item.getJSONObject("amount");
                    if (amount != null && amount.getJSONObject("specifiedAmount") != null) {
                        JSONObject specified = amount.getJSONObject("specifiedAmount");
                        info.setAmountUnits(StringUtils.defaultString(specified.getString("units"), "0"));
                        info.setCurrencyCode(StringUtils.defaultString(specified.getString("currencyCode"), ""));
                    }
                    JSONObject filter = item.getJSONObject("budgetFilter");
                    info.setBudgetFilter(filter != null ? filter.toJSONString() : "");
                    JSONArray rules = item.getJSONArray("thresholdRules");
                    info.setThresholdRules(rules != null ? rules.toJSONString() : "");
                    result.add(info);
                }
            }
            pageToken = resp.getString("nextPageToken");
        } while (StringUtils.isNotEmpty(pageToken));
        return result;
    }

    /**
     * 创建或更新项目级预算与阈值告警（50%/90%/100%）。
     */
    public BudgetInfo upsertProjectBudget(String accessToken, String billingAccountName, String projectNumber,
                                          String displayName, String amountUnits, String currencyCode,
                                          List<Integer> percentThresholds, String quotaProjectId) {
        if (StringUtils.isEmpty(billingAccountName)) {
            throw new GcpApiException(400, "INVALID_ARGUMENT", "结算账号资源名不能为空");
        }
        if (StringUtils.isEmpty(projectNumber)) {
            throw new GcpApiException(400, "INVALID_ARGUMENT", "项目编号不能为空，无法绑定预算范围");
        }
        JSONObject amount = new JSONObject();
        JSONObject specified = new JSONObject();
        specified.put("currencyCode", StringUtils.defaultIfEmpty(currencyCode, "USD"));
        specified.put("units", StringUtils.defaultIfEmpty(amountUnits, "0"));
        amount.put("specifiedAmount", specified);

        JSONObject filter = new JSONObject();
        JSONArray projects = new JSONArray();
        projects.add("projects/" + projectNumber);
        filter.put("projects", projects);

        JSONArray rules = new JSONArray();
        for (Integer pct : percentThresholds) {
            JSONObject threshold = new JSONObject();
            threshold.put("thresholdPercent", pct / 100.0);
            threshold.put("spendBasis", "CURRENT_SPEND");
            rules.add(threshold);
        }

        JSONObject body = new JSONObject();
        body.put("displayName", StringUtils.defaultIfEmpty(displayName, "gcp-" + projectNumber + "-budget"));
        body.put("budgetFilter", filter);
        body.put("amount", amount);
        body.put("thresholdRules", rules);

        JSONObject resp = sendJsonWithQuotaProject(
                "POST",
                "https://billingbudgets.googleapis.com/v1/" + billingAccountName + "/budgets",
                accessToken,
                quotaProjectId,
                body
        );
        BudgetInfo info = new BudgetInfo();
        info.setExists(true);
        info.setName(StringUtils.defaultString(resp.getString("name"), ""));
        info.setDisplayName(StringUtils.defaultString(resp.getString("displayName"), ""));
        info.setAmountUnits(amountUnits);
        info.setCurrencyCode(specified.getString("currencyCode"));
        info.setBudgetFilter(filter.toJSONString());
        info.setThresholdRules(rules.toJSONString());
        return info;
    }

    public String verifyVertexGemini(String childSaJson, String projectId, String location, String model) {
        String loc = StringUtils.defaultIfEmpty(location, "global");
        String targetModel = StringUtils.defaultIfEmpty(model, "gemini-3.8-flash");
        String host = "global".equalsIgnoreCase(loc)
                ? "https://aiplatform.googleapis.com"
                : "https://" + loc + "-aiplatform.googleapis.com";
        String url = host + "/v1/projects/" + projectId + "/locations/" + loc
                + "/publishers/google/models/" + targetModel + ":generateContent";

        JSONObject textPart = new JSONObject();
        textPart.put("text", "Reply with exactly OK");
        JSONArray parts = new JSONArray();
        parts.add(textPart);
        JSONObject content = new JSONObject();
        content.put("role", "user");
        content.put("parts", parts);
        JSONArray contents = new JSONArray();
        contents.add(content);
        JSONObject genConfig = new JSONObject();
        genConfig.put("maxOutputTokens", 16);
        JSONObject body = new JSONObject();
        body.put("contents", contents);
        body.put("generationConfig", genConfig);

        int maxAttempts = 4;
        GcpApiException lastEx = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String token = getAccessToken(childSaJson);
                JSONObject resp = sendJson("POST", url, token, body);
                String replyText = extractCandidateText(resp);
                return StringUtils.isEmpty(replyText) ? "200 OK" : "200 OK (" + replyText.trim() + ")";
            } catch (GcpApiException e) {
                lastEx = e;
                // Newly granted IAM roles can take 5-20s to propagate globally.
                if ((e.getHttpStatus() == 401 || e.getHttpStatus() == 403 || e.isRetryableHttpError()) && attempt < maxAttempts) {
                    sleepQuietly(4_000L * attempt);
                    continue;
                }
                throw e;
            }
        }
        throw lastEx != null ? lastEx : new GcpApiException(500, "VERIFY_ERROR", "Vertex 验收失败");
    }

    private String extractCandidateText(JSONObject resp) {
        if (resp == null) {
            return "";
        }
        JSONArray candidates = resp.getJSONArray("candidates");
        if (candidates == null || candidates.isEmpty()) {
            return "";
        }
        JSONObject first = candidates.getJSONObject(0);
        if (first == null || first.getJSONObject("content") == null) {
            return "";
        }
        JSONArray parts = first.getJSONObject("content").getJSONArray("parts");
        if (parts == null || parts.isEmpty()) {
            return "";
        }
        JSONObject part0 = parts.getJSONObject(0);
        return part0 != null ? StringUtils.defaultString(part0.getString("text"), "") : "";
    }

    private JSONObject pollOperation(String opUrl, String accessToken, long timeoutMs, long intervalMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            JSONObject op = sendJsonWithRetry("GET", opUrl, accessToken, null, 2, 1_500L);
            if (Boolean.TRUE.equals(op.getBoolean("done"))) {
                JSONObject error = op.getJSONObject("error");
                if (error != null) {
                    int code = error.getIntValue("code", 500);
                    String status = StringUtils.defaultString(error.getString("status"), "OPERATION_ERROR");
                    String msg = StringUtils.defaultString(error.getString("message"), error.toJSONString());
                    throw new GcpApiException(code, status, msg);
                }
                return op;
            }
            sleepQuietly(intervalMs);
        }
        throw new GcpApiException(504, "OPERATION_TIMEOUT", "等待 GCP 异步操作超时: " + opUrl);
    }

    private JSONObject sendJsonWithRetry(String method, String url, String accessToken, JSONObject body, int maxAttempts, long baseBackoffMs) {
        GcpApiException lastEx = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return sendJson(method, url, accessToken, body);
            } catch (GcpApiException e) {
                lastEx = e;
                boolean transientNotFound = (e.getHttpStatus() == 404 && attempt < maxAttempts);
                if ((e.isRetryableHttpError() || transientNotFound) && attempt < maxAttempts) {
                    sleepQuietly(baseBackoffMs * attempt);
                    continue;
                }
                throw e;
            }
        }
        throw lastEx;
    }

    private JSONObject sendJson(String method, String url, String accessToken, JSONObject body) {
        return sendJsonWithQuotaProject(method, url, accessToken, null, body);
    }

    private JSONObject sendJsonWithQuotaProject(String method, String url, String accessToken, String quotaProjectId, JSONObject body) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(45))
                .header("Accept", "application/json");
        if (StringUtils.isNotEmpty(accessToken)) {
            builder.header("Authorization", "Bearer " + accessToken);
        }
        if (StringUtils.isNotEmpty(quotaProjectId)) {
            builder.header("x-goog-user-project", quotaProjectId);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json; charset=UTF-8");
        }
        String payload = body == null ? "" : body.toJSONString();
        switch (method) {
            case "GET":
                builder.GET();
                break;
            case "POST":
                builder.POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8));
                break;
            case "PUT":
                builder.PUT(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8));
                break;
            case "PATCH":
                builder.method("PATCH", HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8));
                break;
            case "DELETE":
                builder.DELETE();
                break;
            default:
                throw new IllegalArgumentException("Unsupported HTTP method: " + method);
        }
        return executeJson(builder.build(), accessToken);
    }

    private JSONObject executeJson(HttpRequest request, String unusedToken) {
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            String respBody = StringUtils.defaultString(response.body(), "");
            if (status >= 200 && status < 300) {
                if (StringUtils.isEmpty(respBody)) {
                    return new JSONObject();
                }
                return JSON.parseObject(respBody);
            }
            String gcpStatus = "";
            String message = respBody;
            try {
                JSONObject errRoot = JSON.parseObject(respBody);
                if (errRoot != null && errRoot.getJSONObject("error") != null) {
                    JSONObject err = errRoot.getJSONObject("error");
                    gcpStatus = StringUtils.defaultString(err.getString("status"), "");
                    message = StringUtils.defaultString(err.getString("message"), respBody);
                } else if (errRoot != null && StringUtils.isNotEmpty(errRoot.getString("error_description"))) {
                    gcpStatus = StringUtils.defaultString(errRoot.getString("error"), "");
                    message = errRoot.getString("error_description");
                }
            } catch (Exception ignored) {
                // Keep raw response body if not JSON.
            }
            throw new GcpApiException(status, gcpStatus, message);
        } catch (GcpApiException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GcpApiException("请求被中断: " + request.uri(), e);
        } catch (Exception e) {
            throw new GcpApiException("调用 GCP 接口失败: " + e.getMessage(), e);
        }
    }

    private String buildSignedJwt(ServiceAccountMeta meta, long nowEpochSec) {
        try {
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("alg", "RS256");
            header.put("typ", "JWT");

            Map<String, Object> claims = new LinkedHashMap<>();
            claims.put("iss", meta.getClientEmail());
            claims.put("scope", CLOUD_PLATFORM_SCOPE);
            claims.put("aud", meta.getTokenUri());
            claims.put("iat", nowEpochSec);
            claims.put("exp", nowEpochSec + 3600L);

            Base64.Encoder urlEncoder = Base64.getUrlEncoder().withoutPadding();
            String encodedHeader = urlEncoder.encodeToString(JSON.toJSONString(header).getBytes(StandardCharsets.UTF_8));
            String encodedClaims = urlEncoder.encodeToString(JSON.toJSONString(claims).getBytes(StandardCharsets.UTF_8));
            String signingInput = encodedHeader + "." + encodedClaims;

            PrivateKey privateKey = parsePkcs8PrivateKey(meta.getPrivateKey());
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(signingInput.getBytes(StandardCharsets.UTF_8));
            String encodedSig = urlEncoder.encodeToString(signature.sign());
            return signingInput + "." + encodedSig;
        } catch (GcpApiException e) {
            throw e;
        } catch (Exception e) {
            throw new GcpApiException(400, "INVALID_KEY", "解析或签名服务账号私钥失败: " + e.getMessage());
        }
    }

    private PrivateKey parsePkcs8PrivateKey(String pem) throws Exception {
        String normalized = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] keyBytes = Base64.getDecoder().decode(normalized);
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        return KeyFactory.getInstance("RSA").generatePrivate(spec);
    }

    private String urlEncode(String val) {
        return URLEncoder.encode(val, StandardCharsets.UTF_8);
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GcpApiException("操作等待被中断", e);
        }
    }
}
