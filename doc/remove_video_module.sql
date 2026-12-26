-- =====================================================================
-- 清理既有数据库中已移除的短视频模块残留（可重复执行）
-- 适用：此前已用旧版初始化脚本建过库的环境；新库直接使用
--       zhongshan_farm_init.sql + backup_data.sql 即可，无需执行本文件
-- 执行前建议先备份数据库：
--   mysql -h127.0.0.1 -uroot -p123456 nougyou < doc/remove_video_module.sql
-- =====================================================================

USE `nougyou`;

-- 1. 回收角色上的短视频权限点关联
DELETE rp FROM `sys_role_permission` rp
JOIN `sys_permission` p ON p.`id` = rp.`permission_id`
WHERE p.`code` LIKE 'video:%';

-- 2. 删除短视频权限点
DELETE FROM `sys_permission` WHERE `code` LIKE 'video:%';

-- 3. 删除短视频业务表
DROP TABLE IF EXISTS `video_like`;
DROP TABLE IF EXISTS `video_comment`;
DROP TABLE IF EXISTS `video_follow`;
DROP TABLE IF EXISTS `video`;
