package com.xinrun.web.controller.monitor;

import com.xinrun.common.annotation.Log;
import com.xinrun.common.core.controller.BaseController;
import com.xinrun.common.core.domain.AjaxResult;
import com.xinrun.common.core.page.TableDataInfo;
import com.xinrun.common.enums.BusinessType;
import com.xinrun.common.exception.ServiceException;
import com.xinrun.system.domain.GcpBatchTask;
import com.xinrun.system.domain.GcpProjectItem;
import com.xinrun.system.service.IGcpProvisionService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/monitor/gcp/task")
public class GcpProvisionController extends BaseController {
    @Autowired
    private IGcpProvisionService gcpProvisionService;

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:list')")
    @GetMapping("/list")
    public TableDataInfo list(GcpBatchTask query) {
        startPage();
        return getDataTable(gcpProvisionService.selectTaskList(query));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(gcpProvisionService.selectTaskById(id));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:list')")
    @GetMapping("/item/list")
    public TableDataInfo itemList(GcpProjectItem query) {
        startPage();
        return getDataTable(gcpProvisionService.selectItemList(query));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:add')")
    @Log(title = "GCP批量开通任务", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult createAndStart(@Valid @RequestBody GcpBatchTask task) {
        task.setCreateBy(getUsername());
        GcpBatchTask created = gcpProvisionService.createBatchTask(task);
        gcpProvisionService.executeBatchTaskAsync(created.getId());
        return success(created);
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:retry')")
    @Log(title = "GCP批量重试失败项", businessType = BusinessType.OTHER)
    @PostMapping("/{id}/retryFailed")
    public AjaxResult retryFailed(@PathVariable Long id) {
        gcpProvisionService.retryFailedItemsAsync(id);
        return success("已提交失败项目续跑任务");
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:retry')")
    @Log(title = "GCP单项目续跑", businessType = BusinessType.OTHER)
    @PostMapping("/item/{itemId}/retry")
    public AjaxResult retryItem(@PathVariable Long itemId) {
        gcpProvisionService.retrySingleItemAsync(itemId);
        return success("已提交单项目续跑任务");
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:retry')")
    @Log(title = "GCP项目Vertex验收", businessType = BusinessType.OTHER)
    @PostMapping("/item/{itemId}/verify")
    public AjaxResult verifyItem(@PathVariable Long itemId) {
        return success(gcpProvisionService.verifySingleItem(itemId));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:retry')")
    @Log(title = "GCP批量验收", businessType = BusinessType.OTHER)
    @PostMapping("/{id}/verifyBatch")
    public AjaxResult verifyBatch(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        List<Long> itemIds = extractItemIds(body);
        return success(gcpProvisionService.verifyBatch(id, itemIds));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:retry')")
    @Log(title = "GCP批量绑定结算单", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/bindBilling")
    public AjaxResult bindBilling(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        List<Long> itemIds = extractItemIds(body);
        Object rawBilling = body == null ? null : body.get("billingAccountId");
        if (rawBilling == null) {
            throw new ServiceException("请选择要绑定的结算单");
        }
        Long billingAccountId;
        try {
            billingAccountId = Long.parseLong(String.valueOf(rawBilling));
        } catch (NumberFormatException e) {
            throw new ServiceException("结算单ID格式不正确");
        }
        return success(gcpProvisionService.bindItemsBilling(id, itemIds, billingAccountId, getUsername()));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:query')")
    @GetMapping("/item/{itemId}/precheck")
    public AjaxResult precheckItem(@PathVariable Long itemId) {
        return success(gcpProvisionService.precheckItem(itemId));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:retry')")
    @Log(title = "GCP密钥吊销", businessType = BusinessType.DELETE)
    @PostMapping("/item/{itemId}/revokeKey")
    public AjaxResult revokeItemKey(@PathVariable Long itemId) {
        return success(gcpProvisionService.revokeItemKey(itemId, getUsername()));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:list')")
    @GetMapping("/keyRotation")
    public AjaxResult keyRotation(@RequestParam(required = false) Integer withinDays) {
        return success(gcpProvisionService.selectKeyRotationCandidates(withinDays));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:retry')")
    @Log(title = "GCP项目预算告警配置", businessType = BusinessType.UPDATE)
    @PostMapping("/item/{itemId}/budget")
    public AjaxResult applyBudget(@PathVariable Long itemId, @RequestBody Map<String, Object> body) {
        String amount = body.get("amount") == null ? "" : String.valueOf(body.get("amount"));
        String currency = body.get("currency") == null ? "USD" : String.valueOf(body.get("currency"));
        String thresholds = body.get("thresholds") == null ? null : String.valueOf(body.get("thresholds"));
        return success(gcpProvisionService.applyProjectBudget(itemId, amount, currency, thresholds, getUsername()));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:query')")
    @GetMapping("/item/{itemId}/budget")
    public AjaxResult listBudget(@PathVariable Long itemId) {
        return success(gcpProvisionService.listProjectBudgets(itemId));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:export')")
    @Log(title = "GCP导出认证脚本", businessType = BusinessType.EXPORT)
    @PostMapping("/{id}/exportAuthScripts")
    public void exportAuthScripts(@PathVariable Long id, HttpServletResponse response) throws IOException {
        GcpBatchTask task = gcpProvisionService.selectTaskById(id);
        byte[] zipBytes = gcpProvisionService.buildAuthScriptsZipBytes(id);
        String fileName = (task != null ? task.getTaskNo() : "gcp-task-" + id) + "_auth_scripts.zip";
        writeBinaryDownload(response, fileName, "application/zip", zipBytes);
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:export')")
    @GetMapping("/item/{itemId}/keyJson")
    public AjaxResult getItemKeyJson(@PathVariable Long itemId) {
        GcpProjectItem item = gcpProvisionService.selectItemById(itemId);
        String json = gcpProvisionService.getDecryptedItemKeyJson(itemId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("projectId", item.getProjectId());
        result.put("saEmail", item.getSaEmail());
        result.put("json", json);
        return success(result);
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:export')")
    @Log(title = "GCP下载单项目JSON", businessType = BusinessType.EXPORT)
    @PostMapping("/item/{itemId}/download")
    public void downloadItemJson(@PathVariable Long itemId, HttpServletResponse response) throws IOException {
        GcpProjectItem item = gcpProvisionService.selectItemById(itemId);
        String json = gcpProvisionService.getDecryptedItemKeyJson(itemId);
        writeBinaryDownload(response, item.getProjectId() + ".json", "application/json; charset=UTF-8",
                json.getBytes(StandardCharsets.UTF_8));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:export')")
    @Log(title = "GCP导出汇总Manifest", businessType = BusinessType.EXPORT)
    @PostMapping("/{id}/exportManifest")
    public void exportManifest(@PathVariable Long id, HttpServletResponse response) throws IOException {
        GcpBatchTask task = gcpProvisionService.selectTaskById(id);
        String manifest = gcpProvisionService.buildTaskManifestJson(id);
        String fileName = (task != null ? task.getTaskNo() : "gcp-task-" + id) + "_manifest.json";
        writeBinaryDownload(response, fileName, "application/json; charset=UTF-8",
                manifest.getBytes(StandardCharsets.UTF_8));
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:export')")
    @Log(title = "GCP打包下载凭据ZIP", businessType = BusinessType.EXPORT)
    @PostMapping("/{id}/exportZip")
    public void exportZip(@PathVariable Long id, HttpServletResponse response) throws IOException {
        GcpBatchTask task = gcpProvisionService.selectTaskById(id);
        byte[] zipBytes = gcpProvisionService.buildTaskZipBytes(id);
        String fileName = (task != null ? task.getTaskNo() : "gcp-task-" + id) + "_credentials.zip";
        writeBinaryDownload(response, fileName, "application/zip", zipBytes);
    }

    @PreAuthorize("@ss.hasPermi('monitor:gcp:task:remove')")
    @Log(title = "GCP批量任务删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(gcpProvisionService.deleteTaskByIds(ids));
    }

    /**
     * 从请求体解析待验收项目ID列表；为空表示整批验收。
     */
    private List<Long> extractItemIds(Map<String, Object> body) {
        List<Long> result = new ArrayList<>();
        if (body == null) {
            return result;
        }
        Object raw = body.get("itemIds");
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item == null) {
                    continue;
                }
                try {
                    result.add(Long.parseLong(String.valueOf(item)));
                } catch (NumberFormatException ignored) {
                    // 忽略非法ID，避免单个脏值导致整批验收失败
                }
            }
        } else if (raw != null) {
            for (String part : String.valueOf(raw).split(",")) {
                String token = part.trim();
                if (token.isEmpty()) {
                    continue;
                }
                try {
                    result.add(Long.parseLong(token));
                } catch (NumberFormatException ignored) {
                    // 同上
                }
            }
        }
        return result;
    }

    private void writeBinaryDownload(HttpServletResponse response, String fileName, String contentType, byte[] data) throws IOException {
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        response.reset();
        response.setContentType(contentType);
        response.setHeader("Content-Disposition", "attachment; filename=\"" + encoded + "\"; filename*=UTF-8''" + encoded);
        response.setHeader("Access-Control-Expose-Headers", "Content-Disposition");
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
        response.getOutputStream().flush();
    }
}
