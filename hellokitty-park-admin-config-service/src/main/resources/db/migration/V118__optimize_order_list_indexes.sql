-- 小程序/后台订单列表：补齐迁移里写过但 UAT 未落地的 btree，避免 park_order 14 万行全表扫。

CREATE INDEX IF NOT EXISTS idx_park_order_user_scene_created
    ON park_order (user_id, scene_type, created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_user_scene_status
    ON park_order (user_id, scene_type, order_status, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_admin_created
    ON park_order (created_at DESC, id DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_admin_status
    ON park_order (scene_type, order_status, channel, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_park_order_contact_phone
    ON park_order (contact_phone, created_at DESC)
    WHERE deleted = FALSE
      AND contact_phone IS NOT NULL
      AND contact_phone <> '';

CREATE INDEX IF NOT EXISTS idx_park_order_context_member_no
    ON park_order ((context_payload ->> 'memberNo'), created_at DESC)
    WHERE deleted = FALSE
      AND NULLIF(context_payload ->> 'memberNo', '') IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_park_order_context_member_phone
    ON park_order ((context_payload ->> 'memberPhone'), created_at DESC)
    WHERE deleted = FALSE
      AND NULLIF(context_payload ->> 'memberPhone', '') IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_park_order_item_order_no
    ON park_order_item (order_no, id ASC);

CREATE INDEX IF NOT EXISTS idx_park_order_fulfillment_order
    ON park_order_fulfillment (order_no, fulfillment_status);

CREATE INDEX IF NOT EXISTS idx_park_order_refund_order_status
    ON park_order_refund (order_no, refund_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_member_annual_card_holder_mobile
    ON member_annual_card (holder_mobile)
    WHERE deleted = FALSE;

COMMENT ON INDEX idx_park_order_user_scene_created IS '小程序按用户+业态+下单时间翻页';
COMMENT ON INDEX idx_park_order_admin_created IS '后台订单列表按创建时间倒序';
COMMENT ON INDEX idx_park_order_contact_phone IS '会员范围列表按联系人手机精确匹配';
COMMENT ON INDEX idx_park_order_context_member_no IS '会员范围列表按 context.memberNo 精确匹配';
COMMENT ON INDEX idx_park_order_context_member_phone IS '会员范围列表按 context.memberPhone 精确匹配';
