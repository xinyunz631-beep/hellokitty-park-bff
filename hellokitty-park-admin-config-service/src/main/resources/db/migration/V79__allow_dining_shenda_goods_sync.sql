ALTER TABLE admin_shenda_goods_master
    DROP CONSTRAINT IF EXISTS ck_admin_shenda_goods_master_scene;

ALTER TABLE admin_shenda_goods_master
    ADD CONSTRAINT ck_admin_shenda_goods_master_scene
    CHECK (business_scene IN ('MALL', 'HOTEL', 'COUPON', 'DINING'));

COMMENT ON COLUMN admin_shenda_goods_master.business_scene IS '业务归类：MALL 商城、DINING 餐饮、HOTEL 酒店、COUPON 券';

ALTER TABLE admin_mall_product
    DROP CONSTRAINT IF EXISTS ck_admin_mall_product_business_scope;

ALTER TABLE admin_mall_product
    ADD CONSTRAINT ck_admin_mall_product_business_scope
    CHECK (business_scope IN ('mall', 'ticket', 'hotel', 'member', 'marketing', 'dining'));

COMMENT ON COLUMN admin_mall_product.business_scope IS '管理后台商城商品业务归属：mall/ticket/hotel/member/marketing/dining';
