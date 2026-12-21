package com.xinrun.web.controller.monitor;

import com.xinrun.common.annotation.Log;
import com.xinrun.common.core.controller.BaseController;
import com.xinrun.common.core.domain.AjaxResult;
import com.xinrun.common.core.page.TableDataInfo;
import com.xinrun.common.enums.BusinessType;
import com.xinrun.system.domain.GcpBillingAccount;
import com.xinrun.system.domain.GcpSubject;
import com.xinrun.system.service.IGcpSubjectService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/monitor/gcp/subject")
public class GcpSubjectController extends BaseController {
    @Autowired
    private IGcpSubjectService gcpSubjectService;

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:list')")
    @GetMapping("/list")
    public TableDataInfo list(GcpSubject gcpSubject) {
        startPage();
        return getDataTable(gcpSubjectService.selectGcpSubjectList(gcpSubject));
    }

    @PreAuthorize("@ss.hasAnyPermi('monitor:gcp:subject:query,monitor:gcp:task:list')")
    @GetMapping("/options")
    public AjaxResult options() {
        return success(gcpSubjectService.selectEnabledGcpSubjectOptions());
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(gcpSubjectService.selectGcpSubjectById(id));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:add')")
    @Log(title = "GCP主体管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody GcpSubject gcpSubject) {
        gcpSubject.setCreateBy(getUsername());
        return toAjax(gcpSubjectService.insertGcpSubject(gcpSubject));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:edit')")
    @Log(title = "GCP主体管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody GcpSubject gcpSubject) {
        gcpSubject.setUpdateBy(getUsername());
        return toAjax(gcpSubjectService.updateGcpSubject(gcpSubject));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:remove')")
    @Log(title = "GCP主体管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(gcpSubjectService.deleteGcpSubjectByIds(ids));
    }

    @PreAuthorize("@ss.hasAnyPermi('monitor:gcp:subject:query,monitor:gcp:task:list')")
    @GetMapping("/billing/list")
    public AjaxResult listBilling(GcpBillingAccount query) {
        return success(gcpSubjectService.selectBillingAccountList(query));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:sync')")
    @Log(title = "GCP结算单同步", businessType = BusinessType.OTHER)
    @PostMapping("/{id}/billing/sync")
    public AjaxResult syncBilling(@PathVariable Long id) {
        return success(gcpSubjectService.syncBillingAccounts(id, getUsername()));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:edit')")
    @Log(title = "GCP结算单配置", businessType = BusinessType.UPDATE)
    @PutMapping("/billing")
    public AjaxResult updateBilling(@RequestBody GcpBillingAccount account) {
        account.setUpdateBy(getUsername());
        return toAjax(gcpSubjectService.updateBillingAccountConfig(account));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:edit')")
    @Log(title = "GCP结算单手动录入", businessType = BusinessType.INSERT)
    @PostMapping("/billing")
    public AjaxResult addManualBilling(@RequestBody GcpBillingAccount account) {
        return success(gcpSubjectService.createManualBillingAccount(account, getUsername()));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:remove')")
    @Log(title = "GCP结算单删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/billing/{ids}")
    public AjaxResult removeBilling(@PathVariable Long[] ids) {
        return toAjax(gcpSubjectService.deleteBillingAccountByIds(ids));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:sync')")
    @Log(title = "GCP结算单验收核对", businessType = BusinessType.OTHER)
    @PostMapping("/billing/{id}/accept")
    public AjaxResult acceptBilling(@PathVariable Long id) {
        return success(gcpSubjectService.acceptBillingAccount(id, getUsername()));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:query')")
    @Log(title = "GCP主体连通性自检", businessType = BusinessType.OTHER)
    @PostMapping("/{id}/connectivity/check")
    public AjaxResult checkConnectivity(@PathVariable Long id) {
        return success(gcpSubjectService.checkSubjectConnectivity(id, getUsername()));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:sync')")
    @Log(title = "GCP密钥策略检测", businessType = BusinessType.OTHER)
    @PostMapping("/{id}/policy/check")
    public AjaxResult checkPolicy(@PathVariable Long id) {
        return success(gcpSubjectService.checkOrgPolicy(id, getUsername()));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:subject:sync')")
    @Log(title = "GCP密钥策略一键豁免", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/policy/exempt")
    public AjaxResult exemptPolicy(@PathVariable Long id) {
        return success(gcpSubjectService.exemptOrgPolicy(id, getUsername()));
    }
}
