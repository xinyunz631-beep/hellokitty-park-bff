-- Refresh UAT hotel mock images with real hotel-style static assets.

UPDATE admin_hotel_profile
SET gallery_images = jsonb_build_array(
        jsonb_build_object(
            'id', 'hotel_resort_exterior_20260610',
            'url', 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_resort_exterior.jpg',
            'alt', 'Hello Kitty Park 主题度假酒店外景示意',
            'sortOrder', 1
        ),
        jsonb_build_object(
            'id', 'hotel_lobby_pool_20260610',
            'url', 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_lobby_pool.jpg',
            'alt', '度假酒店泳池公共区示意',
            'sortOrder', 2
        ),
        jsonb_build_object(
            'id', 'hotel_room_deluxe_20260610',
            'url', 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_deluxe.jpg',
            'alt', '主题客房示意',
            'sortOrder', 3
        ),
        jsonb_build_object(
            'id', 'hotel_room_suite_20260610',
            'url', 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_suite.jpg',
            'alt', '花园套房示意',
            'sortOrder', 4
        )
    ),
    operator_name = '实业部',
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE hotel_id = 'HKP-HOTEL-001'
  AND deleted = FALSE;

UPDATE admin_hotel_room_type
SET image_url = 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_deluxe.jpg',
    gallery_images = jsonb_build_array(
        jsonb_build_object(
            'id', 'room_family_deluxe_20260610',
            'url', 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_deluxe.jpg',
            'alt', '家庭主题房客房示意',
            'sortOrder', 1
        ),
        jsonb_build_object(
            'id', 'room_family_lounge_20260610',
            'url', 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_family_room.jpg',
            'alt', '亲子休闲区示意',
            'sortOrder', 2
        )
    ),
    operator_name = '实业部',
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE room_type_id IN ('room_family_theme', 'HKP-HOTEL-001-ROOM-KITTY-DELUXE')
  AND deleted = FALSE;

UPDATE admin_hotel_room_type
SET image_url = 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_suite.jpg',
    gallery_images = jsonb_build_array(
        jsonb_build_object(
            'id', 'room_suite_20260610',
            'url', 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_suite.jpg',
            'alt', '花园套房客房示意',
            'sortOrder', 1
        ),
        jsonb_build_object(
            'id', 'room_suite_lounge_20260610',
            'url', 'https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_family_room.jpg',
            'alt', '套房休闲区示意',
            'sortOrder', 2
        )
    ),
    operator_name = '实业部',
    updated_by = 'system',
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE room_type_id IN ('room_kitty_suite', 'HKP-HOTEL-001-ROOM-FAMILY-SUITE')
  AND deleted = FALSE;
