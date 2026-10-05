#!/usr/bin/env python3
"""Emit read-only PostgreSQL checks using the actual inventory Mapper fragments."""

import argparse
import datetime
import re
import xml.etree.ElementTree as ET
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]


def fragment(module, filename, identifier):
    path = ROOT / module / "src/main/resources/mapper" / filename
    node = ET.parse(path).getroot().find(f"sql[@id='{identifier}']")
    if node is None:
        raise ValueError(f"Missing fragment: {identifier}")
    return "".join(node.itertext()).strip()


def quote(value):
    if value is None:
        return "NULL"
    if isinstance(value, int):
        return str(value)
    return "'" + value.replace("'", "''") + "'"


def values(rows):
    return ",\n".join("(" + ", ".join(map(quote, row)) + ")" for row in rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--live-date", type=datetime.date.fromisoformat)
    parser.add_argument("--product-codes", help="Comma-separated product codes for a bounded read-only check")
    args = parser.parse_args()
    admin = "hellokitty-park-admin-config-service"
    order = "hellokitty-park-order-service"
    columns = fragment(admin, "TicketAdminMapper.xml", "TicketInventoryDisplayColumns")
    join = fragment(admin, "TicketAdminMapper.xml", "TicketInventoryUsageJoin")
    stored = fragment(admin, "TicketAdminMapper.xml", "TicketInventoryColumns")
    for expected, actual in (
        (columns, fragment(order, "TicketRuntimeMapper.xml", "TicketInventoryColumns")),
        (join, fragment(order, "TicketRuntimeMapper.xml", "TicketInventoryUsageJoin")),
        (stored, fragment(order, "TicketRuntimeMapper.xml", "TicketInventoryStoredColumns")),
    ):
        if " ".join(expected.split()) != " ".join(actual.split()):
            raise ValueError("Admin and runtime inventory fragments differ")

    if args.live_date:
        codes = (args.product_codes or "").split(",")
        if not codes or any(not re.fullmatch(r"[A-Za-z0-9_-]+", code) for code in codes):
            parser.error("--live-date requires valid --product-codes")
        print(f"""WITH display AS (
SELECT {columns}
  FROM admin_ticket_inventory_day i
  {join}
 WHERE i.deleted = FALSE
   AND i.inventory_date = {quote(args.live_date.isoformat())}::date
   AND i.product_code IN ({', '.join(map(quote, codes))})
)
SELECT product_code, inventory_date, total_stock, sold_stock, locked_stock,
       GREATEST(total_stock-sold_stock-locked_stock-safety_stock, 0) AS available_stock
  FROM display ORDER BY product_code;""")
        return
    if args.product_codes:
        parser.error("--product-codes requires --live-date")

    # Expected values are independent business examples, not computed from the Mapper.
    # label, SKU, date, total, static sold, static locked, safety, expected sold/locked/available.
    cases = [
        ("EMPTY", "A", "2026-10-05", 10, 2, 1, 1, 2, 1, 6),
        ("PAID", "A", "2026-10-05", 100, 0, 0, 0, 5, 0, 95),
        ("PENDING", "A", "2026-10-05", 100, 0, 0, 0, 0, 5, 95),
        ("OFFSET", "A", "2026-10-05", 20, 2, 1, 2, 5, 5, 8),
        ("EXHAUSTED", "A", "2026-10-05", 3, 0, 0, 0, 4, 2, 0),
        ("RELEASED", "A", "2026-10-05", 10, 0, 0, 0, 0, 0, 10),
        ("SCENE", "A", "2026-10-05", 10, 0, 0, 0, 2, 0, 8),
        ("DAY-A", "A", "2026-10-05", 10, 0, 0, 0, 3, 0, 7),
        ("DAY-B", "A", "2026-10-06", 10, 0, 0, 0, 0, 4, 6),
        ("SKU-A", "A", "2026-10-05", 10, 0, 0, 0, 1, 0, 9),
        ("SKU-B", "B", "2026-10-05", 10, 0, 0, 0, 0, 2, 8),
        ("UNKNOWN", "A", "2026-10-05", 10, 0, 0, 0, 0, 0, 10),
    ]
    locks = [
        ("PAID", "TICKET", "CONFIRMED", 3), ("PAID", "TICKET", "CONFIRMED", 2),
        ("PENDING", "TICKET", "LOCKED", 4), ("PENDING", "TICKET", "LOCKED", 1),
        ("OFFSET", "TICKET", "CONFIRMED", 3), ("OFFSET", "TICKET", "LOCKED", 4),
        ("EXHAUSTED", "TICKET", "CONFIRMED", 4), ("EXHAUSTED", "TICKET", "LOCKED", 2),
        ("RELEASED", "TICKET", "REFUNDED", 9), ("RELEASED", "TICKET", "RELEASED", 7),
        ("SCENE", "MALL", "CONFIRMED", 8), ("SCENE", "HOTEL", "LOCKED", 3),
        ("SCENE", "TICKET", "CONFIRMED", 2), ("DAY-A", "TICKET", "CONFIRMED", 3),
        ("DAY-B", "TICKET", "LOCKED", 4), ("SKU-A", "TICKET", "CONFIRMED", 1),
        ("SKU-B", "TICKET", "LOCKED", 2), ("UNKNOWN", "TICKET", "HKP_UNKNOWN", 5),
    ]
    rows = [("HKP-" + row[0], "HKP-INV-" + row[0], *row[1:]) for row in cases]
    lock_rows = [("HKP-INV-" + label, scene, status, qty) for label, scene, status, qty in locks]
    print(f"""WITH fixture_rows(case_name, inventory_no, sku_id, day_text, total_stock,
sold_stock, locked_stock, safety_stock, expected_sold, expected_locked, expected_available) AS (
VALUES {values(rows)}
), inventory AS (
SELECT row_number() OVER () AS id, case_name, inventory_no, 'HKP-PRODUCT'::text AS product_code,
       sku_id, day_text::date AS inventory_date, NULL::text AS time_slot, 100::bigint AS price,
       total_stock, sold_stock, locked_stock, safety_stock, 'published'::text AS publish_status,
       'onSale'::text AS sale_status, NULL::text AS restriction_reason,
       'HKP-test'::text AS operator_name, TIMESTAMPTZ '2026-10-05 00:00:00+08' AS updated_at,
       expected_sold, expected_locked, expected_available
  FROM fixture_rows
), park_order_inventory_lock(inventory_key, scene_type, lock_status, quantity) AS (
VALUES {values(lock_rows)}
), display AS (
SELECT {columns}, i.case_name, i.expected_sold, i.expected_locked, i.expected_available
  FROM inventory i {join}
), raw AS (
SELECT {stored}, i.case_name FROM inventory i
), results AS (
SELECT d.case_name,
       d.sold_stock = d.expected_sold AND d.locked_stock = d.expected_locked
         AND GREATEST(d.total_stock-d.sold_stock-d.locked_stock-d.safety_stock, 0) = d.expected_available
         AND r.sold_stock = f.sold_stock AND r.locked_stock = f.locked_stock AS matched
  FROM display d JOIN raw r USING (case_name) JOIN fixture_rows f USING (case_name)
)
SELECT count(*) AS evaluated, count(*) FILTER (WHERE NOT matched) AS mismatches,
       COALESCE(jsonb_agg(case_name) FILTER (WHERE NOT matched), '[]'::jsonb) AS failures FROM results;""")


if __name__ == "__main__":
    main()
