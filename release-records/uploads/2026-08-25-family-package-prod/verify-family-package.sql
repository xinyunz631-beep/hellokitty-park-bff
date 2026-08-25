-- 执行后核对（只读）
SELECT product_code,
       jsonb_array_length(package_items) AS item_count,
       jsonb_agg(item ->> 'itemNo' ORDER BY ordinality) AS item_nos
  FROM admin_ticket_product t,
       jsonb_array_elements(package_items) WITH ORDINALITY AS x(item, ordinality)
 WHERE product_code = 'HKP-PKG-FAMILY-1088'
 GROUP BY product_code;

SELECT ordinality,
       item ->> 'itemNo' AS item_no,
       item ->> 'itemName' AS item_name,
       item ->> 'gift' AS gift,
       item ->> 'unitSettlePriceCent' AS settle_cent
  FROM admin_ticket_product t,
       jsonb_array_elements(t.package_items) WITH ORDINALITY AS x(item, ordinality)
 WHERE t.product_code = 'HKP-PKG-FAMILY-1088'
 ORDER BY ordinality;

-- 期望：6 项，无 PKG_ITEM_FAST_PASS_4；付费结算 39000+40000+29800=108800
