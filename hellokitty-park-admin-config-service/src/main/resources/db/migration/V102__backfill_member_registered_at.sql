-- 历史小程序建档未写入 registered_at，导致管理端注册时间筛选失效、导出空白。
UPDATE crm_member_profile
   SET registered_at = created_at
 WHERE registered_at IS NULL
   AND deleted = FALSE
   AND created_at IS NOT NULL;
