-- Replace legacy UAT asset domains in persisted image, file, and snapshot URLs.
-- Keep paths unchanged; only switch the public host to the production asset domain.
DO $$
DECLARE
    old_primary CONSTANT text := 'https://hellokitty-uat.yoursite.xin';
    old_assets CONSTANT text := 'https://uat-assets.example.com';
    new_domain CONSTANT text := 'https://ty.hellokittypark.cn';
    text_columns text[][] := ARRAY[
        ARRAY['admin_cms_resource_slot', 'image_url'],
        ARRAY['admin_cms_resource_slot', 'mobile_image_url'],
        ARRAY['admin_export_center_task', 'download_url'],
        ARRAY['admin_hotel_room_type', 'image_url'],
        ARRAY['admin_mall_category', 'banner_url'],
        ARRAY['admin_mall_category', 'icon_url'],
        ARRAY['admin_mall_product', 'main_image_url'],
        ARRAY['admin_mall_product', 'share_image_url'],
        ARRAY['admin_mall_sku', 'image_url'],
        ARRAY['admin_member_export_task', 'download_url'],
        ARRAY['admin_member_import_task', 'error_file_url'],
        ARRAY['admin_member_import_task', 'file_url'],
        ARRAY['admin_mini_program_ad', 'image_url'],
        ARRAY['admin_mini_program_ad', 'mobile_image_url'],
        ARRAY['admin_order_export_task', 'download_url'],
        ARRAY['crm_entry_config_item', 'image_url'],
        ARRAY['crm_entry_config_item', 'share_image_url'],
        ARRAY['crm_member_benefit', 'icon_url'],
        ARRAY['crm_member_favorite_product', 'product_image_url'],
        ARRAY['crm_member_level_rule', 'icon_url'],
        ARRAY['crm_member_profile', 'avatar_url'],
        ARRAY['menu_purchase_item', 'image_url']
    ];
    jsonb_columns text[][] := ARRAY[
        ARRAY['admin_hotel_profile', 'gallery_images'],
        ARRAY['admin_hotel_room_type', 'gallery_images'],
        ARRAY['admin_mall_product', 'detail_images'],
        ARRAY['admin_mall_product', 'gallery_images'],
        ARRAY['admin_marketing_claim_activity', 'payload'],
        ARRAY['admin_marketing_coupon_package', 'payload'],
        ARRAY['admin_order_review', 'payload'],
        ARRAY['admin_third_party_coupon_template', 'payload'],
        ARRAY['admin_ticket_product', 'cover_images'],
        ARRAY['park_order_item', 'attributes'],
        ARRAY['pay_payment_operation_log', 'response_payload'],
        ARRAY['promotion_snapshot', 'request_payload'],
        ARRAY['thirdparty_api_call_log', 'request_payload']
    ];
    item text[];
BEGIN
    FOREACH item SLICE 1 IN ARRAY text_columns LOOP
        IF EXISTS (
            SELECT 1
              FROM information_schema.columns
             WHERE table_schema = 'public'
               AND table_name = item[1]
               AND column_name = item[2]
        ) THEN
            EXECUTE format(
                'UPDATE %I
                    SET %I = replace(replace(%I, %L, %L), %L, %L)
                  WHERE %I ILIKE %L OR %I ILIKE %L',
                item[1],
                item[2], item[2], old_primary, new_domain, old_assets, new_domain,
                item[2], '%' || old_primary || '%', item[2], '%' || old_assets || '%'
            );
        END IF;
    END LOOP;

    FOREACH item SLICE 1 IN ARRAY jsonb_columns LOOP
        IF EXISTS (
            SELECT 1
              FROM information_schema.columns
             WHERE table_schema = 'public'
               AND table_name = item[1]
               AND column_name = item[2]
        ) THEN
            EXECUTE format(
                'UPDATE %I
                    SET %I = replace(replace(%I::text, %L, %L), %L, %L)::jsonb
                  WHERE %I::text ILIKE %L OR %I::text ILIKE %L',
                item[1],
                item[2], item[2], old_primary, new_domain, old_assets, new_domain,
                item[2], '%' || old_primary || '%', item[2], '%' || old_assets || '%'
            );
        END IF;
    END LOOP;
END $$;
