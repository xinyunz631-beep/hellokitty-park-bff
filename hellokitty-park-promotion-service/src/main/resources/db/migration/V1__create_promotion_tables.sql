CREATE TABLE IF NOT EXISTS promotion_activity (
    id BIGSERIAL PRIMARY KEY,
    activity_no VARCHAR(64) NOT NULL UNIQUE,
    scene_type VARCHAR(32) NOT NULL,
    activity_type VARCHAR(64) NOT NULL,
    activity_name VARCHAR(128) NOT NULL,
    description VARCHAR(512),
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    priority INTEGER NOT NULL DEFAULT 0,
    mutual_group_code VARCHAR(64),
    stack_mode VARCHAR(32) NOT NULL DEFAULT 'STACKABLE',
    holiday_available BOOLEAN NOT NULL DEFAULT TRUE,
    discount_method VARCHAR(32) NOT NULL,
    threshold_amount_cent BIGINT NOT NULL DEFAULT 0,
    discount_amount_cent BIGINT NOT NULL DEFAULT 0,
    discount_percent NUMERIC(6, 2),
    max_discount_cent BIGINT,
    target_scope VARCHAR(32) NOT NULL DEFAULT 'ORDER',
    target_ids JSONB,
    rule_expression JSONB,
    rule_script_key VARCHAR(128),
    budget_total_cent BIGINT,
    budget_used_cent BIGINT NOT NULL DEFAULT 0,
    total_stock INTEGER,
    used_stock INTEGER NOT NULL DEFAULT 0,
    per_user_limit INTEGER,
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_promotion_activity_time CHECK (end_at > start_at),
    CONSTRAINT ck_promotion_activity_amount CHECK (threshold_amount_cent >= 0 AND discount_amount_cent >= 0),
    CONSTRAINT ck_promotion_activity_budget CHECK (budget_total_cent IS NULL OR budget_total_cent >= budget_used_cent),
    CONSTRAINT ck_promotion_activity_stock CHECK (total_stock IS NULL OR total_stock >= used_stock)
);

COMMENT ON TABLE promotion_activity IS '促销活动主表，记录门票、商城、餐饮等场景下的自动促销活动';
COMMENT ON COLUMN promotion_activity.id IS '自增主键';
COMMENT ON COLUMN promotion_activity.activity_no IS '活动业务编号，全局唯一';
COMMENT ON COLUMN promotion_activity.scene_type IS '业务场景：TICKET 门票，MALL 乐园商城，DINING 园区餐饮';
COMMENT ON COLUMN promotion_activity.activity_type IS '活动类型：ITEM_DISCOUNT 单品优惠，ORDER_THRESHOLD 满减，PACKAGE 组合优惠，FREIGHT 运费/配送费优惠，GIFT 满赠';
COMMENT ON COLUMN promotion_activity.activity_name IS '活动名称';
COMMENT ON COLUMN promotion_activity.description IS '活动描述';
COMMENT ON COLUMN promotion_activity.status IS '活动状态：DRAFT 草稿，ENABLED 启用，DISABLED 停用，EXPIRED 过期';
COMMENT ON COLUMN promotion_activity.priority IS '活动优先级，数值越大越优先';
COMMENT ON COLUMN promotion_activity.mutual_group_code IS '互斥组编码，同一互斥组内通常只能命中一个活动';
COMMENT ON COLUMN promotion_activity.stack_mode IS '叠加模式：STACKABLE 可叠加，EXCLUSIVE 不可叠加，SCENE_EXCLUSIVE 场景内互斥';
COMMENT ON COLUMN promotion_activity.holiday_available IS '节假日是否可用：TRUE 可用，FALSE 节假日不参与该活动';
COMMENT ON COLUMN promotion_activity.discount_method IS '优惠方式：AMOUNT 立减金额，PERCENT 折扣，FIXED_PRICE 固定价，FREE_FREIGHT 免运费，GIFT 赠品';
COMMENT ON COLUMN promotion_activity.threshold_amount_cent IS '使用门槛金额，单位分';
COMMENT ON COLUMN promotion_activity.discount_amount_cent IS '优惠金额，单位分';
COMMENT ON COLUMN promotion_activity.discount_percent IS '折扣百分比，例如 90.00 表示九折';
COMMENT ON COLUMN promotion_activity.max_discount_cent IS '最大优惠金额，单位分，空表示不限制';
COMMENT ON COLUMN promotion_activity.target_scope IS '适用范围：ORDER 整单，ITEM 指定商品/票项/菜品，CATEGORY 指定类目，BRAND 指定品牌，FREIGHT 运费/配送费';
COMMENT ON COLUMN promotion_activity.target_ids IS '适用目标 ID 列表，JSON 数组或对象';
COMMENT ON COLUMN promotion_activity.rule_expression IS '规则条件 JSON，用于描述日期、会员、渠道、商品组合等条件';
COMMENT ON COLUMN promotion_activity.rule_script_key IS 'Drools 规则文件或规则片段标识';
COMMENT ON COLUMN promotion_activity.budget_total_cent IS '活动总预算，单位分';
COMMENT ON COLUMN promotion_activity.budget_used_cent IS '活动已使用预算，单位分';
COMMENT ON COLUMN promotion_activity.total_stock IS '活动总库存或总可用次数';
COMMENT ON COLUMN promotion_activity.used_stock IS '活动已使用次数';
COMMENT ON COLUMN promotion_activity.per_user_limit IS '单用户可使用次数限制';
COMMENT ON COLUMN promotion_activity.start_at IS '活动开始时间';
COMMENT ON COLUMN promotion_activity.end_at IS '活动结束时间';
COMMENT ON COLUMN promotion_activity.created_by IS '创建人';
COMMENT ON COLUMN promotion_activity.updated_by IS '最后更新人';
COMMENT ON COLUMN promotion_activity.created_at IS '创建时间';
COMMENT ON COLUMN promotion_activity.updated_at IS '更新时间';
COMMENT ON COLUMN promotion_activity.deleted IS '逻辑删除标识';
COMMENT ON COLUMN promotion_activity.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_promotion_activity_scene_status
    ON promotion_activity (scene_type, status, start_at, end_at);
CREATE INDEX IF NOT EXISTS idx_promotion_activity_mutual_group
    ON promotion_activity (mutual_group_code);
CREATE INDEX IF NOT EXISTS idx_promotion_activity_rule_script
    ON promotion_activity (rule_script_key);

CREATE TABLE IF NOT EXISTS promotion_rule (
    id BIGSERIAL PRIMARY KEY,
    rule_no VARCHAR(64) NOT NULL UNIQUE,
    activity_no VARCHAR(64) NOT NULL,
    scene_type VARCHAR(32) NOT NULL,
    rule_name VARCHAR(128) NOT NULL,
    rule_type VARCHAR(64) NOT NULL,
    condition_payload JSONB,
    action_payload JSONB,
    drools_rule_key VARCHAR(128),
    salience INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    description VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE promotion_rule IS '促销规则配置表，活动主表下的具体命中条件和动作';
COMMENT ON COLUMN promotion_rule.id IS '自增主键';
COMMENT ON COLUMN promotion_rule.rule_no IS '规则业务编号，全局唯一';
COMMENT ON COLUMN promotion_rule.activity_no IS '所属活动编号';
COMMENT ON COLUMN promotion_rule.scene_type IS '业务场景';
COMMENT ON COLUMN promotion_rule.rule_name IS '规则名称';
COMMENT ON COLUMN promotion_rule.rule_type IS '规则类型：CONDITION 条件规则，ACTION 动作规则，DROOLS Drools 规则';
COMMENT ON COLUMN promotion_rule.condition_payload IS '规则条件 JSON';
COMMENT ON COLUMN promotion_rule.action_payload IS '规则动作 JSON';
COMMENT ON COLUMN promotion_rule.drools_rule_key IS 'Drools 规则标识';
COMMENT ON COLUMN promotion_rule.salience IS 'Drools salience 或规则优先级';
COMMENT ON COLUMN promotion_rule.status IS '规则状态：ENABLED 启用，DISABLED 停用';
COMMENT ON COLUMN promotion_rule.description IS '规则描述';
COMMENT ON COLUMN promotion_rule.created_at IS '创建时间';
COMMENT ON COLUMN promotion_rule.updated_at IS '更新时间';
COMMENT ON COLUMN promotion_rule.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_promotion_rule_activity
    ON promotion_rule (activity_no);
CREATE INDEX IF NOT EXISTS idx_promotion_rule_scene_status
    ON promotion_rule (scene_type, status);

CREATE TABLE IF NOT EXISTS promotion_coupon_template (
    id BIGSERIAL PRIMARY KEY,
    template_no VARCHAR(64) NOT NULL UNIQUE,
    template_name VARCHAR(128) NOT NULL,
    scene_type VARCHAR(32) NOT NULL,
    coupon_type VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ENABLED',
    threshold_amount_cent BIGINT NOT NULL DEFAULT 0,
    discount_amount_cent BIGINT NOT NULL DEFAULT 0,
    discount_percent NUMERIC(6, 2),
    max_discount_cent BIGINT,
    target_scope VARCHAR(32) NOT NULL DEFAULT 'ORDER',
    target_ids JSONB,
    mutual_group_code VARCHAR(64),
    stack_mode VARCHAR(32) NOT NULL DEFAULT 'STACKABLE',
    holiday_available BOOLEAN NOT NULL DEFAULT TRUE,
    issue_start_at TIMESTAMPTZ NOT NULL,
    issue_end_at TIMESTAMPTZ NOT NULL,
    valid_start_at TIMESTAMPTZ NOT NULL,
    valid_end_at TIMESTAMPTZ NOT NULL,
    total_stock INTEGER,
    issued_stock INTEGER NOT NULL DEFAULT 0,
    used_stock INTEGER NOT NULL DEFAULT 0,
    per_user_limit INTEGER,
    description VARCHAR(512),
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_coupon_template_issue_time CHECK (issue_end_at > issue_start_at),
    CONSTRAINT ck_coupon_template_valid_time CHECK (valid_end_at > valid_start_at),
    CONSTRAINT ck_coupon_template_stock CHECK (total_stock IS NULL OR total_stock >= issued_stock)
);

COMMENT ON TABLE promotion_coupon_template IS '优惠券模板表，定义门票券、商城券、餐饮券、平台券等券规则';
COMMENT ON COLUMN promotion_coupon_template.id IS '自增主键';
COMMENT ON COLUMN promotion_coupon_template.template_no IS '券模板编号，全局唯一';
COMMENT ON COLUMN promotion_coupon_template.template_name IS '券模板名称';
COMMENT ON COLUMN promotion_coupon_template.scene_type IS '适用场景：TICKET/MALL/DINING/ALL';
COMMENT ON COLUMN promotion_coupon_template.coupon_type IS '券类型：AMOUNT 立减券，PERCENT 折扣券，FREIGHT 运费券，GIFT 赠品券';
COMMENT ON COLUMN promotion_coupon_template.status IS '模板状态：DRAFT 草稿，ENABLED 启用，DISABLED 停用，EXPIRED 过期';
COMMENT ON COLUMN promotion_coupon_template.threshold_amount_cent IS '使用门槛金额，单位分';
COMMENT ON COLUMN promotion_coupon_template.discount_amount_cent IS '券优惠金额，单位分';
COMMENT ON COLUMN promotion_coupon_template.discount_percent IS '券折扣百分比';
COMMENT ON COLUMN promotion_coupon_template.max_discount_cent IS '最大优惠金额，单位分';
COMMENT ON COLUMN promotion_coupon_template.target_scope IS '适用范围：ORDER/ITEM/CATEGORY/BRAND/FREIGHT';
COMMENT ON COLUMN promotion_coupon_template.target_ids IS '适用目标 ID 列表，JSON 数组或对象';
COMMENT ON COLUMN promotion_coupon_template.mutual_group_code IS '券互斥组编码';
COMMENT ON COLUMN promotion_coupon_template.stack_mode IS '叠加模式：STACKABLE 可叠加，EXCLUSIVE 不可叠加';
COMMENT ON COLUMN promotion_coupon_template.holiday_available IS '节假日是否可用：TRUE 可用，FALSE 节假日不允许使用该券';
COMMENT ON COLUMN promotion_coupon_template.issue_start_at IS '发券开始时间';
COMMENT ON COLUMN promotion_coupon_template.issue_end_at IS '发券结束时间';
COMMENT ON COLUMN promotion_coupon_template.valid_start_at IS '券有效期开始时间';
COMMENT ON COLUMN promotion_coupon_template.valid_end_at IS '券有效期结束时间';
COMMENT ON COLUMN promotion_coupon_template.total_stock IS '券模板总库存';
COMMENT ON COLUMN promotion_coupon_template.issued_stock IS '已发券数量';
COMMENT ON COLUMN promotion_coupon_template.used_stock IS '已核销数量';
COMMENT ON COLUMN promotion_coupon_template.per_user_limit IS '单用户领取限制';
COMMENT ON COLUMN promotion_coupon_template.description IS '模板描述';
COMMENT ON COLUMN promotion_coupon_template.created_by IS '创建人';
COMMENT ON COLUMN promotion_coupon_template.updated_by IS '最后更新人';
COMMENT ON COLUMN promotion_coupon_template.created_at IS '创建时间';
COMMENT ON COLUMN promotion_coupon_template.updated_at IS '更新时间';
COMMENT ON COLUMN promotion_coupon_template.deleted IS '逻辑删除标识';
COMMENT ON COLUMN promotion_coupon_template.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_coupon_template_scene_status
    ON promotion_coupon_template (scene_type, status, valid_start_at, valid_end_at);
CREATE INDEX IF NOT EXISTS idx_coupon_template_mutual_group
    ON promotion_coupon_template (mutual_group_code);

CREATE TABLE IF NOT EXISTS promotion_member_coupon (
    id BIGSERIAL PRIMARY KEY,
    coupon_no VARCHAR(64) NOT NULL UNIQUE,
    template_no VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    scene_type VARCHAR(32) NOT NULL,
    coupon_status VARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    lock_snapshot_no VARCHAR(64),
    lock_order_no VARCHAR(64),
    used_order_no VARCHAR(64),
    issued_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_at TIMESTAMPTZ,
    used_at TIMESTAMPTZ,
    expired_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE promotion_member_coupon IS '用户优惠券实例表，记录券可用、锁定、核销、过期状态';
COMMENT ON COLUMN promotion_member_coupon.id IS '自增主键';
COMMENT ON COLUMN promotion_member_coupon.coupon_no IS '用户券实例编号，全局唯一';
COMMENT ON COLUMN promotion_member_coupon.template_no IS '券模板编号';
COMMENT ON COLUMN promotion_member_coupon.user_id IS '用户 ID 或会员 UUID';
COMMENT ON COLUMN promotion_member_coupon.scene_type IS '券适用场景';
COMMENT ON COLUMN promotion_member_coupon.coupon_status IS '券状态：AVAILABLE 可用，LOCKED 锁定，USED 已使用，EXPIRED 已过期';
COMMENT ON COLUMN promotion_member_coupon.lock_snapshot_no IS '锁定该券的促销快照号';
COMMENT ON COLUMN promotion_member_coupon.lock_order_no IS '锁定该券的订单号';
COMMENT ON COLUMN promotion_member_coupon.used_order_no IS '核销该券的订单号';
COMMENT ON COLUMN promotion_member_coupon.issued_at IS '发券时间';
COMMENT ON COLUMN promotion_member_coupon.locked_at IS '锁定时间';
COMMENT ON COLUMN promotion_member_coupon.used_at IS '核销时间';
COMMENT ON COLUMN promotion_member_coupon.expired_at IS '过期时间';
COMMENT ON COLUMN promotion_member_coupon.created_at IS '创建时间';
COMMENT ON COLUMN promotion_member_coupon.updated_at IS '更新时间';
COMMENT ON COLUMN promotion_member_coupon.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_member_coupon_user_scene_status
    ON promotion_member_coupon (user_id, scene_type, coupon_status);
CREATE INDEX IF NOT EXISTS idx_member_coupon_template
    ON promotion_member_coupon (template_no);
CREATE INDEX IF NOT EXISTS idx_member_coupon_lock_snapshot
    ON promotion_member_coupon (lock_snapshot_no);

CREATE TABLE IF NOT EXISTS promotion_snapshot (
    id BIGSERIAL PRIMARY KEY,
    snapshot_no VARCHAR(64) NOT NULL UNIQUE,
    quote_snapshot_no VARCHAR(64),
    order_no VARCHAR(64),
    user_id VARCHAR(64) NOT NULL,
    scene_type VARCHAR(32) NOT NULL,
    snapshot_status VARCHAR(32) NOT NULL,
    original_amount_cent BIGINT NOT NULL,
    freight_amount_cent BIGINT NOT NULL DEFAULT 0,
    discount_amount_cent BIGINT NOT NULL,
    freight_discount_cent BIGINT NOT NULL DEFAULT 0,
    payable_amount_cent BIGINT NOT NULL,
    selected_coupon_nos JSONB,
    applied_discounts JSONB,
    item_allocations JSONB,
    mutual_exclusion_payload JSONB,
    request_payload JSONB,
    response_payload JSONB,
    expires_at TIMESTAMPTZ,
    locked_at TIMESTAMPTZ,
    used_at TIMESTAMPTZ,
    released_at TIMESTAMPTZ,
    release_reason VARCHAR(256),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_promotion_snapshot_amount CHECK (
        original_amount_cent >= 0
        AND freight_amount_cent >= 0
        AND discount_amount_cent >= 0
        AND freight_discount_cent >= 0
        AND payable_amount_cent >= 0
    )
);

COMMENT ON TABLE promotion_snapshot IS '促销快照表，保存试算、锁定、核销、释放的完整上下文';
COMMENT ON COLUMN promotion_snapshot.id IS '自增主键';
COMMENT ON COLUMN promotion_snapshot.snapshot_no IS '促销快照号，全局唯一';
COMMENT ON COLUMN promotion_snapshot.quote_snapshot_no IS '试算快照号，锁定快照关联原试算';
COMMENT ON COLUMN promotion_snapshot.order_no IS '订单号，下单锁定后写入';
COMMENT ON COLUMN promotion_snapshot.user_id IS '用户 ID 或会员 UUID';
COMMENT ON COLUMN promotion_snapshot.scene_type IS '业务场景';
COMMENT ON COLUMN promotion_snapshot.snapshot_status IS '快照状态：QUOTED 试算，LOCKED 锁定，USED 已核销，RELEASED 已释放';
COMMENT ON COLUMN promotion_snapshot.original_amount_cent IS '商品、票项或菜品原始总金额，单位分';
COMMENT ON COLUMN promotion_snapshot.freight_amount_cent IS '运费或配送费原始金额，单位分';
COMMENT ON COLUMN promotion_snapshot.discount_amount_cent IS '总优惠金额，含运费优惠，单位分';
COMMENT ON COLUMN promotion_snapshot.freight_discount_cent IS '运费或配送费优惠金额，单位分';
COMMENT ON COLUMN promotion_snapshot.payable_amount_cent IS '最终应付金额，单位分';
COMMENT ON COLUMN promotion_snapshot.selected_coupon_nos IS '用户选择或系统推荐使用的优惠券号 JSON';
COMMENT ON COLUMN promotion_snapshot.applied_discounts IS '命中的优惠明细 JSON';
COMMENT ON COLUMN promotion_snapshot.item_allocations IS '优惠分摊明细 JSON';
COMMENT ON COLUMN promotion_snapshot.mutual_exclusion_payload IS '互斥过滤过程和被剔除优惠 JSON';
COMMENT ON COLUMN promotion_snapshot.request_payload IS '试算或锁定请求原文 JSON';
COMMENT ON COLUMN promotion_snapshot.response_payload IS '试算响应原文 JSON';
COMMENT ON COLUMN promotion_snapshot.expires_at IS '快照过期时间';
COMMENT ON COLUMN promotion_snapshot.locked_at IS '锁定时间';
COMMENT ON COLUMN promotion_snapshot.used_at IS '核销时间';
COMMENT ON COLUMN promotion_snapshot.released_at IS '释放时间';
COMMENT ON COLUMN promotion_snapshot.release_reason IS '释放原因';
COMMENT ON COLUMN promotion_snapshot.created_at IS '创建时间';
COMMENT ON COLUMN promotion_snapshot.updated_at IS '更新时间';
COMMENT ON COLUMN promotion_snapshot.version IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_promotion_snapshot_user_scene
    ON promotion_snapshot (user_id, scene_type, created_at);
CREATE INDEX IF NOT EXISTS idx_promotion_snapshot_order
    ON promotion_snapshot (order_no);
CREATE INDEX IF NOT EXISTS idx_promotion_snapshot_quote
    ON promotion_snapshot (quote_snapshot_no);
CREATE INDEX IF NOT EXISTS idx_promotion_snapshot_status
    ON promotion_snapshot (snapshot_status, expires_at);

CREATE TABLE IF NOT EXISTS promotion_snapshot_detail (
    id BIGSERIAL PRIMARY KEY,
    detail_no VARCHAR(64) NOT NULL UNIQUE,
    snapshot_no VARCHAR(64) NOT NULL,
    line_no VARCHAR(64) NOT NULL,
    item_id VARCHAR(64) NOT NULL,
    item_type VARCHAR(32) NOT NULL,
    item_name VARCHAR(128) NOT NULL,
    category_id VARCHAR(64),
    brand_id VARCHAR(64),
    quantity INTEGER NOT NULL,
    original_amount_cent BIGINT NOT NULL,
    discount_amount_cent BIGINT NOT NULL DEFAULT 0,
    payable_amount_cent BIGINT NOT NULL,
    applied_discount_codes JSONB,
    allocation_payload JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_snapshot_detail_amount CHECK (
        quantity > 0
        AND original_amount_cent >= 0
        AND discount_amount_cent >= 0
        AND payable_amount_cent >= 0
    )
);

COMMENT ON TABLE promotion_snapshot_detail IS '促销快照明细表，按商品、票项、菜品记录优惠分摊结果';
COMMENT ON COLUMN promotion_snapshot_detail.id IS '自增主键';
COMMENT ON COLUMN promotion_snapshot_detail.detail_no IS '快照明细编号，全局唯一';
COMMENT ON COLUMN promotion_snapshot_detail.snapshot_no IS '促销快照号';
COMMENT ON COLUMN promotion_snapshot_detail.line_no IS '订单或购物车行号';
COMMENT ON COLUMN promotion_snapshot_detail.item_id IS '票种、SKU 或菜品 ID';
COMMENT ON COLUMN promotion_snapshot_detail.item_type IS '明细类型：TICKET/SKU/DISH';
COMMENT ON COLUMN promotion_snapshot_detail.item_name IS '明细名称';
COMMENT ON COLUMN promotion_snapshot_detail.category_id IS '类目 ID';
COMMENT ON COLUMN promotion_snapshot_detail.brand_id IS '品牌 ID';
COMMENT ON COLUMN promotion_snapshot_detail.quantity IS '购买数量';
COMMENT ON COLUMN promotion_snapshot_detail.original_amount_cent IS '明细原始金额，单位分';
COMMENT ON COLUMN promotion_snapshot_detail.discount_amount_cent IS '明细分摊优惠金额，单位分';
COMMENT ON COLUMN promotion_snapshot_detail.payable_amount_cent IS '明细优惠后应付金额，单位分';
COMMENT ON COLUMN promotion_snapshot_detail.applied_discount_codes IS '影响该明细的优惠编码 JSON';
COMMENT ON COLUMN promotion_snapshot_detail.allocation_payload IS '优惠分摊扩展信息 JSON';
COMMENT ON COLUMN promotion_snapshot_detail.created_at IS '创建时间';

CREATE INDEX IF NOT EXISTS idx_snapshot_detail_snapshot
    ON promotion_snapshot_detail (snapshot_no);
CREATE INDEX IF NOT EXISTS idx_snapshot_detail_item
    ON promotion_snapshot_detail (item_id);

CREATE TABLE IF NOT EXISTS promotion_budget_log (
    id BIGSERIAL PRIMARY KEY,
    log_no VARCHAR(64) NOT NULL UNIQUE,
    activity_no VARCHAR(64),
    coupon_no VARCHAR(64),
    snapshot_no VARCHAR(64) NOT NULL,
    order_no VARCHAR(64),
    user_id VARCHAR(64) NOT NULL,
    change_type VARCHAR(32) NOT NULL,
    amount_cent BIGINT NOT NULL DEFAULT 0,
    quantity INTEGER NOT NULL DEFAULT 0,
    before_amount_cent BIGINT,
    after_amount_cent BIGINT,
    before_quantity INTEGER,
    after_quantity INTEGER,
    remark VARCHAR(256),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE promotion_budget_log IS '促销预算、库存和使用次数变更流水';
COMMENT ON COLUMN promotion_budget_log.id IS '自增主键';
COMMENT ON COLUMN promotion_budget_log.log_no IS '流水编号，全局唯一';
COMMENT ON COLUMN promotion_budget_log.activity_no IS '活动编号';
COMMENT ON COLUMN promotion_budget_log.coupon_no IS '优惠券号';
COMMENT ON COLUMN promotion_budget_log.snapshot_no IS '促销快照号';
COMMENT ON COLUMN promotion_budget_log.order_no IS '订单号';
COMMENT ON COLUMN promotion_budget_log.user_id IS '用户 ID 或会员 UUID';
COMMENT ON COLUMN promotion_budget_log.change_type IS '变更类型：LOCK 锁定，CONFIRM 核销，RELEASE 释放，ROLLBACK 回滚';
COMMENT ON COLUMN promotion_budget_log.amount_cent IS '本次变更金额，单位分';
COMMENT ON COLUMN promotion_budget_log.quantity IS '本次变更数量';
COMMENT ON COLUMN promotion_budget_log.before_amount_cent IS '变更前预算金额，单位分';
COMMENT ON COLUMN promotion_budget_log.after_amount_cent IS '变更后预算金额，单位分';
COMMENT ON COLUMN promotion_budget_log.before_quantity IS '变更前库存或次数';
COMMENT ON COLUMN promotion_budget_log.after_quantity IS '变更后库存或次数';
COMMENT ON COLUMN promotion_budget_log.remark IS '流水备注';
COMMENT ON COLUMN promotion_budget_log.created_at IS '创建时间';

CREATE INDEX IF NOT EXISTS idx_budget_log_activity
    ON promotion_budget_log (activity_no, created_at);
CREATE INDEX IF NOT EXISTS idx_budget_log_coupon
    ON promotion_budget_log (coupon_no, created_at);
CREATE INDEX IF NOT EXISTS idx_budget_log_snapshot
    ON promotion_budget_log (snapshot_no);
