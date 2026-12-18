import request, { download } from "@/utils/request"

// ==================== 主体与结算单 ====================

export function listGcpSubject(query) {
  return request({
    url: "/monitor/gcp/subject/list",
    method: "get",
    params: query
  })
}

export function getGcpSubjectOptions() {
  return request({
    url: "/monitor/gcp/subject/options",
    method: "get"
  })
}

export function getGcpSubject(id) {
  return request({
    url: "/monitor/gcp/subject/" + id,
    method: "get"
  })
}

export function addGcpSubject(data) {
  return request({
    url: "/monitor/gcp/subject",
    method: "post",
    data
  })
}

export function updateGcpSubject(data) {
  return request({
    url: "/monitor/gcp/subject",
    method: "put",
    data
  })
}

export function delGcpSubject(ids) {
  return request({
    url: "/monitor/gcp/subject/" + ids,
    method: "delete"
  })
}

export function listGcpBilling(query) {
  return request({
    url: "/monitor/gcp/subject/billing/list",
    method: "get",
    params: query
  })
}

export function syncGcpBilling(subjectId) {
  return request({
    url: "/monitor/gcp/subject/" + subjectId + "/billing/sync",
    method: "post",
    timeout: 60000
  })
}

export function updateGcpBilling(data) {
  return request({
    url: "/monitor/gcp/subject/billing",
    method: "put",
    data
  })
}

export function checkGcpOrgPolicy(subjectId) {
  return request({
    url: "/monitor/gcp/subject/" + subjectId + "/policy/check",
    method: "post",
    timeout: 60000
  })
}

export function exemptGcpOrgPolicy(subjectId) {
  return request({
    url: "/monitor/gcp/subject/" + subjectId + "/policy/exempt",
    method: "post",
    timeout: 60000
  })
}

// ==================== 批量开通任务与 JSON ====================

export function listGcpTask(query) {
  return request({
    url: "/monitor/gcp/task/list",
    method: "get",
    params: query
  })
}

export function getGcpTask(id) {
  return request({
    url: "/monitor/gcp/task/" + id,
    method: "get"
  })
}

export function createGcpTask(data) {
  return request({
    url: "/monitor/gcp/task",
    method: "post",
    data
  })
}

export function delGcpTask(ids) {
  return request({
    url: "/monitor/gcp/task/" + ids,
    method: "delete"
  })
}

export function retryGcpTaskFailed(taskId) {
  return request({
    url: "/monitor/gcp/task/" + taskId + "/retryFailed",
    method: "post"
  })
}

export function listGcpItems(query) {
  return request({
    url: "/monitor/gcp/task/item/list",
    method: "get",
    params: query
  })
}

export function retryGcpItem(itemId) {
  return request({
    url: "/monitor/gcp/task/item/" + itemId + "/retry",
    method: "post"
  })
}

export function verifyGcpItem(itemId) {
  return request({
    url: "/monitor/gcp/task/item/" + itemId + "/verify",
    method: "post",
    timeout: 90000
  })
}

export function getGcpItemKeyJson(itemId) {
  return request({
    url: "/monitor/gcp/task/item/" + itemId + "/keyJson",
    method: "get"
  })
}

export function downloadGcpItemJson(itemId, projectId) {
  return download("/monitor/gcp/task/item/" + itemId + "/download", {}, (projectId || "gcp-sa") + ".json")
}

export function exportGcpTaskZip(taskId, taskNo) {
  return download("/monitor/gcp/task/" + taskId + "/exportZip", {}, (taskNo || "gcp-task") + "_credentials.zip")
}

export function exportGcpTaskManifest(taskId, taskNo) {
  return download("/monitor/gcp/task/" + taskId + "/exportManifest", {}, (taskNo || "gcp-task") + "_manifest.json")
}
