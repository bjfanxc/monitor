-- GCP 企业主体批量开通 Project、绑定结算单与 SA JSON 生成模块
-- 适配 RuoYi-Vue (monitor) 升级脚本

CREATE TABLE IF NOT EXISTS gcp_subject (
    id bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    subject_name varchar(100) NOT NULL COMMENT '主体名称',
    org_id varchar(64) DEFAULT '' COMMENT 'Google Cloud Organization ID',
    folder_id varchar(64) DEFAULT '' COMMENT '默认目标 Folder ID(可选)',
    parent_resource varchar(128) DEFAULT '' COMMENT '默认父级资源(folders/xxx 或 organizations/xxx)',
    master_sa_email varchar(200) DEFAULT '' COMMENT '母体服务账号邮箱',
    master_project_id varchar(128) DEFAULT '' COMMENT '母体所属项目ID',
    master_sa_json_enc longtext NOT NULL COMMENT '母体SA JSON(AES加密存储)',
    org_policy_status varchar(32) NOT NULL DEFAULT 'UNKNOWN' COMMENT '密钥策略状态(UNKNOWN/ALLOWED/BLOCKED/ERROR)',
    org_policy_msg varchar(1000) DEFAULT '' COMMENT '密钥策略检测/豁免详情',
    last_check_time datetime DEFAULT NULL COMMENT '最后体检时间',
    status char(1) NOT NULL DEFAULT '0' COMMENT '状态(0正常 1停用)',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    create_by varchar(64) DEFAULT '' COMMENT '创建者',
    create_time datetime DEFAULT NULL COMMENT '创建时间',
    update_by varchar(64) DEFAULT '' COMMENT '更新者',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_gcp_subject_org (org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='GCP企业主体表';

CREATE TABLE IF NOT EXISTS gcp_billing_account (
    id bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    subject_id bigint(20) NOT NULL COMMENT '主体ID',
    billing_account_name varchar(100) NOT NULL COMMENT '结算账号资源名(billingAccounts/xxx)',
    billing_account_id varchar(64) NOT NULL COMMENT '结算账号ID',
    display_name varchar(128) DEFAULT '' COMMENT '结算单显示名称',
    currency_code varchar(16) DEFAULT '' COMMENT '币种',
    is_open tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否开启(1开启 0关闭)',
    linked_count int(11) NOT NULL DEFAULT 0 COMMENT '本系统已绑定项目数',
    max_project_limit int(11) NOT NULL DEFAULT 0 COMMENT '单结算单绑定上限(0表示不限制)',
    priority int(11) NOT NULL DEFAULT 10 COMMENT '自动选择优先级(数字越小越优先)',
    status char(1) NOT NULL DEFAULT '0' COMMENT '状态(0正常 1停用)',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    create_by varchar(64) DEFAULT '' COMMENT '创建者',
    create_time datetime DEFAULT NULL COMMENT '创建时间',
    update_by varchar(64) DEFAULT '' COMMENT '更新者',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gcp_subject_billing (subject_id, billing_account_name),
    KEY idx_gcp_billing_subject (subject_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='GCP企业结算单表';

CREATE TABLE IF NOT EXISTS gcp_batch_task (
    id bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    task_no varchar(64) NOT NULL COMMENT '任务编号',
    subject_id bigint(20) NOT NULL COMMENT '主体ID',
    billing_account_id bigint(20) DEFAULT NULL COMMENT '指定结算单ID(为空则按优先级自动选择)',
    parent_resource varchar(128) DEFAULT '' COMMENT '父级资源(organizations/xxx 或 folders/xxx)',
    project_prefix varchar(32) NOT NULL COMMENT '项目ID前缀',
    target_count int(11) NOT NULL DEFAULT 1 COMMENT '目标创建数量',
    enable_apis varchar(1000) NOT NULL DEFAULT '["iam.googleapis.com","aiplatform.googleapis.com"]' COMMENT '待启用API列表(JSON)',
    sa_name_prefix varchar(40) NOT NULL DEFAULT 'vertex-gemini-runner' COMMENT '服务账号名称前缀',
    grant_role varchar(128) NOT NULL DEFAULT 'roles/aiplatform.user' COMMENT '授予项目角色',
    auto_verify tinyint(1) NOT NULL DEFAULT 1 COMMENT '生成后是否自动验证Vertex连通性(1是 0否)',
    verify_model varchar(64) DEFAULT 'gemini-3.8-flash' COMMENT '验收模型',
    verify_location varchar(32) DEFAULT 'global' COMMENT '验收端点地区',
    success_count int(11) NOT NULL DEFAULT 0 COMMENT '成功数',
    fail_count int(11) NOT NULL DEFAULT 0 COMMENT '失败数',
    task_status varchar(32) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态(PENDING/RUNNING/DONE/PARTIAL_FAIL/FAILED)',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    create_by varchar(64) DEFAULT '' COMMENT '创建者',
    create_time datetime DEFAULT NULL COMMENT '创建时间',
    update_by varchar(64) DEFAULT '' COMMENT '更新者',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gcp_task_no (task_no),
    KEY idx_gcp_task_subject (subject_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='GCP批量开通任务表';

CREATE TABLE IF NOT EXISTS gcp_project_item (
    id bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    task_id bigint(20) NOT NULL COMMENT '批次任务ID',
    subject_id bigint(20) NOT NULL COMMENT '主体ID',
    billing_account_id bigint(20) DEFAULT NULL COMMENT '实际绑定的结算单ID',
    billing_account_name varchar(100) DEFAULT '' COMMENT '实际绑定的结算单资源名',
    project_id varchar(64) NOT NULL COMMENT 'GCP Project ID',
    project_name varchar(64) DEFAULT '' COMMENT 'GCP Project 显示名称',
    project_number varchar(32) DEFAULT '' COMMENT 'GCP Project Number',
    sa_email varchar(200) DEFAULT '' COMMENT '子项目服务账号Email',
    step_status varchar(32) NOT NULL DEFAULT 'INIT' COMMENT '当前状态(INIT/PROJECT_CREATED/BILLING_LINKED/API_ENABLED/SA_CREATED/KEY_CREATED/SUCCESS/FAILED)',
    last_success_step varchar(32) NOT NULL DEFAULT 'INIT' COMMENT '最后已成功节点(用于断点续跑)',
    verify_status varchar(32) NOT NULL DEFAULT 'PENDING' COMMENT 'Vertex验收状态(PENDING/PASS/FAIL/SKIPPED)',
    verify_msg varchar(500) DEFAULT '' COMMENT '验收结果信息',
    sa_key_json_enc longtext COMMENT '生成的SA密钥JSON(AES加密存储)',
    error_msg varchar(2000) DEFAULT '' COMMENT '最近一次错误信息',
    retry_count int(11) NOT NULL DEFAULT 0 COMMENT '重试次数',
    create_by varchar(64) DEFAULT '' COMMENT '创建者',
    create_time datetime DEFAULT NULL COMMENT '创建时间',
    update_by varchar(64) DEFAULT '' COMMENT '更新者',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_gcp_item_project_id (project_id),
    KEY idx_gcp_item_task_id (task_id),
    KEY idx_gcp_item_subject_id (subject_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='GCP项目开通明细与JSON产物表';

-- 菜单初始化（目录 + 2个功能页面 + 按钮权限）
INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2310, 'GCP管理', 0, 3, 'gcp', NULL, '', '', 1, 0, 'M', '0', '0', '', 'international', 'admin', NOW(), '', NULL, 'Google Cloud 批量开通管理目录'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2310);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2320, '企业主体与结算单', 2310, 1, 'subject', 'monitor/gcp/subject/index', '', '', 1, 0, 'C', '0', '0', 'monitor:gcp:subject:list', 'peoples', 'admin', NOW(), '', NULL, 'GCP企业主体与结算单管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2320);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2321, '主体查询', 2320, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:subject:query', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2321);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2322, '主体新增', 2320, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:subject:add', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2322);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2323, '主体修改', 2320, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:subject:edit', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2323);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2324, '主体删除', 2320, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:subject:remove', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2324);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2325, '结算单同步与策略豁免', 2320, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:subject:sync', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2325);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2330, '批量开通与JSON', 2310, 2, 'task', 'monitor/gcp/task/index', '', '', 1, 0, 'C', '0', '0', 'monitor:gcp:task:list', 'code', 'admin', NOW(), '', NULL, 'GCP批量开通任务与JSON导出'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2330);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2331, '任务查询', 2330, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:task:query', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2331);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2332, '发起批量开通', 2330, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:task:add', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2332);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2333, '重试与验收', 2330, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:task:retry', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2333);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2334, '导出JSON凭据', 2330, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:task:export', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2334);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2335, '任务删除', 2330, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:task:remove', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2335);
