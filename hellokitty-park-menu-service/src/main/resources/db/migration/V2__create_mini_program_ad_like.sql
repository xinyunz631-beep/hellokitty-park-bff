CREATE TABLE IF NOT EXISTS mini_program_ad_like (
    id BIGSERIAL PRIMARY KEY,
    like_no VARCHAR(96) NOT NULL UNIQUE,
    ad_no VARCHAR(96) NOT NULL,
    user_key VARCHAR(128) NOT NULL,
    liked BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT uk_mini_program_ad_like_ad_user UNIQUE (ad_no, user_key)
);

COMMENT ON TABLE mini_program_ad_like IS '小程序广告喜欢状态表';
COMMENT ON COLUMN mini_program_ad_like.like_no IS '喜欢记录编号，全局唯一';
COMMENT ON COLUMN mini_program_ad_like.ad_no IS '小程序广告编号';
COMMENT ON COLUMN mini_program_ad_like.user_key IS 'BFF 登录态派生用户键';
COMMENT ON COLUMN mini_program_ad_like.liked IS '是否喜欢';
COMMENT ON COLUMN mini_program_ad_like.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_mini_program_ad_like_ad_liked
    ON mini_program_ad_like (ad_no, liked)
    WHERE liked = TRUE;
