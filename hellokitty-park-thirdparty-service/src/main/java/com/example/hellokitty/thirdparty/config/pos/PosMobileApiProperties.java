package com.example.hellokitty.thirdparty.config.pos;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * POS 旧 CRM mobileapi 兼容接口配置。
 */
@ConfigurationProperties(prefix = "hellokitty.thirdparty.pos-mobile-api")
public class PosMobileApiProperties {

    /**
     * 是否启用 POS 旧 mobileapi 兼容入口。
     */
    private boolean enabled;

    /**
     * POS 登录用户名。
     */
    private String username;

    /**
     * POS 登录密码的 SHA-256 小写十六进制摘要。
     */
    private String passwordSha256;

    /**
     * externalLoginKey 有效期。
     */
    private Duration tokenTtl = Duration.ofMinutes(30);

    /**
     * 是否兼容 POS 本地负数退单、HTTP 仍上送正数量的历史行为。
     */
    private boolean positiveQuantityReturnCompatibilityEnabled = true;

    /**
     * 正数量退单只匹配该时间窗口内的原销售单。
     */
    private Duration positiveQuantityReturnWindow = Duration.ofMinutes(5);

    /**
     * 正数量退单流水格式，第一组为终端批次，第二组为流水序号。
     */
    private String positiveQuantityReturnBillPattern = "^(CYPOS-[0-9]{14})([0-9]{2})$";

    /**
     * 退单与原销售单允许的最大流水序号间隔。
     */
    private int positiveQuantityReturnMaxBillGap = 2;

    /**
     * 正数量退单首次失败后，收银员换单号重试允许匹配同一原单的窗口；置 0 关闭重试续退。
     */
    private Duration positiveQuantityReturnRetryWindow = Duration.ofHours(24);

    /**
     * POS 餐饮券深大上报默认场所编码。
     */
    private String shendaLocationCode = "";

    /**
     * POS 餐饮券深大上报默认仓库编码。
     */
    private String shendaStorageCode = "";

    /**
     * 是否定时续跑 POS 深大礼品券退单任务。
     */
    private boolean shendaRefundRetryEnabled = true;

    /**
     * 单次扫描任务数。
     */
    private int shendaRefundRetryBatchSize = 20;

    /**
     * 双实例任务执行租约。
     */
    private Duration shendaRefundRetryLeaseDuration = Duration.ofMinutes(2);

    /**
     * 自动重试上限。
     */
    private int shendaRefundRetryMaxAttempts = 8;

    /**
     * 首次失败后的重试间隔。
     */
    private Duration shendaRefundRetryInitialBackoff = Duration.ofMinutes(1);

    /**
     * 指数退避最大间隔。
     */
    private Duration shendaRefundRetryMaxBackoff = Duration.ofHours(1);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordSha256() {
        return passwordSha256;
    }

    public void setPasswordSha256(String passwordSha256) {
        this.passwordSha256 = passwordSha256;
    }

    public Duration getTokenTtl() {
        return tokenTtl;
    }

    public void setTokenTtl(Duration tokenTtl) {
        this.tokenTtl = tokenTtl;
    }

    public boolean isPositiveQuantityReturnCompatibilityEnabled() {
        return positiveQuantityReturnCompatibilityEnabled;
    }

    public void setPositiveQuantityReturnCompatibilityEnabled(boolean enabled) {
        this.positiveQuantityReturnCompatibilityEnabled = enabled;
    }

    public Duration getPositiveQuantityReturnWindow() {
        return positiveQuantityReturnWindow;
    }

    public void setPositiveQuantityReturnWindow(Duration positiveQuantityReturnWindow) {
        this.positiveQuantityReturnWindow = positiveQuantityReturnWindow;
    }

    public String getPositiveQuantityReturnBillPattern() {
        return positiveQuantityReturnBillPattern;
    }

    public void setPositiveQuantityReturnBillPattern(String positiveQuantityReturnBillPattern) {
        this.positiveQuantityReturnBillPattern = positiveQuantityReturnBillPattern;
    }

    public int getPositiveQuantityReturnMaxBillGap() {
        return positiveQuantityReturnMaxBillGap;
    }

    public void setPositiveQuantityReturnMaxBillGap(int positiveQuantityReturnMaxBillGap) {
        this.positiveQuantityReturnMaxBillGap = positiveQuantityReturnMaxBillGap;
    }

    public Duration getPositiveQuantityReturnRetryWindow() {
        return positiveQuantityReturnRetryWindow;
    }

    public void setPositiveQuantityReturnRetryWindow(Duration positiveQuantityReturnRetryWindow) {
        this.positiveQuantityReturnRetryWindow = positiveQuantityReturnRetryWindow;
    }

    public String getShendaLocationCode() {
        return shendaLocationCode;
    }

    public void setShendaLocationCode(String shendaLocationCode) {
        this.shendaLocationCode = shendaLocationCode;
    }

    public String getShendaStorageCode() {
        return shendaStorageCode;
    }

    public void setShendaStorageCode(String shendaStorageCode) {
        this.shendaStorageCode = shendaStorageCode;
    }

    public boolean isShendaRefundRetryEnabled() {
        return shendaRefundRetryEnabled;
    }

    public void setShendaRefundRetryEnabled(boolean shendaRefundRetryEnabled) {
        this.shendaRefundRetryEnabled = shendaRefundRetryEnabled;
    }

    public int getShendaRefundRetryBatchSize() {
        return shendaRefundRetryBatchSize;
    }

    public void setShendaRefundRetryBatchSize(int shendaRefundRetryBatchSize) {
        this.shendaRefundRetryBatchSize = shendaRefundRetryBatchSize;
    }

    public Duration getShendaRefundRetryLeaseDuration() {
        return shendaRefundRetryLeaseDuration;
    }

    public void setShendaRefundRetryLeaseDuration(Duration shendaRefundRetryLeaseDuration) {
        this.shendaRefundRetryLeaseDuration = shendaRefundRetryLeaseDuration;
    }

    public int getShendaRefundRetryMaxAttempts() {
        return shendaRefundRetryMaxAttempts;
    }

    public void setShendaRefundRetryMaxAttempts(int shendaRefundRetryMaxAttempts) {
        this.shendaRefundRetryMaxAttempts = shendaRefundRetryMaxAttempts;
    }

    public Duration getShendaRefundRetryInitialBackoff() {
        return shendaRefundRetryInitialBackoff;
    }

    public void setShendaRefundRetryInitialBackoff(Duration shendaRefundRetryInitialBackoff) {
        this.shendaRefundRetryInitialBackoff = shendaRefundRetryInitialBackoff;
    }

    public Duration getShendaRefundRetryMaxBackoff() {
        return shendaRefundRetryMaxBackoff;
    }

    public void setShendaRefundRetryMaxBackoff(Duration shendaRefundRetryMaxBackoff) {
        this.shendaRefundRetryMaxBackoff = shendaRefundRetryMaxBackoff;
    }

    /**
     * 小票合计回原价的兑换券模板白名单。
     * 白名单内礼品券对外回原价行金额；白名单外（如新人礼小礼物）保持 itemAmount=0
     * 的 0 元收款口径，避免旧 POS 按 itemAmount 收款卡死。置空即全部回退 0 元口径。
     * 只保留城堡餐厅：餐饮 POS 以"现金抵扣券"支付方式按行金额结账，回原价可正常兑换；
     * 亲子旅拍走零售 POS，付款/退款页直接按 itemAmount 收退现金，回原价后 298 元兑换
     * 和退货都无法完成（2026-09-05 生产复现），故不列入白名单。
     */
    private java.util.List<String> receiptOriginalAmountCouponTemplates = java.util.List.of(
            "HKP-PKG-1088-DINING-CASTLE"
    );

    public java.util.List<String> getReceiptOriginalAmountCouponTemplates() {
        return receiptOriginalAmountCouponTemplates;
    }

    public void setReceiptOriginalAmountCouponTemplates(java.util.List<String> receiptOriginalAmountCouponTemplates) {
        this.receiptOriginalAmountCouponTemplates = receiptOriginalAmountCouponTemplates;
    }

    /**
     * 深大上报码表：商品编码 → locationCode|storageCode。
     * 命中码表的兑换商品按映射上报（营业数据挂对应点位、库存扣对应仓库）；
     * 未命中的沿用 POS 门店编码透传的既有逻辑。全量码表后续按黄强提供的
     * locationcode/storagecode 编号表逐个补充，置空即回到透传。
     */
    private java.util.Map<String, String> shendaGoodsLocationMapping = java.util.Map.of(
            "20100073929", "002001|002001"
    );

    public java.util.Map<String, String> getShendaGoodsLocationMapping() {
        return shendaGoodsLocationMapping;
    }

    public void setShendaGoodsLocationMapping(java.util.Map<String, String> shendaGoodsLocationMapping) {
        this.shendaGoodsLocationMapping = shendaGoodsLocationMapping;
    }
}
