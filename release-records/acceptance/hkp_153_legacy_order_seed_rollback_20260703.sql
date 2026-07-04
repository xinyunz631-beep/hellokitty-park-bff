-- Rollback for 15366055126 legacy order visibility seed data.
-- Created for mini-program phone-switch order visibility verification on 2026-07-03.
\set ON_ERROR_STOP on
SET TIME ZONE 'Asia/Shanghai';
BEGIN;

DELETE FROM park_order_status_event
 WHERE order_no IN (
       'KT15366055126T0703',
       'KT15366055126M0703',
       'CB15366055126H0703'
 );

DELETE FROM park_order_item
 WHERE order_no IN (
       'KT15366055126T0703',
       'KT15366055126M0703',
       'CB15366055126H0703'
 );

DELETE FROM park_order
 WHERE order_no IN (
       'KT15366055126T0703',
       'KT15366055126M0703',
       'CB15366055126H0703'
 );

COMMIT;
