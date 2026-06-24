INSERT INTO admin_marketing_coupon_code (
    record_id,
    title,
    publish_status,
    status,
    payload,
    operator_name,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
) VALUES
    (
        'code_member_family_available_001',
        '亲子套票满减券',
        'published',
        'claimed',
        $json$
        {
          "codeRecordId": "code_member_family_available_001",
          "codeType": "self",
          "couponNo": "FAMILY-20-900001",
          "couponPassword": "KTY001",
          "couponTemplateId": "coupon_family_001",
          "couponTemplateName": "亲子套票满减券",
          "couponType": "amount",
          "batchId": "batch_family_center_001",
          "batchTitle": "亲子套票满减券",
          "memberNo": "M202606030001",
          "memberName": "林清禾",
          "memberPhone": "138****8621",
          "issueSource": "activity",
          "activityId": "claim_family_center_001",
          "issueSceneName": "领券中心亲子套票券",
          "codeStatus": "claimed",
          "claimAt": "2026-06-01 09:20",
          "expiredAt": "2026-06-30 22:00",
          "refundReturnStatus": "none",
          "importBatchNo": "GEN_SELF_20260601",
          "syncStatus": "synced",
          "riskTags": [],
          "operationRecords": [
            {
              "recordId": "code_member_family_available_001_1",
              "action": "generate",
              "operator": "市场运营",
              "operatedAt": "2026-06-01 09:12",
              "remark": "系统生成自有券码"
            },
            {
              "recordId": "code_member_family_available_001_2",
              "action": "claim",
              "operator": "会员自助领取",
              "operatedAt": "2026-06-01 09:20",
              "remark": "领券中心领取"
            }
          ],
          "publishStatus": "published",
          "operator": "市场运营",
          "updatedAt": "2026-06-01 09:20"
        }
        $json$::jsonb,
        '市场运营',
        'ops-seed',
        'ops-seed',
        '2026-06-01 09:20+08',
        '2026-06-01 09:20+08',
        FALSE,
        0
    ),
    (
        'code_member_birthday_used_001',
        '生日餐饮礼券',
        'published',
        'redeemed',
        $json$
        {
          "codeRecordId": "code_member_birthday_used_001",
          "codeType": "self",
          "couponNo": "BDAY-FOOD-000086",
          "couponTemplateId": "coupon_birthday_food",
          "couponTemplateName": "生日餐饮礼券",
          "couponType": "voucher",
          "batchId": "batch_birthday_gold_001",
          "batchTitle": "高级会员生日礼券",
          "memberNo": "M202606030001",
          "memberName": "林清禾",
          "memberPhone": "138****8621",
          "issueSource": "activity",
          "activityId": "claim_birthday_gold_001",
          "issueSceneName": "生日礼自动发券",
          "codeStatus": "redeemed",
          "claimAt": "2026-05-12 10:00",
          "redeemedAt": "2026-05-20 18:30",
          "expiredAt": "2026-06-12 23:59",
          "orderNo": "DINING202605200128",
          "businessType": "dining",
          "storeName": "梦幻餐厅",
          "operatorName": "收银员唐糖",
          "refundReturnStatus": "none",
          "syncStatus": "synced",
          "riskTags": [],
          "operationRecords": [
            {
              "recordId": "code_member_birthday_used_001_1",
              "action": "claim",
              "operator": "生日礼任务",
              "operatedAt": "2026-05-12 10:00",
              "remark": "会员生日礼自动发券"
            },
            {
              "recordId": "code_member_birthday_used_001_2",
              "action": "redeem",
              "operator": "收银员唐糖",
              "operatedAt": "2026-05-20 18:30",
              "orderNo": "DINING202605200128",
              "storeName": "梦幻餐厅"
            }
          ],
          "publishStatus": "published",
          "operator": "会员运营",
          "updatedAt": "2026-05-20 18:30"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-05-12 10:00+08',
        '2026-05-20 18:30+08',
        FALSE,
        0
    ),
    (
        'code_member_mall_expired_086',
        '商城优惠券',
        'published',
        'expired',
        $json$
        {
          "codeRecordId": "code_member_mall_expired_086",
          "codeType": "self",
          "couponNo": "MALL-20-000086",
          "couponTemplateId": "coupon_mall_20",
          "couponTemplateName": "商城优惠券",
          "couponType": "amount",
          "batchId": "batch_mall_recall_001",
          "batchTitle": "商城优惠券",
          "memberNo": "M202605020086",
          "memberName": "周予安",
          "memberPhone": "136****1904",
          "issueSource": "task",
          "issueTaskId": "issue_mall_recall_001",
          "issueSceneName": "商城客群唤醒发券",
          "codeStatus": "expired",
          "claimAt": "2026-05-01 09:30",
          "expiredAt": "2026-05-31 23:59",
          "refundReturnStatus": "none",
          "syncStatus": "synced",
          "riskTags": ["已过期"],
          "operationRecords": [
            {
              "recordId": "code_member_mall_expired_086_1",
              "action": "claim",
              "operator": "定向发券任务",
              "operatedAt": "2026-05-01 09:30",
              "remark": "商城客群唤醒发券"
            }
          ],
          "publishStatus": "published",
          "operator": "会员运营",
          "updatedAt": "2026-05-31 23:59"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-05-01 09:30+08',
        '2026-05-31 23:59+08',
        FALSE,
        0
    ),
    (
        'code_family_000391',
        '亲子套票满减券',
        'published',
        'redeemed',
        $json$
        {
          "codeRecordId": "code_family_000391",
          "codeType": "self",
          "couponNo": "FAMILY-20-000391",
          "couponPassword": "KTY391",
          "couponTemplateId": "coupon_family_001",
          "couponTemplateName": "亲子套票满减券",
          "couponType": "amount",
          "batchId": "batch_family_center_001",
          "batchTitle": "亲子套票满减券",
          "memberNo": "MBR202600391",
          "memberName": "周予安",
          "memberPhone": "136****1904",
          "issueSource": "activity",
          "activityId": "claim_family_center_001",
          "issueSceneName": "领券中心亲子套票券",
          "codeStatus": "redeemed",
          "claimAt": "2026-06-02 09:31",
          "lockedAt": "2026-06-03 10:10",
          "redeemedAt": "2026-06-03 10:12",
          "expiredAt": "2026-06-30 22:00",
          "orderNo": "ORD202606030001",
          "businessType": "ticket",
          "storeName": "乐园售票中心",
          "posTerminalId": "POS-TICKET-01",
          "deviceId": "SCAN-GATE-02",
          "operatorName": "闸机核销员A",
          "refundReturnStatus": "none",
          "importBatchNo": "GEN_SELF_20260601",
          "syncStatus": "synced",
          "riskTags": [],
          "operationRecords": [
            {
              "recordId": "code_record_000391_1",
              "action": "generate",
              "operator": "市场运营",
              "operatedAt": "2026-06-01 09:12",
              "remark": "系统生成自有券码"
            },
            {
              "recordId": "code_record_000391_2",
              "action": "claim",
              "operator": "会员自助领取",
              "operatedAt": "2026-06-02 09:31",
              "remark": "领券中心领取"
            },
            {
              "recordId": "code_record_000391_3",
              "action": "redeem",
              "operator": "闸机核销员A",
              "operatedAt": "2026-06-03 10:12",
              "orderNo": "ORD202606030001",
              "storeName": "乐园售票中心"
            }
          ],
          "publishStatus": "published",
          "operator": "市场运营",
          "updatedAt": "2026-06-03 10:12"
        }
        $json$::jsonb,
        '市场运营',
        'ops-seed',
        'ops-seed',
        '2026-06-02 09:31+08',
        '2026-06-03 10:12+08',
        FALSE,
        0
    ),
    (
        'code_family_000527',
        '亲子套票满减券',
        'published',
        'returned',
        $json$
        {
          "codeRecordId": "code_family_000527",
          "codeType": "self",
          "couponNo": "FAMILY-20-000527",
          "couponPassword": "KTY527",
          "couponTemplateId": "coupon_family_001",
          "couponTemplateName": "亲子套票满减券",
          "couponType": "amount",
          "batchId": "batch_family_center_001",
          "batchTitle": "亲子套票满减券",
          "memberNo": "MBR202600527",
          "memberName": "林夏",
          "memberPhone": "138****8621",
          "issueSource": "task",
          "issueSceneName": "沉睡亲子会员唤醒发券",
          "codeStatus": "returned",
          "claimAt": "2026-06-04 10:51",
          "redeemedAt": "2026-06-04 12:04",
          "expiredAt": "2026-06-30 22:00",
          "orderNo": "ORD202606030014",
          "businessType": "mall",
          "storeName": "城堡纪念品店",
          "posTerminalId": "POS-MALL-03",
          "deviceId": "CASHIER-SCAN-03",
          "operatorName": "收银员林沐",
          "refundReturnStatus": "returned",
          "importBatchNo": "IMPORT_SELF_20260601",
          "importFileName": "family-coupon-self-20260601.xlsx",
          "syncStatus": "synced",
          "riskTags": ["退款返还"],
          "operationRecords": [
            {
              "recordId": "code_record_000527_1",
              "action": "claim",
              "operator": "CRM运营",
              "operatedAt": "2026-06-04 10:51",
              "remark": "导入人群包发券"
            },
            {
              "recordId": "code_record_000527_2",
              "action": "redeem",
              "operator": "收银员林沐",
              "operatedAt": "2026-06-04 12:04",
              "orderNo": "ORD202606030014",
              "storeName": "城堡纪念品店"
            },
            {
              "recordId": "code_record_000527_3",
              "action": "refundReturn",
              "operator": "售后系统",
              "operatedAt": "2026-06-04 14:16",
              "orderNo": "ORD202606030014",
              "remark": "整单退款返还券权益"
            }
          ],
          "publishStatus": "published",
          "operator": "CRM运营",
          "updatedAt": "2026-06-04 14:16"
        }
        $json$::jsonb,
        'CRM运营',
        'ops-seed',
        'ops-seed',
        '2026-06-04 10:51+08',
        '2026-06-04 14:16+08',
        FALSE,
        0
    ),
    (
        'code_family_000816',
        '亲子套票满减券',
        'published',
        'locked',
        $json$
        {
          "codeRecordId": "code_family_000816",
          "codeType": "self",
          "couponNo": "FAMILY-20-000816",
          "couponPassword": "KTY816",
          "couponTemplateId": "coupon_family_001",
          "couponTemplateName": "亲子套票满减券",
          "couponType": "amount",
          "batchId": "batch_family_center_001",
          "batchTitle": "亲子套票满减券",
          "memberNo": "MBR202600816",
          "memberName": "顾念",
          "memberPhone": "137****0816",
          "issueSource": "activity",
          "activityId": "claim_family_center_001",
          "issueSceneName": "领券中心亲子套票券",
          "codeStatus": "locked",
          "claimAt": "2026-06-03 12:22",
          "lockedAt": "2026-06-03 12:35",
          "expiredAt": "2026-06-30 22:00",
          "orderNo": "ORD202606030032",
          "businessType": "hotel",
          "storeName": "城堡酒店前台",
          "posTerminalId": "POS-HOTEL-01",
          "deviceId": "FRONTDESK-SCAN-01",
          "operatorName": "酒店前台周礼",
          "refundReturnStatus": "pending",
          "importBatchNo": "IMPORT_SELF_20260601",
          "importFileName": "family-coupon-self-20260601.xlsx",
          "syncStatus": "synced",
          "riskTags": ["锁券超时"],
          "operationRecords": [
            {
              "recordId": "code_record_000816_1",
              "action": "claim",
              "operator": "会员自助领取",
              "operatedAt": "2026-06-03 12:22",
              "remark": "领券中心领取"
            },
            {
              "recordId": "code_record_000816_2",
              "action": "lock",
              "operator": "酒店订单系统",
              "operatedAt": "2026-06-03 12:35",
              "orderNo": "ORD202606030032",
              "storeName": "城堡酒店前台"
            }
          ],
          "publishStatus": "published",
          "operator": "酒店运营",
          "updatedAt": "2026-06-03 12:36"
        }
        $json$::jsonb,
        '酒店运营',
        'ops-seed',
        'ops-seed',
        '2026-06-03 12:22+08',
        '2026-06-03 12:36+08',
        FALSE,
        0
    ),
    (
        'code_family_011236',
        '亲子套票满减券',
        'published',
        'unassigned',
        $json$
        {
          "codeRecordId": "code_family_011236",
          "codeType": "self",
          "couponNo": "FAMILY-20-011236",
          "couponPassword": "KTY236",
          "couponTemplateId": "coupon_family_001",
          "couponTemplateName": "亲子套票满减券",
          "couponType": "amount",
          "batchId": "batch_family_center_001",
          "batchTitle": "亲子套票满减券",
          "issueSource": "batch",
          "issueSceneName": "系统生成自有券码库存",
          "codeStatus": "unassigned",
          "expiredAt": "2026-06-30 22:00",
          "importBatchNo": "GEN_SELF_20260601",
          "syncStatus": "synced",
          "riskTags": [],
          "operationRecords": [
            {
              "recordId": "code_record_011236_1",
              "action": "generate",
              "operator": "市场运营",
              "operatedAt": "2026-06-01 09:12",
              "remark": "系统生成待分配券码"
            }
          ],
          "publishStatus": "published",
          "operator": "市场运营",
          "updatedAt": "2026-06-01 09:12"
        }
        $json$::jsonb,
        '市场运营',
        'ops-seed',
        'ops-seed',
        '2026-06-01 09:12+08',
        '2026-06-01 09:12+08',
        FALSE,
        0
    ),
    (
        'code_third_food_000128',
        '高级会员生日礼券',
        'published',
        'syncFailed',
        $json$
        {
          "codeRecordId": "code_third_food_000128",
          "codeType": "thirdParty",
          "couponNo": "TP-FOOD-000128",
          "couponTemplateId": "coupon_birthday_001",
          "couponTemplateName": "高级会员生日礼券",
          "couponType": "voucher",
          "batchId": "batch_birthday_gold_001",
          "batchTitle": "高级会员生日礼券",
          "providerName": "微信支付代金券",
          "externalCouponNo": "WXCP20260604000128",
          "externalBatchNo": "WX_BATCH_BIRTHDAY_202606",
          "memberNo": "MBR202600072",
          "memberName": "沈一诺",
          "memberPhone": "139****0072",
          "issueSource": "thirdParty",
          "activityId": "claim_birthday_gold_001",
          "issueSceneName": "高级会员生日礼自动发券",
          "codeStatus": "syncFailed",
          "claimAt": "2026-06-04 08:08",
          "expiredAt": "2026-06-30 23:59",
          "refundReturnStatus": "none",
          "syncStatus": "failed",
          "riskTags": ["三方同步失败", "待补偿"],
          "operationRecords": [
            {
              "recordId": "code_record_third_1",
              "action": "claim",
              "operator": "会员运营",
              "operatedAt": "2026-06-04 08:08",
              "remark": "生日礼自动发券"
            },
            {
              "recordId": "code_record_third_2",
              "action": "syncFailed",
              "operator": "系统任务",
              "operatedAt": "2026-06-04 08:09",
              "remark": "微信支付券同步失败，待补偿"
            }
          ],
          "publishStatus": "published",
          "operator": "会员运营",
          "updatedAt": "2026-06-04 08:09"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-06-04 08:08+08',
        '2026-06-04 08:09+08',
        FALSE,
        0
    )
ON CONFLICT (record_id) DO UPDATE SET
    title = EXCLUDED.title,
    publish_status = EXCLUDED.publish_status,
    status = EXCLUDED.status,
    payload = EXCLUDED.payload,
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = admin_marketing_coupon_code.version + 1;

INSERT INTO admin_marketing_budget (
    record_id,
    title,
    publish_status,
    status,
    payload,
    operator_name,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
) VALUES
    (
        'budget_family_001',
        '夏日亲子游园季预算',
        'published',
        'pending',
        $json$
        {
          "budgetId": "budget_family_001",
          "templateId": "coupon_family_001",
          "templateTitle": "亲子套票满减券",
          "batchId": "batch_family_center_001",
          "batchTitle": "领券中心亲子套票券批次",
          "campaignId": "campaign_family_summer",
          "campaignName": "夏日亲子游园季",
          "taskId": "issue_sleeping_parent_001",
          "taskName": "沉睡亲子会员召回发券",
          "activityId": "claim_family_center_001",
          "activityName": "领券中心亲子套票券",
          "relatedSceneNames": ["领券中心", "亲子套票", "沉睡会员召回"],
          "settlementSubject": "乐园票务中心",
          "channels": ["miniProgram", "wechat", "offline"],
          "riskTags": ["退款返还待处理", "亲子套票库存占用"],
          "reconcileStatus": "pending",
          "estimatedDriftAmount": 12000,
          "lastReconcileAt": "2026-06-03 09:40",
          "title": "夏日亲子游园季预算",
          "totalBudgetAmount": 30000000,
          "issuedCount": 12000,
          "claimedCount": 8600,
          "usedCount": 2860,
          "expiredCount": 120,
          "writeOffAmount": 5720000,
          "refundReturnCount": 36,
          "warningThreshold": 80,
          "abnormalCount": 7,
          "lockedCount": 182,
          "returnedAmount": 72000,
          "couponInstances": [
            {
              "couponInstanceId": "instance_family_000391",
              "couponNo": "FAMILY-20-000391",
              "memberNo": "MBR202600391",
              "memberName": "周予安",
              "sourceText": "领券中心",
              "instanceStatus": "redeemed",
              "claimedAt": "2026-06-02 09:31",
              "redeemedAt": "2026-06-03 10:12",
              "orderNo": "ORD202606030001",
              "businessType": "ticket",
              "storeName": "乐园售票中心",
              "refundReturnStatus": "none"
            },
            {
              "couponInstanceId": "instance_family_000527",
              "couponNo": "FAMILY-20-000527",
              "memberNo": "MBR202600527",
              "memberName": "林夏",
              "sourceText": "导入人群包发券",
              "instanceStatus": "returned",
              "claimedAt": "2026-06-04 10:51",
              "redeemedAt": "2026-06-04 12:04",
              "orderNo": "ORD202606030014",
              "businessType": "mall",
              "storeName": "城堡纪念品店",
              "refundReturnStatus": "returned"
            }
          ],
          "writeOffRecords": [
            {
              "writeOffId": "writeoff_family_001",
              "couponNo": "FAMILY-20-000391",
              "memberNo": "MBR202600391",
              "memberName": "周予安",
              "orderNo": "ORD202606030001",
              "businessType": "ticket",
              "writeOffAmount": 2000,
              "storeName": "乐园售票中心",
              "operatorName": "闸机核销员A",
              "writeOffAt": "2026-06-03 10:12",
              "refundReturnStatus": "none"
            }
          ],
          "publishStatus": "published",
          "operator": "市场运营",
          "updatedAt": "2026-06-03 10:18"
        }
        $json$::jsonb,
        '市场运营',
        'ops-seed',
        'ops-seed',
        '2026-06-03 09:40+08',
        '2026-06-03 10:18+08',
        FALSE,
        0
    ),
    (
        'budget_birthday_gold_001',
        '高级会员生日礼预算',
        'published',
        'exception',
        $json$
        {
          "budgetId": "budget_birthday_gold_001",
          "templateId": "coupon_birthday_001",
          "templateTitle": "高级会员生日礼券",
          "batchId": "batch_birthday_gold_001",
          "batchTitle": "高级会员生日礼券自动发放批次",
          "campaignId": "campaign_birthday_gold",
          "campaignName": "高级会员生日礼自动关怀",
          "taskId": "issue_birthday_gold_auto_001",
          "taskName": "高级会员生日礼自动发放",
          "activityId": "claim_birthday_gold_001",
          "activityName": "高级会员生日礼自动领取",
          "relatedSceneNames": ["生日礼", "会员关怀", "自动发券"],
          "settlementSubject": "会员运营中心",
          "channels": ["miniProgram", "wechat", "admin"],
          "riskTags": ["自动任务跳过会员需复核", "月底过期券集中"],
          "reconcileStatus": "exception",
          "estimatedDriftAmount": 36000,
          "lastReconcileAt": "2026-06-04 08:30",
          "title": "高级会员生日礼预算",
          "totalBudgetAmount": 16000000,
          "issuedCount": 3200,
          "claimedCount": 2790,
          "usedCount": 820,
          "expiredCount": 64,
          "writeOffAmount": 1640000,
          "refundReturnCount": 12,
          "warningThreshold": 75,
          "abnormalCount": 5,
          "lockedCount": 90,
          "returnedAmount": 24000,
          "couponInstances": [
            {
              "couponInstanceId": "instance_birthday_000118",
              "couponNo": "BDAY-GOLD-000118",
              "memberNo": "MBR202600118",
              "memberName": "沈知予",
              "sourceText": "生日礼自动发券",
              "instanceStatus": "redeemed",
              "claimedAt": "2026-06-01 00:06",
              "redeemedAt": "2026-06-01 18:28",
              "orderNo": "ORD202606010092",
              "businessType": "dining",
              "storeName": "主题餐厅",
              "refundReturnStatus": "none"
            }
          ],
          "writeOffRecords": [
            {
              "writeOffId": "writeoff_birthday_001",
              "couponNo": "BDAY-GOLD-000118",
              "memberNo": "MBR202600118",
              "memberName": "沈知予",
              "orderNo": "ORD202606010092",
              "businessType": "dining",
              "writeOffAmount": 2000,
              "storeName": "主题餐厅",
              "operatorName": "餐饮收银员叶青",
              "writeOffAt": "2026-06-01 18:28",
              "refundReturnStatus": "none"
            }
          ],
          "publishStatus": "published",
          "operator": "会员运营",
          "updatedAt": "2026-06-04 08:45"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-06-01 00:06+08',
        '2026-06-04 08:45+08',
        FALSE,
        0
    ),
    (
        'budget_hotel_weekday_001',
        '城堡酒店平日折扣预算',
        'published',
        'matched',
        $json$
        {
          "budgetId": "budget_hotel_weekday_001",
          "templateId": "coupon_hotel_weekday_001",
          "templateTitle": "城堡酒店平日折扣券",
          "batchId": "batch_hotel_weekday_001",
          "batchTitle": "酒店平日折扣券批次",
          "activityId": "claim_hotel_weekday_001",
          "activityName": "酒店详情页平日折扣券",
          "taskId": "issue_hotel_weekday_001",
          "taskName": "酒店预订高意向发券",
          "relatedSceneNames": ["酒店详情页", "平日入住", "高意向会员"],
          "settlementSubject": "城堡酒店",
          "channels": ["miniProgram", "ota", "offline"],
          "riskTags": ["OTA映射需每日对账"],
          "reconcileStatus": "matched",
          "estimatedDriftAmount": 0,
          "lastReconcileAt": "2026-06-04 20:10",
          "title": "城堡酒店平日折扣预算",
          "totalBudgetAmount": 18000000,
          "issuedCount": 4600,
          "claimedCount": 3240,
          "usedCount": 920,
          "expiredCount": 38,
          "writeOffAmount": 2760000,
          "refundReturnCount": 8,
          "warningThreshold": 70,
          "abnormalCount": 1,
          "lockedCount": 132,
          "returnedAmount": 18000,
          "couponInstances": [
            {
              "couponInstanceId": "instance_hotel_000088",
              "couponNo": "HOTEL-WEEKDAY-000088",
              "memberNo": "MBR202600088",
              "memberName": "陈星河",
              "sourceText": "酒店详情页领券",
              "instanceStatus": "redeemed",
              "claimedAt": "2026-06-02 15:20",
              "redeemedAt": "2026-06-03 19:42",
              "orderNo": "ORD202606030288",
              "businessType": "hotel",
              "storeName": "城堡酒店前台",
              "refundReturnStatus": "none"
            }
          ],
          "writeOffRecords": [
            {
              "writeOffId": "writeoff_hotel_001",
              "couponNo": "HOTEL-WEEKDAY-000088",
              "memberNo": "MBR202600088",
              "memberName": "陈星河",
              "orderNo": "ORD202606030288",
              "businessType": "hotel",
              "writeOffAmount": 3000,
              "storeName": "城堡酒店前台",
              "operatorName": "酒店前台顾宁",
              "writeOffAt": "2026-06-03 19:42",
              "refundReturnStatus": "none"
            }
          ],
          "publishStatus": "published",
          "operator": "酒店运营",
          "updatedAt": "2026-06-04 20:20"
        }
        $json$::jsonb,
        '酒店运营',
        'ops-seed',
        'ops-seed',
        '2026-06-02 15:20+08',
        '2026-06-04 20:20+08',
        FALSE,
        0
    ),
    (
        'budget_kcoin_goods_001',
        'K币兑换纪念品预算',
        'published',
        'pending',
        $json$
        {
          "budgetId": "budget_kcoin_goods_001",
          "templateId": "coupon_kcoin_goods_001",
          "templateTitle": "K币兑换纪念品券",
          "batchId": "batch_kcoin_goods_001",
          "batchTitle": "K币兑换纪念品券批次",
          "activityId": "claim_kcoin_goods_001",
          "activityName": "K币兑换专区纪念品券",
          "taskId": "issue_kcoin_goods_001",
          "taskName": "K币余额达标发券",
          "relatedSceneNames": ["K币兑换", "会员成长", "纪念品商城"],
          "settlementSubject": "乐园商城",
          "channels": ["miniProgram", "admin"],
          "riskTags": ["K币扣减和券领取需双写对账", "商城库存低水位"],
          "reconcileStatus": "pending",
          "estimatedDriftAmount": 8000,
          "lastReconcileAt": "2026-06-04 18:40",
          "title": "K币兑换纪念品预算",
          "totalBudgetAmount": 12000000,
          "issuedCount": 2800,
          "claimedCount": 1960,
          "usedCount": 640,
          "expiredCount": 22,
          "writeOffAmount": 1280000,
          "refundReturnCount": 5,
          "warningThreshold": 68,
          "abnormalCount": 3,
          "lockedCount": 76,
          "returnedAmount": 10000,
          "couponInstances": [
            {
              "couponInstanceId": "instance_kcoin_000041",
              "couponNo": "KCOIN-GIFT-000041",
              "memberNo": "MBR202600041",
              "memberName": "高予甜",
              "sourceText": "K币兑换专区",
              "instanceStatus": "redeemed",
              "claimedAt": "2026-06-03 10:26",
              "redeemedAt": "2026-06-03 10:41",
              "orderNo": "ORD202606030116",
              "businessType": "mall",
              "storeName": "城堡纪念品店",
              "refundReturnStatus": "none"
            }
          ],
          "writeOffRecords": [
            {
              "writeOffId": "writeoff_kcoin_001",
              "couponNo": "KCOIN-GIFT-000041",
              "memberNo": "MBR202600041",
              "memberName": "高予甜",
              "orderNo": "ORD202606030116",
              "businessType": "mall",
              "writeOffAmount": 2000,
              "storeName": "城堡纪念品店",
              "operatorName": "收银员唐棠",
              "writeOffAt": "2026-06-03 10:41",
              "refundReturnStatus": "none"
            }
          ],
          "publishStatus": "published",
          "operator": "会员运营",
          "updatedAt": "2026-06-04 18:50"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-06-03 10:26+08',
        '2026-06-04 18:50+08',
        FALSE,
        0
    )
ON CONFLICT (record_id) DO UPDATE SET
    title = EXCLUDED.title,
    publish_status = EXCLUDED.publish_status,
    status = EXCLUDED.status,
    payload = EXCLUDED.payload,
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = admin_marketing_budget.version + 1;

INSERT INTO admin_marketing_mutex_scheme (
    record_id,
    title,
    publish_status,
    status,
    payload,
    operator_name,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
) VALUES
    (
        'mutex_brand_default_kitty',
        'Hello Kitty 乐园全园区默认共享互斥',
        'published',
        NULL,
        $json$
        {
          "schemeId": "mutex_brand_default_kitty",
          "schemeName": "Hello Kitty 乐园全园区默认共享互斥",
          "brandId": "brand_kitty",
          "brandName": "Hello Kitty 乐园",
          "orgType": "brand",
          "orgNames": ["Hello Kitty 乐园"],
          "remark": "全园区默认方案，覆盖票务、商城、餐饮和酒店订单的优惠同享关系。",
          "benefitTypes": [
            { "typeId": "voucher", "typeName": "代金券", "category": "coupon" },
            { "typeId": "amount", "typeName": "满减券", "category": "coupon" },
            { "typeId": "discount", "typeName": "折扣券", "category": "coupon" },
            { "typeId": "memberPrice", "typeName": "会员价", "category": "memberPrice" },
            { "typeId": "groupBuy", "typeName": "团购优惠", "category": "groupBuy" }
          ],
          "matrix": [
            { "typeId": "voucher", "mutexTypeIds": ["voucher", "amount", "memberPrice", "groupBuy"] },
            { "typeId": "amount", "mutexTypeIds": ["voucher", "amount", "groupBuy"] },
            { "typeId": "discount", "mutexTypeIds": ["discount", "memberPrice", "groupBuy"] },
            { "typeId": "memberPrice", "mutexTypeIds": ["voucher", "discount", "memberPrice", "groupBuy"] },
            { "typeId": "groupBuy", "mutexTypeIds": ["voucher", "amount", "discount", "memberPrice", "groupBuy"] }
          ],
          "couponRules": [
            {
              "ruleId": "coupon_rule_family_partial_share",
              "couponTemplateId": "coupon_family_001",
              "couponTemplateName": "亲子套票满减券",
              "couponType": "amount",
              "ruleType": "partialShare",
              "shareCouponTemplateIds": ["coupon_birthday_001"],
              "preCheckStatus": "warning",
              "preCheckWarnings": ["已与订单满减默认互斥，继续保存将解除部分券关系"],
              "conflictCouponTemplateIds": ["coupon_birthday_001"],
              "affectedCouponCount": 1,
              "affectedCampaignCount": 2,
              "operator": "市场运营",
              "updatedAt": "2026-06-03 10:20"
            }
          ],
          "impactSummary": {
            "riskLevel": "notice",
            "riskReasons": ["亲子套票满减券存在模板级特殊同享规则"],
            "lastPreCheckStatus": "warning",
            "lastPreCheckAt": "2026-06-04 16:30",
            "affectedCouponCount": 2,
            "affectedCampaignCount": 3,
            "affectedOrderSceneCount": 5,
            "dailyOrderSampleCount": 1280,
            "estimatedDiscountDriftAmount": 186000
          },
          "simulationCases": [
            {
              "caseId": "mutex_case_ticket_family",
              "sceneName": "亲子套票下单",
              "businessType": "ticket",
              "memberScope": "中级会员及以上亲子客群",
              "orderAmount": 56000,
              "selectedBenefitTypeIds": ["amount", "memberPrice"],
              "selectedCouponTemplateIds": ["coupon_family_001", "coupon_birthday_001"],
              "resultType": "partial",
              "blockedPairs": ["满减券 × 会员价"],
              "bestDiscountAmount": 6800,
              "expectedPayAmount": 49200,
              "warnings": ["生日礼券不再叠加会员价"]
            }
          ],
          "operationRecords": [
            {
              "recordId": "mutex_record_001",
              "operateType": "update",
              "ruleScope": "basic",
              "operator": "市场运营",
              "operatedAt": "2026-06-03 10:20",
              "description": "调整代金券与订单满减、会员价、团购优惠互斥关系",
              "changeSummary": "新增3组互斥关系，影响票务、商城、餐饮订单试算",
              "downloadFileName": "mutex-brand-default-20260603.xlsx"
            }
          ],
          "publishStatus": "published",
          "channels": ["miniProgram", "offline"],
          "effectiveAt": "2026-06-01 00:00",
          "operator": "市场运营",
          "updatedAt": "2026-06-03 10:20"
        }
        $json$::jsonb,
        '市场运营',
        'ops-seed',
        'ops-seed',
        '2026-06-01 00:00+08',
        '2026-06-03 10:20+08',
        FALSE,
        0
    ),
    (
        'mutex_store_tag_food',
        '餐饮门店标签共享互斥',
        'published',
        NULL,
        $json$
        {
          "schemeId": "mutex_store_tag_food",
          "schemeName": "餐饮门店标签共享互斥",
          "brandId": "brand_kitty",
          "brandName": "Hello Kitty 乐园",
          "orgType": "storeTag",
          "orgNames": ["主题餐厅", "餐车"],
          "remark": "餐饮门店促销可更灵活同享，但会员价和特价仍保持互斥。",
          "benefitTypes": [
            { "typeId": "voucher", "typeName": "代金券", "category": "coupon" },
            { "typeId": "discount", "typeName": "折扣券", "category": "coupon" },
            { "typeId": "specialPrice", "typeName": "特价", "category": "promotion" },
            { "typeId": "memberPrice", "typeName": "会员价", "category": "memberPrice" }
          ],
          "matrix": [
            { "typeId": "voucher", "mutexTypeIds": ["voucher", "memberPrice"] },
            { "typeId": "discount", "mutexTypeIds": ["discount", "specialPrice", "memberPrice"] },
            { "typeId": "specialPrice", "mutexTypeIds": ["discount", "specialPrice", "memberPrice"] },
            { "typeId": "memberPrice", "mutexTypeIds": ["voucher", "discount", "specialPrice", "memberPrice"] }
          ],
          "couponRules": [],
          "impactSummary": {
            "riskLevel": "normal",
            "riskReasons": [],
            "lastPreCheckStatus": "passed",
            "lastPreCheckAt": "2026-06-01 11:32",
            "affectedCouponCount": 0,
            "affectedCampaignCount": 1,
            "affectedOrderSceneCount": 2,
            "dailyOrderSampleCount": 420,
            "estimatedDiscountDriftAmount": 0
          },
          "simulationCases": [
            {
              "caseId": "mutex_case_food_member_price",
              "sceneName": "主题餐厅午市套餐",
              "businessType": "dining",
              "memberScope": "全部会员",
              "orderAmount": 18800,
              "selectedBenefitTypeIds": ["voucher", "memberPrice"],
              "selectedCouponTemplateIds": [],
              "resultType": "exclusive",
              "blockedPairs": ["代金券 × 会员价"],
              "bestDiscountAmount": 2000,
              "expectedPayAmount": 16800,
              "warnings": []
            }
          ],
          "operationRecords": [
            {
              "recordId": "mutex_record_food_001",
              "operateType": "update",
              "ruleScope": "basic",
              "operator": "餐饮运营",
              "operatedAt": "2026-06-01 11:32",
              "description": "餐饮门店标签互斥规则更新",
              "changeSummary": "保留会员价和特价互斥，代金券不与会员价同享",
              "downloadFileName": "mutex-store-food-20260601.xlsx"
            }
          ],
          "publishStatus": "published",
          "channels": ["miniProgram", "offline"],
          "effectiveAt": "2026-06-01 00:00",
          "operator": "餐饮运营",
          "updatedAt": "2026-06-01 11:32"
        }
        $json$::jsonb,
        '餐饮运营',
        'ops-seed',
        'ops-seed',
        '2026-06-01 00:00+08',
        '2026-06-01 11:32+08',
        FALSE,
        0
    )
ON CONFLICT (record_id) DO UPDATE SET
    title = EXCLUDED.title,
    publish_status = EXCLUDED.publish_status,
    status = EXCLUDED.status,
    payload = EXCLUDED.payload,
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = admin_marketing_mutex_scheme.version + 1;

INSERT INTO admin_third_party_coupon_template (
    third_party_coupon_id,
    coupon_name,
    provider_code,
    provider_name,
    coupon_type,
    template_status,
    publish_status,
    face_value_cent,
    sale_price_cent,
    valid_start_at,
    valid_end_at,
    payload,
    operator_name,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
) VALUES
    (
        'tp_coupon_wechat_food_001',
        '微信餐饮代金券50元',
        'wechat',
        '微信支付券',
        'cash',
        'enabled',
        'published',
        5000,
        4600,
        '2026-06-01 00:00+08',
        '2026-09-30 23:59+08',
        $json$
        {
          "imageUrl": "https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_child.jpg",
          "couponDescribe": "适用于园区指定餐饮门店，单笔订单限用1张，不与门店会员价同享。",
          "operationRecords": [
            {
              "operation": "启用模板",
              "operator": "餐饮运营",
              "operatedAt": "2026-06-01 09:10",
              "remark": "联动餐饮门店暑期促销上线"
            }
          ]
        }
        $json$::jsonb,
        '餐饮运营',
        'ops-seed',
        'ops-seed',
        '2026-05-30 16:30+08',
        '2026-06-12 14:20+08',
        FALSE,
        0
    ),
    (
        'tp_coupon_zhiyoubao_breakfast_001',
        '智游宝酒店早餐兑换券',
        'zhiyoubao',
        '智游宝',
        'exchange',
        'enabled',
        'published',
        6800,
        6200,
        '2026-06-05 06:00+08',
        '2026-10-08 11:00+08',
        $json$
        {
          "imageUrl": "https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_suite.jpg",
          "couponDescribe": "用于酒店早餐加购兑换，到店核销后由智游宝回传结果。",
          "operationRecords": [
            {
              "operation": "启用模板",
              "operator": "酒店运营",
              "operatedAt": "2026-06-05 08:00",
              "remark": "住店早餐权益同步开放"
            }
          ]
        }
        $json$::jsonb,
        '酒店运营',
        'ops-seed',
        'ops-seed',
        '2026-06-04 18:20+08',
        '2026-06-05 08:00+08',
        FALSE,
        0
    )
ON CONFLICT (third_party_coupon_id) DO UPDATE SET
    coupon_name = EXCLUDED.coupon_name,
    provider_code = EXCLUDED.provider_code,
    provider_name = EXCLUDED.provider_name,
    coupon_type = EXCLUDED.coupon_type,
    template_status = EXCLUDED.template_status,
    publish_status = EXCLUDED.publish_status,
    face_value_cent = EXCLUDED.face_value_cent,
    sale_price_cent = EXCLUDED.sale_price_cent,
    valid_start_at = EXCLUDED.valid_start_at,
    valid_end_at = EXCLUDED.valid_end_at,
    payload = EXCLUDED.payload,
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = admin_third_party_coupon_template.version + 1;

INSERT INTO admin_third_party_coupon_batch (
    batch_id,
    third_party_coupon_id,
    batch_name,
    provider_batch_no,
    import_file_name,
    batch_status,
    upload_status,
    total_count,
    success_count,
    fail_count,
    payload,
    operator_name,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
) VALUES
    (
        'tp_batch_wechat_food_20260601',
        'tp_coupon_wechat_food_001',
        '餐饮50元代金券首批导入',
        'WX_FOOD_BATCH_20260601',
        'wechat-food-batch-20260601.xlsx',
        'active',
        'completed',
        3,
        3,
        0,
        $json$
        {
          "operationRecords": [
            {
              "operation": "创建导入批次",
              "operator": "餐饮运营",
              "operatedAt": "2026-06-01 09:18",
              "remark": "首次导入微信支付餐饮券码包"
            }
          ]
        }
        $json$::jsonb,
        '餐饮运营',
        'ops-seed',
        'ops-seed',
        '2026-06-01 09:18+08',
        '2026-06-12 18:00+08',
        FALSE,
        0
    ),
    (
        'tp_batch_wechat_food_20260615',
        'tp_coupon_wechat_food_001',
        '餐饮50元代金券二批导入',
        'WX_FOOD_BATCH_20260615',
        'wechat-food-batch-20260615.xlsx',
        'paused',
        'partialFailed',
        2,
        1,
        1,
        $json$
        {
          "operationRecords": [
            {
              "operation": "创建导入批次",
              "operator": "餐饮运营",
              "operatedAt": "2026-06-15 10:12",
              "remark": "追加暑期晚市券库存"
            },
            {
              "operation": "暂停批次",
              "operator": "餐饮运营",
              "operatedAt": "2026-06-18 17:40",
              "remark": "待补录失败码和修复供应商批次映射"
            }
          ]
        }
        $json$::jsonb,
        '餐饮运营',
        'ops-seed',
        'ops-seed',
        '2026-06-15 10:12+08',
        '2026-06-18 17:40+08',
        FALSE,
        0
    ),
    (
        'tp_batch_zyb_breakfast_20260605',
        'tp_coupon_zhiyoubao_breakfast_001',
        '酒店早餐兑换券首批导入',
        'ZYB_BREAKFAST_20260605',
        'zhiyoubao-breakfast-20260605.csv',
        'active',
        'completed',
        3,
        3,
        0,
        $json$
        {
          "operationRecords": [
            {
              "operation": "创建导入批次",
              "operator": "酒店运营",
              "operatedAt": "2026-06-05 07:20",
              "remark": "住店早餐兑换码首次导入"
            }
          ]
        }
        $json$::jsonb,
        '酒店运营',
        'ops-seed',
        'ops-seed',
        '2026-06-05 07:20+08',
        '2026-06-11 09:05+08',
        FALSE,
        0
    )
ON CONFLICT (batch_id) DO UPDATE SET
    third_party_coupon_id = EXCLUDED.third_party_coupon_id,
    batch_name = EXCLUDED.batch_name,
    provider_batch_no = EXCLUDED.provider_batch_no,
    import_file_name = EXCLUDED.import_file_name,
    batch_status = EXCLUDED.batch_status,
    upload_status = EXCLUDED.upload_status,
    total_count = EXCLUDED.total_count,
    success_count = EXCLUDED.success_count,
    fail_count = EXCLUDED.fail_count,
    payload = EXCLUDED.payload,
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = admin_third_party_coupon_batch.version + 1;

INSERT INTO admin_third_party_coupon_upload_record (
    upload_record_id,
    batch_id,
    file_name,
    file_url,
    status,
    total_count,
    success_count,
    fail_count,
    failure_snapshot,
    submit_payload,
    operator_name,
    submitted_at,
    finished_at,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
) VALUES
    (
        'tp_upload_wechat_food_20260601_001',
        'tp_batch_wechat_food_20260601',
        'wechat-food-batch-20260601.xlsx',
        NULL,
        'completed',
        3,
        3,
        0,
        '[]'::jsonb,
        $json$
        {
          "fileName": "wechat-food-batch-20260601.xlsx",
          "uploadStatus": "completed"
        }
        $json$::jsonb,
        '餐饮运营',
        '2026-06-01 09:18+08',
        '2026-06-01 09:19+08',
        'ops-seed',
        'ops-seed',
        '2026-06-01 09:18+08',
        '2026-06-01 09:19+08',
        FALSE,
        0
    ),
    (
        'tp_upload_wechat_food_20260615_001',
        'tp_batch_wechat_food_20260615',
        'wechat-food-batch-20260615.xlsx',
        NULL,
        'partialFailed',
        2,
        1,
        1,
        $json$
        [
          {
            "rowNo": 8,
            "couponCode": "WXFD202606150008",
            "errorMessage": "券码为空"
          }
        ]
        $json$::jsonb,
        $json$
        {
          "fileName": "wechat-food-batch-20260615.xlsx",
          "uploadStatus": "partialFailed"
        }
        $json$::jsonb,
        '餐饮运营',
        '2026-06-15 10:12+08',
        '2026-06-15 10:15+08',
        'ops-seed',
        'ops-seed',
        '2026-06-15 10:12+08',
        '2026-06-15 10:15+08',
        FALSE,
        0
    ),
    (
        'tp_upload_zyb_breakfast_20260605_001',
        'tp_batch_zyb_breakfast_20260605',
        'zhiyoubao-breakfast-20260605.csv',
        NULL,
        'completed',
        3,
        3,
        0,
        '[]'::jsonb,
        $json$
        {
          "fileName": "zhiyoubao-breakfast-20260605.csv",
          "uploadStatus": "completed"
        }
        $json$::jsonb,
        '酒店运营',
        '2026-06-05 07:20+08',
        '2026-06-05 07:21+08',
        'ops-seed',
        'ops-seed',
        '2026-06-05 07:20+08',
        '2026-06-05 07:21+08',
        FALSE,
        0
    )
ON CONFLICT (upload_record_id) DO UPDATE SET
    batch_id = EXCLUDED.batch_id,
    file_name = EXCLUDED.file_name,
    file_url = EXCLUDED.file_url,
    status = EXCLUDED.status,
    total_count = EXCLUDED.total_count,
    success_count = EXCLUDED.success_count,
    fail_count = EXCLUDED.fail_count,
    failure_snapshot = EXCLUDED.failure_snapshot,
    submit_payload = EXCLUDED.submit_payload,
    operator_name = EXCLUDED.operator_name,
    submitted_at = EXCLUDED.submitted_at,
    finished_at = EXCLUDED.finished_at,
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = admin_third_party_coupon_upload_record.version + 1;

INSERT INTO admin_third_party_coupon_code (
    code_record_id,
    batch_id,
    third_party_coupon_id,
    coupon_code,
    coupon_password,
    external_coupon_no,
    code_status,
    valid_start_at,
    valid_end_at,
    payload,
    operator_name,
    created_by,
    updated_by,
    created_at,
    updated_at,
    deleted,
    version
) VALUES
    (
        'tp_code_wechat_food_000128',
        'tp_batch_wechat_food_20260601',
        'tp_coupon_wechat_food_001',
        'WXFD-20260601-000128',
        'W128',
        'WX-FOOD-EXT-000128',
        'used',
        '2026-06-01 00:00+08',
        '2026-09-30 23:59+08',
        '{"rowNo":128}'::jsonb,
        '系统',
        'ops-seed',
        'ops-seed',
        '2026-06-01 09:18+08',
        '2026-06-06 12:20+08',
        FALSE,
        0
    ),
    (
        'tp_code_wechat_food_000391',
        'tp_batch_wechat_food_20260601',
        'tp_coupon_wechat_food_001',
        'WXFD-20260601-000391',
        'W391',
        'WX-FOOD-EXT-000391',
        'available',
        '2026-06-01 00:00+08',
        '2026-09-30 23:59+08',
        '{"rowNo":391}'::jsonb,
        '系统',
        'ops-seed',
        'ops-seed',
        '2026-06-01 09:18+08',
        '2026-06-12 18:00+08',
        FALSE,
        0
    ),
    (
        'tp_code_wechat_food_000816',
        'tp_batch_wechat_food_20260601',
        'tp_coupon_wechat_food_001',
        'WXFD-20260601-000816',
        'W816',
        'WX-FOOD-EXT-000816',
        'locked',
        '2026-06-01 00:00+08',
        '2026-09-30 23:59+08',
        '{"rowNo":816}'::jsonb,
        '系统',
        'ops-seed',
        'ops-seed',
        '2026-06-01 09:18+08',
        '2026-06-11 18:05+08',
        FALSE,
        0
    ),
    (
        'tp_code_wechat_food_001117',
        'tp_batch_wechat_food_20260615',
        'tp_coupon_wechat_food_001',
        'WXFD-20260615-001117',
        '',
        'WX-FOOD-EXT-001117',
        'failed',
        '2026-06-15 00:00+08',
        '2026-09-30 23:59+08',
        '{"rowNo":1117}'::jsonb,
        '餐饮运营',
        'ops-seed',
        'ops-seed',
        '2026-06-15 10:12+08',
        '2026-06-15 10:15+08',
        FALSE,
        0
    ),
    (
        'tp_code_wechat_food_001236',
        'tp_batch_wechat_food_20260615',
        'tp_coupon_wechat_food_001',
        'WXFD-20260615-001236',
        '',
        'WX-FOOD-EXT-001236',
        'voided',
        '2026-06-15 00:00+08',
        '2026-09-30 23:59+08',
        '{"rowNo":1236}'::jsonb,
        '餐饮运营',
        'ops-seed',
        'ops-seed',
        '2026-06-15 10:12+08',
        '2026-06-18 17:40+08',
        FALSE,
        0
    ),
    (
        'tp_code_zyb_breakfast_000072',
        'tp_batch_zyb_breakfast_20260605',
        'tp_coupon_zhiyoubao_breakfast_001',
        'ZYB-BF-20260605-000072',
        'B072',
        'ZYB-BF-EXT-000072',
        'available',
        '2026-06-05 06:00+08',
        '2026-10-08 11:00+08',
        '{"rowNo":72}'::jsonb,
        '酒店运营',
        'ops-seed',
        'ops-seed',
        '2026-06-05 07:20+08',
        '2026-06-11 09:05+08',
        FALSE,
        0
    ),
    (
        'tp_code_zyb_breakfast_000188',
        'tp_batch_zyb_breakfast_20260605',
        'tp_coupon_zhiyoubao_breakfast_001',
        'ZYB-BF-20260605-000188',
        'B188',
        'ZYB-BF-EXT-000188',
        'used',
        '2026-06-05 06:00+08',
        '2026-10-08 11:00+08',
        '{"rowNo":188}'::jsonb,
        '酒店运营',
        'ops-seed',
        'ops-seed',
        '2026-06-05 07:20+08',
        '2026-06-09 08:40+08',
        FALSE,
        0
    ),
    (
        'tp_code_zyb_breakfast_000366',
        'tp_batch_zyb_breakfast_20260605',
        'tp_coupon_zhiyoubao_breakfast_001',
        'ZYB-BF-20260605-000366',
        'B366',
        'ZYB-BF-EXT-000366',
        'expired',
        '2026-06-05 06:00+08',
        '2026-06-08 11:00+08',
        '{"rowNo":366}'::jsonb,
        '酒店运营',
        'ops-seed',
        'ops-seed',
        '2026-06-05 07:20+08',
        '2026-06-08 11:01+08',
        FALSE,
        0
    )
ON CONFLICT (code_record_id) DO UPDATE SET
    batch_id = EXCLUDED.batch_id,
    third_party_coupon_id = EXCLUDED.third_party_coupon_id,
    coupon_code = EXCLUDED.coupon_code,
    coupon_password = EXCLUDED.coupon_password,
    external_coupon_no = EXCLUDED.external_coupon_no,
    code_status = EXCLUDED.code_status,
    valid_start_at = EXCLUDED.valid_start_at,
    valid_end_at = EXCLUDED.valid_end_at,
    payload = EXCLUDED.payload,
    operator_name = EXCLUDED.operator_name,
    updated_by = EXCLUDED.updated_by,
    updated_at = EXCLUDED.updated_at,
    deleted = FALSE,
    version = admin_third_party_coupon_code.version + 1;
