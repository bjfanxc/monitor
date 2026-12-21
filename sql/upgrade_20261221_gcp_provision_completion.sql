-- GCP 企业开通模块补齐：密钥治理、认证方式、预算告警、结算单验收、任务中断恢复
-- 对应《成熟企业开通》文档 03/04/06/07/08 章缺失能力
-- 执行前请备份 gcp_batch_task / gcp_project_item / gcp_billing_account

-- ============================================================
-- 1. gcp_batch_task：认证方式、密钥治理、预算告警、前置校验
-- ============================================================
ALTER TABLE gcp_batch_task
    ADD COLUMN auth_mode VARCHAR(16) NOT NULL DEFAULT 'JSON_KEY'
        COMMENT '认证方式(JSON_KEY/ADC/WIF，文档06章：组织禁止建Key时应改用ADC或工作负载身份)' AFTER verify_location,
    ADD COLUMN create_key TINYINT(1) NOT NULL DEFAULT 1
        COMMENT '是否创建JSON密钥(1是 0否，authMode=ADC/WIF时强制为0)' AFTER auth_mode,
    ADD COLUMN precheck_verify TINYINT(1) NOT NULL DEFAULT 1
        COMMENT '验收前置校验开关(1开 0关，校验结算账号与aiplatform API启用状态)' AFTER create_key,
    ADD COLUMN budget_enabled TINYINT(1) NOT NULL DEFAULT 0
        COMMENT '是否自动配置预算告警(1是 0否，文档04章步骤2)' AFTER precheck_verify,
    ADD COLUMN budget_amount DECIMAL(18, 2) DEFAULT NULL
        COMMENT '预算金额' AFTER budget_enabled,
    ADD COLUMN budget_currency VARCHAR(8) DEFAULT 'USD'
        COMMENT '预算币种' AFTER budget_amount,
    ADD COLUMN budget_thresholds VARCHAR(64) DEFAULT '50,90,100'
        COMMENT '告警阈值百分比(逗号分隔)' AFTER budget_currency,
    ADD COLUMN key_validity_days INT(11) NOT NULL DEFAULT 90
        COMMENT '密钥有效期天数(用于到期轮换提醒，0表示不跟踪)' AFTER budget_thresholds;

-- 任务状态枚举扩展：新增 INTERRUPTED（服务重启导致中断，需人工续跑）
ALTER TABLE gcp_batch_task
    MODIFY COLUMN task_status VARCHAR(32) NOT NULL DEFAULT 'PENDING'
        COMMENT '任务状态(PENDING/RUNNING/DONE/PARTIAL_FAIL/FAILED/INTERRUPTED)';

-- ============================================================
-- 2. gcp_project_item：密钥标识、创建/到期时间、密钥状态、验收错误分类
-- ============================================================
ALTER TABLE gcp_project_item
    ADD COLUMN key_id VARCHAR(128) DEFAULT NULL
        COMMENT 'SA密钥资源ID(用于吊销与轮换)' AFTER retry_count,
    ADD COLUMN key_create_time DATETIME DEFAULT NULL
        COMMENT '密钥创建时间' AFTER key_id,
    ADD COLUMN key_expire_time DATETIME DEFAULT NULL
        COMMENT '密钥到期时间(按任务key_validity_days推算)' AFTER key_create_time,
    ADD COLUMN key_status VARCHAR(16) NOT NULL DEFAULT 'NONE'
        COMMENT '密钥状态(NONE/ACTIVE/REVOKED)' AFTER key_expire_time,
    ADD COLUMN verify_error_type VARCHAR(16) DEFAULT NULL
        COMMENT '验收错误分类(401/403/404/429/OTHER/NONE，文档08章常见错误表)' AFTER key_status;

ALTER TABLE gcp_project_item
    ADD KEY idx_gcp_item_key_expire (key_status, key_expire_time);

-- 历史数据处理：已有密钥的记录补 ACTIVE，创建时间回退到记录创建时间
UPDATE gcp_project_item
SET key_status      = 'ACTIVE',
    key_create_time = COALESCE(create_time, NOW())
WHERE sa_key_json_enc IS NOT NULL
  AND sa_key_json_enc <> ''
  AND key_status = 'NONE';

-- ============================================================
-- 3. gcp_billing_account：结算方式、结算国家、付款资料核对、月结资格、手动录入
-- ============================================================
ALTER TABLE gcp_billing_account
    ADD COLUMN settlement_type VARCHAR(16) NOT NULL DEFAULT 'SELF'
        COMMENT '结算方式(SELF自助/MONTHLY月结/CONTRACT合同或合作伙伴，文档03章)' AFTER status,
    ADD COLUMN settlement_country VARCHAR(8) DEFAULT ''
        COMMENT '结算国家/地区(ISO 3166-1 alpha-2)' AFTER settlement_type,
    ADD COLUMN payment_profile_status VARCHAR(16) NOT NULL DEFAULT 'UNVERIFIED'
        COMMENT '付款资料核对状态(UNVERIFIED/VERIFIED/MISMATCH)' AFTER settlement_country,
    ADD COLUMN monthly_eligible TINYINT(1) NOT NULL DEFAULT 0
        COMMENT '月结资格登记(1满足公开条件 0未确认，文档03章步骤2)' AFTER payment_profile_status,
    ADD COLUMN manual_entry TINYINT(1) NOT NULL DEFAULT 0
        COMMENT '是否手动录入(1是，母体SA无billingAccounts.list权限时使用)' AFTER monthly_eligible,
    ADD COLUMN master_billing TINYINT(1) NOT NULL DEFAULT 0
        COMMENT '是否母体结算账号(masterBillingAccount)' AFTER manual_entry,
    ADD COLUMN accept_note VARCHAR(500) DEFAULT ''
        COMMENT '结算单验收备注(账号ID与状态核对、发票信息核对结果)' AFTER master_billing;

-- ============================================================
-- 4. 菜单权限：新增按钮权限（沿用 2320/2330 段，使用 2326-2329、2336-2339）
-- ============================================================
INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2326, '主体连通性自检', 2320, 6, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:subject:query', '#', 'admin', NOW(), '', NULL, '校验母体SA可读组织与项目清单'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2326);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2327, '结算单手动录入', 2320, 7, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:subject:edit', '#', 'admin', NOW(), '', NULL, '母体SA无结算单列举权限时手动录入'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2327);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2328, '结算单删除', 2320, 8, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:subject:remove', '#', 'admin', NOW(), '', NULL, '已绑项目的结算单不允许删除'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2328);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2329, '结算单验收核对', 2320, 9, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:subject:sync', '#', 'admin', NOW(), '', NULL, '核对结算账号ID、状态、币种与付款资料'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2329);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2336, '批量验收', 2330, 6, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:task:retry', '#', 'admin', NOW(), '', NULL, '整批或选中项目批量调用Vertex验收'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2336);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2337, '密钥吊销', 2330, 7, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:task:retry', '#', 'admin', NOW(), '', NULL, '吊销SA密钥JSON并尝试删除GCP云端密钥'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2337);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2338, '预算告警配置', 2330, 8, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:task:retry', '#', 'admin', NOW(), '', NULL, '为项目配置预算与50/90/100阈值告警'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2338);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2339, '导出认证脚本', 2330, 9, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:gcp:task:export', '#', 'admin', NOW(), '', NULL, '导出ps1/sh认证脚本与README'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2339);
