-- 年卡赠送人按身份证匹配可见订单：member_annual_card.holder_id_card 等值查询索引
CREATE INDEX IF NOT EXISTS idx_member_annual_card_holder_id_card
    ON member_annual_card (holder_id_card)
    WHERE deleted = FALSE;
