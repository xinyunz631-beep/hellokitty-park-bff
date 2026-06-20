CREATE TABLE IF NOT EXISTS crm_member_favorite_product (
    id BIGSERIAL PRIMARY KEY,
    favorite_no VARCHAR(64) NOT NULL UNIQUE,
    member_no VARCHAR(64) NOT NULL,
    product_id VARCHAR(64) NOT NULL,
    product_title VARCHAR(255) NOT NULL,
    product_image_url VARCHAR(1024),
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_crm_member_favorite_product UNIQUE (member_no, product_id),
    CONSTRAINT ck_crm_member_favorite_product_status CHECK (status IN ('ENABLED', 'DISABLED'))
);

COMMENT ON TABLE crm_member_favorite_product IS 'CRM 会员收藏商品关系表';
COMMENT ON COLUMN crm_member_favorite_product.favorite_no IS '收藏记录编号';
COMMENT ON COLUMN crm_member_favorite_product.member_no IS '会员编号';
COMMENT ON COLUMN crm_member_favorite_product.product_id IS '商城商品编号';
COMMENT ON COLUMN crm_member_favorite_product.product_title IS '最近一次收藏时的商品标题快照';
COMMENT ON COLUMN crm_member_favorite_product.product_image_url IS '最近一次收藏时的商品主图快照';

CREATE INDEX IF NOT EXISTS idx_crm_member_favorite_product_member
    ON crm_member_favorite_product (member_no, updated_at DESC, id DESC)
    WHERE status = 'ENABLED' AND deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_crm_member_favorite_product_product
    ON crm_member_favorite_product (product_id, updated_at DESC)
    WHERE status = 'ENABLED' AND deleted = FALSE;
