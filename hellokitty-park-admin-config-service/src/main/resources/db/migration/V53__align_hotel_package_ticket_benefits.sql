WITH target_rate_plan AS (
    SELECT
        id,
        rate_plan_id,
        benefit_items
    FROM admin_hotel_rate_plan
    WHERE deleted = FALSE
      AND rate_plan_id IN ('rate_family_ticket_bundle', 'rate_suite_ticket_bundle')
),
patched_rate_plan AS (
    SELECT
        id,
        jsonb_agg(
            CASE
                WHEN benefit_item ->> 'benefitType' = 'ticket'
                    AND benefit_item ->> 'linkedObjectId' = 'TICKET-HKP-DAY-ADULT'
                    THEN benefit_item
                        || jsonb_build_object('productCode', '10033', 'skuId', '10033_standard')
                WHEN benefit_item ->> 'benefitType' = 'ticket'
                    AND benefit_item ->> 'linkedObjectId' = 'TICKET-HKP-DAY-CHILD'
                    THEN benefit_item
                        || jsonb_build_object('productCode', '10035', 'skuId', '10035_standard')
                ELSE benefit_item
            END
            ORDER BY item_ordinality
        ) AS benefit_items
    FROM target_rate_plan
    CROSS JOIN LATERAL jsonb_array_elements(benefit_items) WITH ORDINALITY AS benefit(benefit_item, item_ordinality)
    GROUP BY id
)
UPDATE admin_hotel_rate_plan rate_plan
SET benefit_items = patched_rate_plan.benefit_items,
    updated_at = CURRENT_TIMESTAMP
FROM patched_rate_plan
WHERE rate_plan.id = patched_rate_plan.id;
