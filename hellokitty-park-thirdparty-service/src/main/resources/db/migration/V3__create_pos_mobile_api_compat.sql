CREATE TABLE IF NOT EXISTS thirdparty_pos_mobile_session (
    id BIGSERIAL PRIMARY KEY,
    token_hash VARCHAR(128) NOT NULL,
    username VARCHAR(128) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_thirdparty_pos_mobile_session_token_hash UNIQUE (token_hash)
);

CREATE INDEX IF NOT EXISTS idx_thirdparty_pos_mobile_session_expires_at
    ON thirdparty_pos_mobile_session (expires_at);

CREATE TABLE IF NOT EXISTS thirdparty_pos_mobile_order (
    order_id VARCHAR(128) PRIMARY KEY,
    member_no VARCHAR(64) NOT NULL,
    user_id VARCHAR(128) NOT NULL,
    party_id VARCHAR(256) NOT NULL,
    product_store_id VARCHAR(64),
    store_type VARCHAR(32),
    quote_snapshot_no VARCHAR(64),
    promotion_snapshot_no VARCHAR(64),
    product_info TEXT NOT NULL,
    quote_response JSONB NOT NULL DEFAULT '{}'::jsonb,
    confirm_response JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_thirdparty_pos_mobile_order_member_no
    ON thirdparty_pos_mobile_order (member_no);

CREATE INDEX IF NOT EXISTS idx_thirdparty_pos_mobile_order_user_id
    ON thirdparty_pos_mobile_order (user_id);

CREATE INDEX IF NOT EXISTS idx_thirdparty_pos_mobile_order_created_at
    ON thirdparty_pos_mobile_order (created_at);

CREATE TABLE IF NOT EXISTS thirdparty_pos_mobile_return (
    id BIGSERIAL PRIMARY KEY,
    return_id VARCHAR(64) NOT NULL,
    order_id VARCHAR(128) NOT NULL,
    request_hash VARCHAR(128) NOT NULL,
    product_info TEXT NOT NULL,
    response_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_thirdparty_pos_mobile_return_request_hash UNIQUE (request_hash)
);

CREATE INDEX IF NOT EXISTS idx_thirdparty_pos_mobile_return_order_id
    ON thirdparty_pos_mobile_return (order_id);

CREATE INDEX IF NOT EXISTS idx_thirdparty_pos_mobile_return_created_at
    ON thirdparty_pos_mobile_return (created_at);
