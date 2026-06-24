ALTER TABLE admin_promotion_publish_log
    DROP CONSTRAINT IF EXISTS ck_admin_promotion_publish_scene;

ALTER TABLE admin_promotion_publish_log
    ADD CONSTRAINT ck_admin_promotion_publish_scene
        CHECK (scene_type IN ('ALL', 'TICKET', 'MALL', 'DINING', 'HOTEL'));

COMMENT ON COLUMN admin_promotion_publish_log.scene_type IS '适用场景：ALL/TICKET/MALL/DINING/HOTEL';
