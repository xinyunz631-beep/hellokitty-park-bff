UPDATE admin_mall_product
SET shipping_rule = jsonb_set(
            jsonb_set(
                    jsonb_set(
                            (COALESCE(shipping_rule, '{}'::jsonb) - 'freeShippingThreshold'),
                            '{shippingMode}',
                            '"express"'::jsonb,
                            TRUE
                    ),
                    '{freightAmount}',
                    '1000'::jsonb,
                    TRUE
            ),
            '{deliveryTemplateId}',
            '"HKP_MALL_STANDARD_EXPRESS"'::jsonb,
            TRUE
    ),
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE deleted = FALSE;

UPDATE admin_mall_inventory_record
SET shipping_mode = 'express',
    freight_amount = 1000,
    free_shipping_threshold = NULL,
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE deleted = FALSE;
