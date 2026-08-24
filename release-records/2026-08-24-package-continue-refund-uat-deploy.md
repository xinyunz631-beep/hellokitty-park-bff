# 套餐部分退后继续退剩余子项 UAT 发布

- 日期：2026-08-24
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`
- Jenkins 已停，本轮用本地打包 + scp + supervisor / 静态切包发布

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `494dee2c`
- 前端仓库：`hkp-admin`，分支 `uat`，提交 `0792877`
- 模块：`order`、`hkp-admin`

## 本次变更

- `PART_REFUNDED` 且仍有未核销未退套餐子项时，允许继续申请人工退款。
- 剩余实付为 0 时允许 `amountCent=0`，只作废/关闭剩余子项，不打支付退款。
- 控制台详情底部在部分退或仍有可退子项时继续露出「人工退款申请」。

## 产物

- order jar SHA-256：`b8ee6815a2658a3f6b2d349b606ae84b7b1f8057c1d70dae9f9a945aecc59089`
- 前端 `dist.zip` SHA-256：`f38cc396dec2d29a8bb9a294e018f014324d60bd776eb6f9b1fbc34745326da8`
- 发布目录：`/opt/hellokitty-park/static/hkp-admin/releases/44-manual-0792877`
- 当前软链：`/opt/hellokitty-park/static/hkp-admin/current` → `44-manual-0792877`
- 上一版：`43-manual-c34926e`
- 主资源：`umi.e6d49844.js` / `p__order__index.aaa17415.async.js`
- 打包说明：UAT 运行 Java 21，order jar 用 `-Djava.version=21` 重打，class major=65

## 验证证据

- 现网 order jar SHA 与本地 Java 21 包一致，含 `hasRefundableUnusedItems`。
- Supervisor：`hellokitty-order` `RUNNING`，健康检查 `UP`。
- `https://hellokitty-uat.yoursite.xin/admin/` HTTP 200，index 主资源为 `umi.e6d49844.js`。
- `p__order__index.aaa17415.async.js` HTTP 200。
- 可刷新 `TKT20260824175222624S7222A`，底部应重新出现「人工退款申请」。
- 未操作 `prod` 分支，未启动 Jenkins。

## 回滚

```bash
sudo cp -p /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar.bak.20260824-2353-494dee2c \
  /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar
sudo supervisorctl restart hellokitty-order
sudo ln -sfn /opt/hellokitty-park/static/hkp-admin/releases/43-manual-c34926e /opt/hellokitty-park/static/hkp-admin/current
sudo nginx -t && sudo systemctl reload nginx
```
