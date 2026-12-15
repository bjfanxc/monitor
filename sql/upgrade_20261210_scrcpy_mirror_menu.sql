-- scrcpy 实时投屏菜单与权限
-- 父菜单 2 = 系统监控目录；菜单 ID 使用 2303 段，执行前确认 sys_menu 最大 menu_id 未占用

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2303, '实时投屏', 2, 31, 'mirror', 'monitor/mirror/index', '', '', 1, 0, 'C', '0', '0', 'monitor:scrcpy:list', 'monitor', 'admin', NOW(), '', NULL, 'scrcpy实时投屏页面'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2303);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2304, '投屏查看', 2303, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:scrcpy:list', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2304);

INSERT INTO sys_menu(menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2305, '投屏控制', 2303, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:scrcpy:control', '#', 'admin', NOW(), '', NULL, ''
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2305);
