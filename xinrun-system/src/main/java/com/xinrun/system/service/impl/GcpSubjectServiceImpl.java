package com.xinrun.system.service.impl;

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

import java.util.Date;
import java.util.List;

@Service
public class GcpSubjectServiceImpl implements IGcpSubjectService {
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
