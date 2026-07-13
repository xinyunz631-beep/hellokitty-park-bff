package com.example.hellokitty.thirdparty.repository;

/**
 * POS 礼品券深大退单的单调业务阶段。
 */
public enum PosShendaRefundStage {

    PENDING(0),
    PENDING_COMPENSATION(1),
    SHENDA_CONFIRMED(2),
    COUPON_RETURNED(3),
    COMPLETED(4);

    private final int rank;

    PosShendaRefundStage(int rank) {
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }

    public boolean canAdvanceTo(PosShendaRefundStage target) {
        return target != null && rank <= target.rank;
    }
}
