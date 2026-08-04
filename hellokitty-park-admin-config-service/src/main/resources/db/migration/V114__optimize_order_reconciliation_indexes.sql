-- 财务对账按支付时间筛选时避免 park_order 全表扫描。
CREATE INDEX IF NOT EXISTS idx_park_order_recon_paid_at
    ON park_order (paid_at DESC, order_no)
    WHERE deleted = FALSE
      AND paid_at IS NOT NULL;

COMMENT ON INDEX idx_park_order_recon_paid_at IS '后台财务对账按 paid_at 区间筛选';

-- 退款有效时间表达式索引，配合 COALESCE(completed_at, updated_at, created_at) 条件。
CREATE INDEX IF NOT EXISTS idx_park_order_refund_effective_at
    ON park_order_refund ((COALESCE(completed_at, updated_at, created_at)) DESC, order_no);

COMMENT ON INDEX idx_park_order_refund_effective_at IS '后台财务对账按退款完成/更新时间筛选';
