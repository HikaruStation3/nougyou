/* =================================================================
   委托统计口径切换：已支付 → 已完成（增量脚本，可重复执行）
   -----------------------------------------------------------------
   背景：原口径 order_status <> 4（已支付即计入），导致"货没发、没收货"
         的钱也进了统计与结算。统计弹窗里 67% 的金额是在途。
   新口径：
     sale_qty / sale_amount      已完成订单（order_status = 3）
     transit_qty / transit_amount 在途：已支付未完成（1 待发货 / 2 待收货 / 5 售后中）
     refund_*                    已完成订单的已完结售后（订单仍为 3）
   结算（EntrustReferenceMapper.sumRangeSale）同步改为只认 order_status = 3。
   ================================================================= */

DROP VIEW IF EXISTS `v_entrust_sale_stat`;
CREATE VIEW `v_entrust_sale_stat` AS
SELECT
  e.id                                   AS entrust_id,
  e.entrust_no                           AS entrust_no,
  e.entrust_user_id                      AS entrust_user_id,
  eu.nickname                            AS entrust_user_name,
  e.agent_user_id                        AS agent_user_id,
  au.nickname                            AS agent_user_name,
  e.product_id                           AS product_id,
  p.name                                 AS product_name,
  p.stock                                AS stock,
  p.sale_count                           AS total_sale_count,
  e.split_ratio                          AS split_ratio,
  e.status                               AS entrust_status,
  IFNULL(s.sale_qty, 0)                  AS sale_qty,
  IFNULL(s.sale_amount, 0)               AS sale_amount,
  IFNULL(t.transit_qty, 0)               AS transit_qty,
  IFNULL(t.transit_amount, 0)            AS transit_amount,
  IFNULL(r.refund_qty, 0)                AS refund_qty,
  IFNULL(r.refund_amount, 0)             AS refund_amount,
  ROUND((IFNULL(s.sale_amount, 0) - IFNULL(r.refund_amount, 0)) * (100 - e.split_ratio) / 100, 2) AS entrust_income,
  ROUND((IFNULL(s.sale_amount, 0) - IFNULL(r.refund_amount, 0)) * e.split_ratio / 100, 2)         AS agent_income
FROM `entrust_sale` e
JOIN `product` p         ON p.id = e.product_id
LEFT JOIN `sys_user` eu  ON eu.id = e.entrust_user_id
LEFT JOIN `sys_user` au  ON au.id = e.agent_user_id
/* 已完成：计入销售额与分成 */
LEFT JOIN (
  SELECT oi.entrust_id,
         SUM(oi.quantity) AS sale_qty,
         SUM(oi.subtotal) AS sale_amount
  FROM `order_item` oi
  JOIN `orders` o ON o.id = oi.order_id AND o.pay_status = 1 AND o.order_status = 3
  WHERE oi.entrust_id IS NOT NULL
  GROUP BY oi.entrust_id
) s ON s.entrust_id = e.id
/* 在途：已支付但未完成，只展示不计入分成 */
LEFT JOIN (
  SELECT oi.entrust_id,
         SUM(oi.quantity) AS transit_qty,
         SUM(oi.subtotal) AS transit_amount
  FROM `order_item` oi
  JOIN `orders` o ON o.id = oi.order_id AND o.pay_status = 1 AND o.order_status IN (1, 2, 5)
  WHERE oi.entrust_id IS NOT NULL
  GROUP BY oi.entrust_id
) t ON t.entrust_id = e.id
/* 退款：只减已完成订单的已完结售后 */
LEFT JOIN (
  SELECT oi.entrust_id,
         SUM(oi.quantity)     AS refund_qty,
         SUM(a.refund_amount) AS refund_amount
  FROM `after_sale` a
  JOIN `order_item` oi ON oi.id = a.order_item_id
  JOIN `orders` o      ON o.id = oi.order_id AND o.order_status = 3
  WHERE a.status = 2 AND oi.entrust_id IS NOT NULL
  GROUP BY oi.entrust_id
) r ON r.entrust_id = e.id;
