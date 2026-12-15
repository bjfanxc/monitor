-- MuMu 模拟器设备管理菜单与按钮权限
-- 父菜单 2 = 系统监控目录；菜单 ID 使用 2300 段，执行前确认 sys_menu 最大 menu_id 未占用

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2300, '设备管理', 2, 30, 'device', 'monitor/device/index', '', '', 1, 0, 'C', '0', '0', 'monitor:device:list', 'phone', 'admin', NOW(), '', NULL, 'MuMu模拟器设备管理菜单'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2300);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2301, '设备查询', 2300, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:device:query', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2301);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2302, '设备控制', 2300, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:device:control', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2302);