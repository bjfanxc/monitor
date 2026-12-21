package com.xinrun.system.service.impl;

import com.alibaba.fastjson2.JSONObject;
import com.xinrun.common.exception.ServiceException;
import com.xinrun.common.utils.StringUtils;
import com.xinrun.system.domain.GcpBillingAccount;
import com.xinrun.system.domain.GcpSubject;
import com.xinrun.system.mapper.GcpBillingAccountMapper;
import com.xinrun.system.mapper.GcpSubjectMapper;
import com.xinrun.system.service.IGcpSubjectService;
import com.xinrun.system.service.gcp.GcpApiException;
import com.xinrun.system.service.gcp.GcpCryptoService;
import com.xinrun.system.service.gcp.GcpRestClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class GcpSubjectServiceImpl implements IGcpSubjectService {
    /**
     * 结算方式：自助扣款 / 月结发票 / 合同或合作伙伴（文档 03 章）。
     */
    public static final String SELF_SETTLEMENT = "SELF";
    public static final String MONTHLY_SETTLEMENT = "MONTHLY";
    public static final String CONTRACT_SETTLEMENT = "CONTRACT";
    @Autowired
    private GcpSubjectMapper subjectMapper;

    @Autowired
    private GcpBillingAccountMapper billingAccountMapper;

    @Autowired
    private GcpCryptoService cryptoService;

    @Autowired
    private GcpRestClient gcpRestClient;

    @Override
    public GcpSubject selectGcpSubjectById(Long id) {
        return subjectMapper.selectGcpSubjectById(id);
    }

    @Override
    public List<GcpSubject> selectGcpSubjectList(GcpSubject gcpSubject) {
        return subjectMapper.selectGcpSubjectList(gcpSubject);
    }

    @Override
    public List<GcpSubject> selectEnabledGcpSubjectOptions() {
        return subjectMapper.selectEnabledGcpSubjectOptions();
    }

    @Override
    @Transactional
    public int insertGcpSubject(GcpSubject gcpSubject) {
        if (StringUtils.isEmpty(gcpSubject.getMasterSaJson())) {
            throw new ServiceException("请上传或粘贴母体 Service Account JSON");
        }
        normalizeSubjectHierarchy(gcpSubject);
        GcpRestClient.ServiceAccountMeta meta = parseAndValidateSaJson(gcpSubject.getMasterSaJson());
        gcpSubject.setMasterSaEmail(meta.getClientEmail());
        gcpSubject.setMasterProjectId(meta.getProjectId());
        gcpSubject.setMasterSaJsonEnc(cryptoService.encrypt(gcpSubject.getMasterSaJson().trim()));
        if (StringUtils.isEmpty(gcpSubject.getOrgPolicyStatus())) {
            gcpSubject.setOrgPolicyStatus("UNKNOWN");
        }
        if (StringUtils.isEmpty(gcpSubject.getStatus())) {
            gcpSubject.setStatus("0");
        }
        return subjectMapper.insertGcpSubject(gcpSubject);
    }

    @Override
    @Transactional
    public int updateGcpSubject(GcpSubject gcpSubject) {
        if (gcpSubject.getId() == null) {
            throw new ServiceException("主体ID不能为空");
        }
        GcpSubject existing = subjectMapper.selectGcpSubjectById(gcpSubject.getId());
        if (existing == null) {
            throw new ServiceException("主体不存在");
        }
        normalizeSubjectHierarchy(gcpSubject);
        if (StringUtils.isNotEmpty(gcpSubject.getMasterSaJson())) {
            GcpRestClient.ServiceAccountMeta meta = parseAndValidateSaJson(gcpSubject.getMasterSaJson());
            gcpSubject.setMasterSaEmail(meta.getClientEmail());
            gcpSubject.setMasterProjectId(meta.getProjectId());
            gcpSubject.setMasterSaJsonEnc(cryptoService.encrypt(gcpSubject.getMasterSaJson().trim()));
        }
        return subjectMapper.updateGcpSubject(gcpSubject);
    }

    @Override
    @Transactional
    public int deleteGcpSubjectByIds(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return 0;
        }
        billingAccountMapper.deleteBySubjectIds(ids);
        return subjectMapper.deleteGcpSubjectByIds(ids);
    }

    @Override
    @Transactional
    public GcpBillingAccount createManualBillingAccount(GcpBillingAccount account, String operator) {
        if (account.getSubjectId() == null) {
            throw new ServiceException("请指定所属主体");
        }
        GcpSubject subject = subjectMapper.selectGcpSubjectById(account.getSubjectId());
        if (subject == null) {
            throw new ServiceException("主体不存在");
        }
        String billingId = StringUtils.trimToEmpty(account.getBillingAccountId());
        if (StringUtils.isEmpty(billingId)) {
            throw new ServiceException("结算账号 ID 不能为空");
        }
        String resourceName = billingId.startsWith("billingAccounts/") ? billingId : "billingAccounts/" + billingId;
        if (billingAccountMapper.selectBySubjectAndName(account.getSubjectId(), resourceName) != null) {
            throw new ServiceException("该主体下已存在结算账号 " + resourceName);
        }
        GcpBillingAccount created = new GcpBillingAccount();
        created.setSubjectId(account.getSubjectId());
        created.setBillingAccountName(resourceName);
        created.setBillingAccountId(resourceName.substring("billingAccounts/".length()));
        created.setDisplayName(StringUtils.defaultIfEmpty(StringUtils.trimToEmpty(account.getDisplayName()),
                created.getBillingAccountId()));
        created.setCurrencyCode(StringUtils.defaultIfEmpty(StringUtils.trimToEmpty(account.getCurrencyCode()), "USD"));
        created.setIsOpen(account.getIsOpen() == null ? 1 : account.getIsOpen());
        created.setLinkedCount(0);
        created.setMaxProjectLimit(account.getMaxProjectLimit() == null ? 0 : account.getMaxProjectLimit());
        created.setPriority(account.getPriority() == null ? 10 : account.getPriority());
        created.setStatus(StringUtils.defaultIfEmpty(account.getStatus(), "0"));
        created.setSettlementType(normalizeSettlementType(account.getSettlementType()));
        created.setSettlementCountry(StringUtils.trimToEmpty(account.getSettlementCountry()));
        created.setPaymentProfileStatus(StringUtils.defaultIfEmpty(
                StringUtils.trimToEmpty(account.getPaymentProfileStatus()), "UNVERIFIED"));
        created.setMonthlyEligible(account.getMonthlyEligible() == null ? 0 : account.getMonthlyEligible());
        created.setManualEntry(1);
        created.setMasterBilling(account.getMasterBilling() == null ? 0 : account.getMasterBilling());
        created.setAcceptNote(StringUtils.substring(account.getAcceptNote(), 0, 500));
        created.setRemark(account.getRemark());
        created.setCreateBy(operator);
        billingAccountMapper.insertGcpBillingAccount(created);
        return billingAccountMapper.selectGcpBillingAccountById(created.getId());
    }

    @Override
    @Transactional
    public int deleteBillingAccountByIds(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return 0;
        }
        for (Long id : ids) {
            GcpBillingAccount acc = billingAccountMapper.selectGcpBillingAccountById(id);
            if (acc == null) {
                continue;
            }
            if (acc.getLinkedCount() != null && acc.getLinkedCount() > 0) {
                throw new ServiceException("结算账号 " + acc.getBillingAccountId()
                        + " 已被 " + acc.getLinkedCount() + " 个项目绑定，请先停用而不是删除");
            }
        }
        return billingAccountMapper.deleteByIds(ids);
    }

    @Override
    public Map<String, Object> checkSubjectConnectivity(Long subjectId, String operator) {
        GcpSubject subject = requireSubjectWithJson(subjectId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("subjectId", subjectId);
        result.put("subjectName", subject.getSubjectName());

        String token;
        try {
            token = gcpRestClient.getAccessToken(cryptoService.decrypt(subject.getMasterSaJsonEnc()));
        } catch (GcpApiException e) {
            throw new ServiceException("母体 SA 鉴权失败: " + e.getMessage());
        }
        result.put("tokenOk", true);

        // 组织校验（文档 02 章步骤 3）
        String orgId = StringUtils.trimToEmpty(subject.getOrgId());
        if (StringUtils.isNotEmpty(orgId)) {
            try {
                JSONObject org = gcpRestClient.getOrganization(token, orgId);
                result.put("orgOk", true);
                result.put("orgDisplayName", org.getString("displayName"));
                result.put("orgState", org.getString("state"));
            } catch (GcpApiException e) {
                result.put("orgOk", false);
                result.put("orgError", "读取组织失败(" + e.getHttpStatus() + ")：" + e.getMessage());
            }
        } else {
            result.put("orgOk", false);
            result.put("orgError", "未配置 Organization ID");
        }

        // Folder 校验
        String folderId = StringUtils.trimToEmpty(subject.getFolderId());
        if (StringUtils.isNotEmpty(folderId)) {
            try {
                JSONObject folder = gcpRestClient.getFolder(token, folderId);
                result.put("folderOk", true);
                result.put("folderDisplayName", folder.getString("displayName"));
                result.put("folderState", folder.getString("state"));
            } catch (GcpApiException e) {
                result.put("folderOk", false);
                result.put("folderError", "读取文件夹失败(" + e.getHttpStatus() + ")：" + e.getMessage());
            }
        }

        // 项目清单盘点（文档 01 章"登记项目 ID、归属、计费账号"）
        String parent = StringUtils.trimToEmpty(subject.getParentResource());
        if (StringUtils.isNotEmpty(parent)) {
            try {
                List<JSONObject> projects = gcpRestClient.listProjectsUnder(token, parent);
                List<Map<String, Object>> brief = new ArrayList<>();
                for (JSONObject p : projects) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("projectId", p.getString("projectId"));
                    row.put("displayName", p.getString("displayName"));
                    row.put("state", p.getString("state"));
                    row.put("parent", p.getString("parent"));
                    brief.add(row);
                }
                result.put("projectCount", brief.size());
                result.put("projects", brief);
            } catch (GcpApiException e) {
                result.put("projectError", "列举项目失败(" + e.getHttpStatus() + ")：" + e.getMessage());
            }
        }

        // 回写最后体检时间
        GcpSubject update = new GcpSubject();
        update.setId(subjectId);
        update.setLastCheckTime(new Date());
        update.setUpdateBy(operator);
        subjectMapper.updateGcpSubject(update);

        boolean orgOk = Boolean.TRUE.equals(result.get("orgOk"));
        result.put("passed", orgOk);
        result.put("message", orgOk
                ? "连通性自检通过，组织 " + StringUtils.defaultIfEmpty(String.valueOf(result.get("orgDisplayName")), orgId) + " 可达"
                : "连通性自检未通过：" + StringUtils.defaultIfEmpty(String.valueOf(result.get("orgError")), "请检查组织配置"));
        return result;
    }

    @Override
    public Map<String, Object> acceptBillingAccount(Long billingAccountId, String operator) {
        GcpBillingAccount acc = billingAccountMapper.selectGcpBillingAccountById(billingAccountId);
        if (acc == null) {
            throw new ServiceException("结算单不存在");
        }
        GcpSubject subject = requireSubjectWithJson(acc.getSubjectId());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("billingAccountId", acc.getBillingAccountId());
        result.put("billingAccountName", acc.getBillingAccountName());
        result.put("displayName", acc.getDisplayName());
        result.put("settlementType", acc.getSettlementType());
        result.put("settlementCountry", acc.getSettlementCountry());
        result.put("currencyCode", acc.getCurrencyCode());
        result.put("monthlyEligible", acc.getMonthlyEligible());
        result.put("paymentProfileStatus", acc.getPaymentProfileStatus());

        List<String> notes = new ArrayList<>();
        if (Integer.valueOf(1).equals(acc.getManualEntry())) {
            notes.add("该结算单为手动录入，无法通过 API 核对状态");
            result.put("verified", false);
            result.put("message", String.join("；", notes));
            return result;
        }
        try {
            String token = gcpRestClient.getAccessToken(cryptoService.decrypt(subject.getMasterSaJsonEnc()));
            GcpRestClient.BillingAccountInfo remote = gcpRestClient.getBillingAccount(token, acc.getBillingAccountName());
            result.put("remoteOpen", remote.isOpen());
            result.put("remoteDisplayName", remote.getDisplayName());
            result.put("masterBillingAccount", remote.isMasterBilling());
            if (!remote.isOpen()) {
                notes.add("结算账号在 GCP 侧已关闭，无法继续绑定项目");
            }
            if (StringUtils.isNotEmpty(acc.getCurrencyCode())
                    && StringUtils.isNotEmpty(remote.getCurrencyCode())
                    && !acc.getCurrencyCode().equals(remote.getCurrencyCode())) {
                notes.add("本地币种 " + acc.getCurrencyCode() + " 与 GCP 侧 " + remote.getCurrencyCode() + " 不一致");
            }
            if (MONTHLY_SETTLEMENT.equals(acc.getSettlementType())) {
                notes.add("月结资格需由 Google 确认：公司注册满一年、预计年支出≥USD 40,000、所在国家支持月结");
            }
            if (CONTRACT_SETTLEMENT.equals(acc.getSettlementType())) {
                notes.add("合同/合作伙伴结算需确认开票主体、付款条款、数据处理条款与支持入口");
            }
            boolean verified = remote.isOpen() && notes.stream().noneMatch(n -> n.contains("不一致") || n.contains("已关闭"));
            result.put("verified", verified);
            result.put("message", notes.isEmpty() ? "结算账号验收通过：状态开启、币种一致" : String.join("；", notes));
        } catch (GcpApiException e) {
            result.put("verified", false);
            result.put("message", "读取结算账号失败(" + e.getHttpStatus() + ")：" + e.getMessage());
        }
        return result;
    }

    private String normalizeSettlementType(String type) {
        String t = StringUtils.trimToEmpty(type).toUpperCase(Locale.ROOT);
        if (StringUtils.isEmpty(t)) {
            return SELF_SETTLEMENT;
        }
        if (!SELF_SETTLEMENT.equals(t) && !MONTHLY_SETTLEMENT.equals(t) && !CONTRACT_SETTLEMENT.equals(t)) {
            throw new ServiceException("结算方式仅支持 " + SELF_SETTLEMENT + " / " + MONTHLY_SETTLEMENT + " / " + CONTRACT_SETTLEMENT);
        }
        return t;
    }

    @Override
    public List<GcpBillingAccount> selectBillingAccountList(GcpBillingAccount query) {
        return billingAccountMapper.selectGcpBillingAccountList(query);
    }

    @Override
    @Transactional
    public List<GcpBillingAccount> syncBillingAccounts(Long subjectId, String operator) {
        GcpSubject subject = requireSubjectWithJson(subjectId);
        String saJson = cryptoService.decrypt(subject.getMasterSaJsonEnc());
        try {
            String token = gcpRestClient.getAccessToken(saJson);
            List<GcpRestClient.BillingAccountInfo> remoteList = gcpRestClient.listBillingAccounts(token);
            for (GcpRestClient.BillingAccountInfo remote : remoteList) {
                GcpBillingAccount existing = billingAccountMapper.selectBySubjectAndName(subjectId, remote.getName());
                if (existing == null) {
                    GcpBillingAccount created = new GcpBillingAccount();
                    created.setSubjectId(subjectId);
                    created.setBillingAccountName(remote.getName());
                    created.setBillingAccountId(remote.getBillingAccountId());
                    created.setDisplayName(remote.getDisplayName());
                    created.setCurrencyCode(remote.getCurrencyCode());
                    created.setIsOpen(remote.isOpen() ? 1 : 0);
                    created.setLinkedCount(0);
                    created.setMaxProjectLimit(0);
                    created.setPriority(10);
                    created.setStatus("0");
                    created.setCreateBy(operator);
                    billingAccountMapper.insertGcpBillingAccount(created);
                } else {
                    existing.setDisplayName(remote.getDisplayName());
                    existing.setCurrencyCode(remote.getCurrencyCode());
                    existing.setIsOpen(remote.isOpen() ? 1 : 0);
                    existing.setUpdateBy(operator);
                    billingAccountMapper.updateGcpBillingAccount(existing);
                }
            }
            GcpBillingAccount query = new GcpBillingAccount();
            query.setSubjectId(subjectId);
            return billingAccountMapper.selectGcpBillingAccountList(query);
        } catch (GcpApiException e) {
            throw new ServiceException("同步结算单失败: " + e.getMessage());
        }
    }

    @Override
    public int updateBillingAccountConfig(GcpBillingAccount account) {
        if (account.getId() == null) {
            throw new ServiceException("结算单ID不能为空");
        }
        return billingAccountMapper.updateGcpBillingAccount(account);
    }

    @Override
    public GcpSubject checkOrgPolicy(Long subjectId, String operator) {
        GcpSubject subject = requireSubjectWithJson(subjectId);
        String saJson = cryptoService.decrypt(subject.getMasterSaJsonEnc());
        String token;
        try {
            token = gcpRestClient.getAccessToken(saJson);
        } catch (GcpApiException e) {
            throw new ServiceException("母体 SA 鉴权失败: " + e.getMessage());
        }
        GcpRestClient.PolicyCheckResult result = gcpRestClient.checkKeyCreationPolicy(
                token,
                subject.getMasterProjectId(),
                subject.getParentResource()
        );
        updateSubjectPolicyState(subject, result, operator);
        return subjectMapper.selectGcpSubjectById(subjectId);
    }

    @Override
    public GcpSubject exemptOrgPolicy(Long subjectId, String operator) {
        GcpSubject subject = requireSubjectWithJson(subjectId);
        String saJson = cryptoService.decrypt(subject.getMasterSaJsonEnc());
        String token;
        try {
            token = gcpRestClient.getAccessToken(saJson);
        } catch (GcpApiException e) {
            throw new ServiceException("母体 SA 鉴权失败: " + e.getMessage());
        }
        GcpRestClient.PolicyCheckResult result = gcpRestClient.exemptKeyCreationPolicy(
                token,
                subject.getMasterProjectId(),
                subject.getParentResource()
        );
        updateSubjectPolicyState(subject, result, operator);
        return subjectMapper.selectGcpSubjectById(subjectId);
    }

    private void updateSubjectPolicyState(GcpSubject subject, GcpRestClient.PolicyCheckResult result, String operator) {
        GcpSubject update = new GcpSubject();
        update.setId(subject.getId());
        update.setOrgPolicyStatus(result.getStatus());
        update.setOrgPolicyMsg(StringUtils.substring(result.getMessage(), 0, 950));
        update.setLastCheckTime(new Date());
        update.setUpdateBy(operator);
        subjectMapper.updateGcpSubject(update);
    }

    private GcpSubject requireSubjectWithJson(Long subjectId) {
        GcpSubject subject = subjectMapper.selectGcpSubjectById(subjectId);
        if (subject == null) {
            throw new ServiceException("主体不存在");
        }
        if (StringUtils.isEmpty(subject.getMasterSaJsonEnc())) {
            throw new ServiceException("该主体未配置母体 SA JSON");
        }
        return subject;
    }

    private GcpRestClient.ServiceAccountMeta parseAndValidateSaJson(String saJson) {
        try {
            return gcpRestClient.parseServiceAccountJson(saJson);
        } catch (GcpApiException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    private void normalizeSubjectHierarchy(GcpSubject subject) {
        String orgId = StringUtils.trimToEmpty(subject.getOrgId());
        if (orgId.startsWith("organizations/")) {
            orgId = orgId.substring("organizations/".length());
        }
        String folderId = StringUtils.trimToEmpty(subject.getFolderId());
        if (folderId.startsWith("folders/")) {
            folderId = folderId.substring("folders/".length());
        }
        subject.setOrgId(orgId);
        subject.setFolderId(folderId);
        if (StringUtils.isNotEmpty(folderId)) {
            subject.setParentResource("folders/" + folderId);
        } else if (StringUtils.isNotEmpty(orgId)) {
            subject.setParentResource("organizations/" + orgId);
        } else {
            subject.setParentResource("");
        }
    }
}
