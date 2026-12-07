-- ============================================================
-- 订正 orders.farmer_id 与订单明细商品归属不一致的历史数据
-- ------------------------------------------------------------
-- 背景：种子数据中部分订单的 farmer_id 与订单内商品（product.farmer_id）
--       不一致，而销量统计 / 可行性分析按 orders.farmer_id 过滤，
--       导致商家视角少算、把别家商品的销量算到自己头上。
-- 规则：
--   1) 仅订正「一单内所有商品同属一个商家」的订单（安全）；
--   2) 一单混多店的订单不在此脚本处理（本项目仅 ZS202611266710 一笔，
--      且该单未支付、已取消，不参与统计）。
-- 执行前请确认已备份（步骤 1）。
-- ============================================================

-- 1) 备份原 farmer_id（仅存 id + farmer_id，便于回滚）
CREATE TABLE IF NOT EXISTS `orders_farmer_bak_20261207` AS
SELECT `id`, `farmer_id`
FROM `orders`;

-- 2) 订正：把订单的 farmer_id 对齐到其明细商品的归属商家
UPDATE `orders` o
JOIN (
    SELECT o2.`id` AS order_id,
           MAX(p.`farmer_id`) AS owner
    FROM `orders` o2
    JOIN `order_item` i ON i.`order_id` = o2.`id`
    JOIN `product` p ON p.`id` = i.`product_id`
    WHERE o2.`deleted` = 0
    GROUP BY o2.`id`
    HAVING COUNT(DISTINCT p.`farmer_id`) = 1
) t ON t.order_id = o.`id`
SET o.`farmer_id` = t.owner
WHERE o.`farmer_id` <> t.owner;

-- 3) 校验：剩余不一致的订单（预期只剩混店订单，本库为 1 笔且已取消）
SELECT o.`id`, o.`order_no`, o.`farmer_id`, o.`pay_status`, o.`order_status`
FROM `orders` o
JOIN `order_item` i ON i.`order_id` = o.`id`
JOIN `product` p ON p.`id` = i.`product_id`
WHERE o.`deleted` = 0
GROUP BY o.`id`, o.`order_no`, o.`farmer_id`, o.`pay_status`, o.`order_status`
HAVING COUNT(DISTINCT p.`farmer_id`) > 1;

-- 4) 回滚（如需）：
-- UPDATE `orders` o JOIN `orders_farmer_bak_20261207` b ON b.`id` = o.`id`
-- SET o.`farmer_id` = b.`farmer_id`;
