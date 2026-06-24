INSERT INTO admin_marketing_coupon_batch (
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
        'batch_family_center_001',
        '亲子领券中心六月投放批次',
        'published',
        'running',
        $json$
        {
          "batchId": "batch_family_center_001",
          "batchName": "亲子领券中心六月投放批次",
          "templateId": "coupon_family_001",
          "templateTitle": "亲子套票满减券",
          "externalBatchNo": "WX_BATCH_20260601_001",
          "batchType": "claim",
          "stockLimitMode": "finite",
          "totalStock": 12000,
          "availableStock": 3400,
          "lockedStock": 182,
          "sendNumber": 1,
          "budgetAmount": 30000000,
          "usedBudgetAmount": 5720000,
          "validityType": "fixed",
          "effectType": "immediate",
          "effectNotice": "领取后立即在票务、酒店、商品订单结算页展示可用券",
          "startAt": "2026-06-01 09:00",
          "endAt": "2026-06-30 22:00",
          "channels": ["miniProgram", "wechat"],
          "approvalStatus": "approved",
          "batchStatus": "running",
          "riskLevel": "normal",
          "riskReasons": [],
          "settlementSubject": "乐园营销预算池",
          "thirdPartyBindStatus": "bound",
          "relatedSceneNames": ["领券中心", "票务下单页", "亲子游专题"],
          "linkedActivityIds": ["claim_family_center_001"],
          "linkedTaskIds": ["issue_sleeping_parent_001"],
          "auditRecords": [
            {
              "id": "batch_family_audit_1",
              "action": "创建批次",
              "operator": "市场运营",
              "operatedAt": "2026-05-28 10:12",
              "remark": "绑定亲子套票满减券模板"
            },
            {
              "id": "batch_family_audit_2",
              "action": "审批通过",
              "operator": "营销负责人",
              "operatedAt": "2026-05-29 15:24",
              "remark": "预算30万元，六月亲子主题投放"
            },
            {
              "id": "batch_family_audit_3",
              "action": "开始投放",
              "operator": "系统任务",
              "operatedAt": "2026-06-01 09:00",
              "remark": "领券中心入口自动上线"
            }
          ],
          "publishStatus": "published",
          "operator": "市场运营",
          "updatedAt": "2026-06-04 13:20"
        }
        $json$::jsonb,
        '市场运营',
        'ops-seed',
        'ops-seed',
        '2026-05-28 10:12+08',
        '2026-06-04 13:20+08',
        FALSE,
        0
    ),
    (
        'batch_birthday_gold_001',
        '高级会员生日礼自动发券批次',
        'published',
        'running',
        $json$
        {
          "batchId": "batch_birthday_gold_001",
          "batchName": "高级会员生日礼自动发券批次",
          "templateId": "coupon_birthday_001",
          "templateTitle": "高级会员生日礼券",
          "batchType": "automation",
          "stockLimitMode": "finite",
          "totalStock": 3000,
          "availableStock": 2860,
          "lockedStock": 12,
          "sendNumber": 1,
          "budgetAmount": 9000000,
          "usedBudgetAmount": 420000,
          "validityType": "afterIssue",
          "validDaysAfterIssue": 30,
          "effectType": "nextDay",
          "effectNotice": "生日礼领取次日00:00生效，避免重复补发",
          "startAt": "2026-06-01 00:00",
          "endAt": "2026-12-31 23:59",
          "channels": ["miniProgram", "wechat"],
          "approvalStatus": "approved",
          "batchStatus": "running",
          "riskLevel": "notice",
          "riskReasons": ["生日自动发券需监控三方回写"],
          "settlementSubject": "会员权益预算池",
          "thirdPartyBindStatus": "failed",
          "relatedSceneNames": ["会员生日礼", "自动化营销"],
          "linkedActivityIds": [],
          "linkedTaskIds": ["issue_birthday_auto_001"],
          "auditRecords": [
            {
              "id": "batch_birthday_audit_1",
              "action": "创建批次",
              "operator": "会员运营",
              "operatedAt": "2026-05-30 09:18",
              "remark": "按生日自动化任务发放"
            },
            {
              "id": "batch_birthday_audit_2",
              "action": "审批通过",
              "operator": "会员负责人",
              "operatedAt": "2026-05-31 16:40",
              "remark": "允许对高级会员发放"
            },
            {
              "id": "batch_birthday_audit_3",
              "action": "三方回写异常",
              "operator": "系统监控",
              "operatedAt": "2026-06-04 08:09",
              "remark": "微信支付券码同步失败，已进入补偿队列"
            }
          ],
          "publishStatus": "published",
          "operator": "会员运营",
          "updatedAt": "2026-06-04 12:40"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-05-30 09:18+08',
        '2026-06-04 12:40+08',
        FALSE,
        0
    ),
    (
        'batch_hotel_weekday_001',
        '酒店平日入住转化批次',
        'published',
        'running',
        $json$
        {
          "batchId": "batch_hotel_weekday_001",
          "batchName": "酒店平日入住转化批次",
          "templateId": "coupon_hotel_weekday_001",
          "templateTitle": "城堡酒店平日折扣券",
          "externalBatchNo": "OTA_HOTEL_WEEKDAY_202606",
          "batchType": "claim",
          "stockLimitMode": "finite",
          "totalStock": 8000,
          "availableStock": 4800,
          "lockedStock": 96,
          "sendNumber": 1,
          "budgetAmount": 42000000,
          "usedBudgetAmount": 7434000,
          "validityType": "fixed",
          "effectType": "immediate",
          "effectNotice": "领取后可在酒店预订确认页展示可用折扣",
          "startAt": "2026-06-03 00:00",
          "endAt": "2026-07-15 23:59",
          "channels": ["miniProgram", "ota"],
          "approvalStatus": "approved",
          "batchStatus": "running",
          "riskLevel": "normal",
          "riskReasons": [],
          "settlementSubject": "酒店营销预算池",
          "thirdPartyBindStatus": "bound",
          "relatedSceneNames": ["酒店详情页", "平日入住唤醒", "OTA酒店券"],
          "linkedActivityIds": ["claim_hotel_weekday_001"],
          "linkedTaskIds": ["issue_hotel_browse_001"],
          "auditRecords": [
            {
              "id": "batch_hotel_audit_1",
              "action": "创建批次",
              "operator": "酒店运营",
              "operatedAt": "2026-06-02 13:32",
              "remark": "绑定酒店平日折扣券模板"
            },
            {
              "id": "batch_hotel_audit_2",
              "action": "审批通过",
              "operator": "酒店负责人",
              "operatedAt": "2026-06-02 16:10",
              "remark": "允许小程序和OTA联动投放"
            }
          ],
          "publishStatus": "published",
          "operator": "酒店运营",
          "updatedAt": "2026-06-04 17:18"
        }
        $json$::jsonb,
        '酒店运营',
        'ops-seed',
        'ops-seed',
        '2026-06-02 13:32+08',
        '2026-06-04 17:18+08',
        FALSE,
        0
    ),
    (
        'batch_kcoin_goods_001',
        '会员K币兑换纪念品批次',
        'published',
        'running',
        $json$
        {
          "batchId": "batch_kcoin_goods_001",
          "batchName": "会员K币兑换纪念品批次",
          "templateId": "coupon_kcoin_goods_001",
          "templateTitle": "K币兑换纪念品券",
          "batchType": "automation",
          "stockLimitMode": "finite",
          "totalStock": 3000,
          "availableStock": 1800,
          "lockedStock": 24,
          "sendNumber": 1,
          "budgetAmount": 6000000,
          "usedBudgetAmount": 930000,
          "validityType": "afterIssue",
          "validDaysAfterIssue": 7,
          "effectType": "immediate",
          "effectNotice": "兑换后立即生效，会员中心和门店核销台同步展示",
          "startAt": "2026-06-01 10:00",
          "endAt": "2026-06-30 21:00",
          "channels": ["miniProgram", "offline"],
          "approvalStatus": "approved",
          "batchStatus": "running",
          "riskLevel": "normal",
          "riskReasons": [],
          "settlementSubject": "会员权益预算池",
          "thirdPartyBindStatus": "bound",
          "relatedSceneNames": ["K币兑换专区", "会员中心", "门店核销"],
          "linkedActivityIds": ["claim_kcoin_goods_001"],
          "linkedTaskIds": [],
          "auditRecords": [
            {
              "id": "batch_kcoin_audit_1",
              "action": "创建批次",
              "operator": "会员运营",
              "operatedAt": "2026-06-01 09:50",
              "remark": "绑定K币兑换纪念品券模板"
            },
            {
              "id": "batch_kcoin_audit_2",
              "action": "开始投放",
              "operator": "系统任务",
              "operatedAt": "2026-06-01 10:00",
              "remark": "会员中心兑换专区上线"
            }
          ],
          "publishStatus": "published",
          "operator": "会员运营",
          "updatedAt": "2026-06-04 13:08"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-06-01 09:50+08',
        '2026-06-04 13:08+08',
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
    version = admin_marketing_coupon_batch.version + 1;

INSERT INTO admin_marketing_coupon_package (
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
        'package_family_summer_001',
        '亲子游园组合券包',
        'published',
        'active',
        $json$
        {
          "packageId": "package_family_summer_001",
          "packageCode": "PKG-FAMILY-SUMMER-2026",
          "packageName": "亲子游园组合券包",
          "packageType": "festival",
          "brandId": "brand_kitty",
          "brandName": "Hello Kitty 乐园",
          "packageImageUrl": "https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_family.jpg",
          "packageDescription": "暑期亲子游园场景使用，包含票务满减和餐饮生日礼券，统一配置领取限制、有效期和生效通知。",
          "packageStatus": "active",
          "lockStatus": "batchRelated",
          "packageItems": [
            {
              "itemId": "pkg_family_item_ticket",
              "couponTemplateId": "coupon_family_001",
              "couponTemplateName": "亲子套票满减券",
              "couponType": "amount",
              "quantity": 1,
              "validityType": "followTemplate",
              "effectType": "immediate",
              "effectNotice": true,
              "stackable": false,
              "mutexPolicyId": "mutex_brand_default_kitty"
            },
            {
              "itemId": "pkg_family_item_birthday",
              "couponTemplateId": "coupon_birthday_001",
              "couponTemplateName": "高级会员生日礼券",
              "couponType": "voucher",
              "quantity": 1,
              "validityType": "afterIssue",
              "validDaysAfterIssue": 30,
              "effectType": "afterDays",
              "effectDelayDays": 1,
              "effectNotice": true,
              "stackable": false,
              "mutexPolicyId": "mutex_brand_default_kitty"
            }
          ],
          "totalFaceValue": 5000,
          "packageCostAmount": 3180000,
          "claimLimitPerMember": 1,
          "packageStockMode": "finite",
          "totalStock": 8000,
          "availableStock": 2450,
          "batchCount": 2,
          "instanceCount": 5550,
          "issuedPackageCount": 5550,
          "redeemedPackageCount": 1840,
          "linkedBatchIds": ["batch_family_center_001"],
          "linkedActivityIds": ["claim_family_center_001", "claim_member_day_001"],
          "linkedCampaignIds": ["campaign_family_summer", "campaign_member_day_kcoin"],
          "targetMemberLevelCodes": ["middle", "senior"],
          "targetTags": ["亲子客群", "暑期活动"],
          "riskTags": ["库存水位预警"],
          "memberRecords": [
            {
              "packageRecordId": "pkg_record_family_000391",
              "packageNo": "PKG-FAMILY-000391",
              "memberNo": "MBR202600391",
              "memberName": "周予安",
              "memberPhone": "136****1904",
              "sourceType": "activity",
              "sourceName": "领券中心亲子套票券",
              "packageStatus": "partiallyRedeemed",
              "couponInstanceCount": 2,
              "redeemedCouponCount": 1,
              "claimedAt": "2026-06-02 09:31",
              "redeemedAt": "2026-06-03 10:12",
              "expiredAt": "2026-06-30 22:00",
              "orderNo": "ORD202606030001",
              "refundReturnStatus": "none"
            }
          ],
          "auditRecords": [
            {
              "id": "package_family_audit_1",
              "action": "创建券包模板",
              "operator": "市场运营",
              "operatedAt": "2026-05-28 10:08",
              "remark": "选择亲子套票满减券和高级会员生日礼券组成组合权益"
            },
            {
              "id": "package_family_audit_2",
              "action": "关联批次后冻结内容",
              "operator": "系统",
              "operatedAt": "2026-05-29 15:30",
              "remark": "已产生批次，券包内容不可直接删除"
            },
            {
              "id": "package_family_audit_3",
              "action": "活动上线",
              "operator": "营销负责人",
              "operatedAt": "2026-06-01 08:55",
              "remark": "关联领券中心和会员日活动"
            }
          ],
          "publishStatus": "published",
          "channels": ["miniProgram", "wechat"],
          "effectiveAt": "2026-06-01 09:00",
          "expiredAt": "2026-06-30 22:00",
          "operator": "市场运营",
          "updatedAt": "2026-06-04 13:32"
        }
        $json$::jsonb,
        '市场运营',
        'ops-seed',
        'ops-seed',
        '2026-05-28 10:08+08',
        '2026-06-04 13:32+08',
        FALSE,
        0
    ),
    (
        'package_birthday_gold_001',
        '高级会员生日权益券包',
        'published',
        'active',
        $json$
        {
          "packageId": "package_birthday_gold_001",
          "packageCode": "PKG-BIRTHDAY-GOLD-2026",
          "packageName": "高级会员生日权益券包",
          "packageType": "birthday",
          "brandId": "brand_kitty",
          "brandName": "Hello Kitty 乐园",
          "packageImageUrl": "https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_child.jpg",
          "packageDescription": "面向高级会员生日月自动发放，承接会员权益配置、生日营销活动和三方券补偿监控。",
          "packageStatus": "active",
          "lockStatus": "instanceFrozen",
          "packageItems": [
            {
              "itemId": "pkg_birthday_item_coupon",
              "couponTemplateId": "coupon_birthday_001",
              "couponTemplateName": "高级会员生日礼券",
              "couponType": "voucher",
              "quantity": 1,
              "validityType": "afterIssue",
              "validDaysAfterIssue": 30,
              "effectType": "afterDays",
              "effectDelayDays": 1,
              "effectNotice": true,
              "stackable": false,
              "mutexPolicyId": "mutex_brand_default_kitty"
            }
          ],
          "totalFaceValue": 3000,
          "packageCostAmount": 420000,
          "claimLimitPerMember": 1,
          "packageStockMode": "finite",
          "totalStock": 3000,
          "availableStock": 2860,
          "batchCount": 1,
          "instanceCount": 140,
          "issuedPackageCount": 140,
          "redeemedPackageCount": 38,
          "linkedBatchIds": ["batch_birthday_gold_001"],
          "linkedActivityIds": ["claim_birthday_gold_001"],
          "linkedCampaignIds": ["campaign_birthday_gold"],
          "targetMemberLevelCodes": ["senior"],
          "targetTags": ["生日月会员"],
          "riskTags": ["三方券同步异常", "待补偿"],
          "memberRecords": [
            {
              "packageRecordId": "pkg_record_birthday_000072",
              "packageNo": "PKG-BIRTHDAY-000072",
              "memberNo": "MBR202600072",
              "memberName": "沈一诺",
              "memberPhone": "139****0072",
              "sourceType": "memberBenefit",
              "sourceName": "高级会员生日礼自动发券",
              "packageStatus": "claimed",
              "couponInstanceCount": 1,
              "redeemedCouponCount": 0,
              "claimedAt": "2026-06-04 08:08",
              "expiredAt": "2026-07-04 23:59",
              "refundReturnStatus": "none"
            }
          ],
          "auditRecords": [
            {
              "id": "package_birthday_audit_1",
              "action": "创建生日券包",
              "operator": "会员运营",
              "operatedAt": "2026-05-30 09:12",
              "remark": "绑定高级会员生日礼券模板"
            },
            {
              "id": "package_birthday_audit_2",
              "action": "实例冻结",
              "operator": "系统",
              "operatedAt": "2026-06-01 00:05",
              "remark": "已发放到会员，不允许直接修改核心券内容"
            },
            {
              "id": "package_birthday_audit_3",
              "action": "异常告警",
              "operator": "系统监控",
              "operatedAt": "2026-06-04 08:09",
              "remark": "三方券码回写失败，需补偿同步"
            }
          ],
          "publishStatus": "published",
          "channels": ["miniProgram", "wechat"],
          "effectiveAt": "2026-06-01 00:00",
          "expiredAt": "2026-12-31 23:59",
          "operator": "会员运营",
          "updatedAt": "2026-06-04 08:09"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-05-30 09:12+08',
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
    version = admin_marketing_coupon_package.version + 1;

INSERT INTO admin_marketing_segment (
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
        'segment_parent_high_value',
        '亲子高价值会员',
        'published',
        NULL,
        $json$
        {
          "segmentId": "segment_parent_high_value",
          "segmentName": "亲子高价值会员",
          "segmentType": "dynamic",
          "ruleSummary": "近90天票务订单>=2且亲子标签命中，排除已投诉会员",
          "memberCount": 4286,
          "estimatedCount": 4210,
          "excludeSegmentIds": ["segment_blacklist_service"],
          "consentRequired": true,
          "consentRate": 93,
          "tags": ["亲子客群", "高价值", "票务高频"],
          "lastCalculatedAt": "2026-06-04 08:30",
          "usedCampaignCount": 4,
          "publishStatus": "published",
          "operator": "会员运营",
          "updatedAt": "2026-06-04 08:34"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-06-04 08:30+08',
        '2026-06-04 08:34+08',
        FALSE,
        0
    ),
    (
        'segment_import_sleeping_parent',
        '沉睡亲子会员导入包',
        'published',
        NULL,
        $json$
        {
          "segmentId": "segment_import_sleeping_parent",
          "segmentName": "沉睡亲子会员导入包",
          "segmentType": "import",
          "ruleSummary": "导入手机号/会员号，过滤重复、黑名单和未授权会员",
          "memberCount": 1200,
          "estimatedCount": 1136,
          "excludeSegmentIds": ["segment_blacklist_service"],
          "consentRequired": true,
          "consentRate": 88,
          "tags": ["沉睡唤醒", "导入包"],
          "sourceFileName": "sleeping-parent-20260604.xlsx",
          "errorFileName": "sleeping-parent-error-64.xlsx",
          "lastCalculatedAt": "2026-06-04 10:24",
          "usedCampaignCount": 1,
          "publishStatus": "published",
          "operator": "CRM运营",
          "updatedAt": "2026-06-04 10:26"
        }
        $json$::jsonb,
        'CRM运营',
        'ops-seed',
        'ops-seed',
        '2026-06-04 10:24+08',
        '2026-06-04 10:26+08',
        FALSE,
        0
    ),
    (
        'segment_birthday_active_member',
        '生日月活跃会员',
        'published',
        NULL,
        $json$
        {
          "segmentId": "segment_birthday_active_member",
          "segmentName": "生日月活跃会员",
          "segmentType": "dynamic",
          "ruleSummary": "近30天有消费且生日在本月，排除未授权和黑名单会员",
          "memberCount": 862,
          "estimatedCount": 834,
          "excludeSegmentIds": ["segment_blacklist_service"],
          "consentRequired": true,
          "consentRate": 91,
          "tags": ["生日月", "高活跃", "权益触达"],
          "lastCalculatedAt": "2026-06-05 09:12",
          "usedCampaignCount": 2,
          "publishStatus": "published",
          "operator": "会员运营",
          "updatedAt": "2026-06-05 09:18"
        }
        $json$::jsonb,
        '会员运营',
        'ops-seed',
        'ops-seed',
        '2026-06-05 09:12+08',
        '2026-06-05 09:18+08',
        FALSE,
        0
    ),
    (
        'segment_hotel_intention_family',
        '酒店高意向亲子会员',
        'pendingReview',
        NULL,
        $json$
        {
          "segmentId": "segment_hotel_intention_family",
          "segmentName": "酒店高意向亲子会员",
          "segmentType": "dynamic",
          "ruleSummary": "近14天浏览酒店详情>=2次且未下单，命中亲子会员标签",
          "memberCount": 436,
          "estimatedCount": 408,
          "excludeSegmentIds": [],
          "consentRequired": true,
          "consentRate": 89,
          "tags": ["酒店意向", "亲子客群", "二次转化"],
          "lastCalculatedAt": "2026-06-05 11:06",
          "usedCampaignCount": 1,
          "publishStatus": "pendingReview",
          "operator": "CRM运营",
          "updatedAt": "2026-06-05 11:12"
        }
        $json$::jsonb,
        'CRM运营',
        'ops-seed',
        'ops-seed',
        '2026-06-05 11:06+08',
        '2026-06-05 11:12+08',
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
    version = admin_marketing_segment.version + 1;
