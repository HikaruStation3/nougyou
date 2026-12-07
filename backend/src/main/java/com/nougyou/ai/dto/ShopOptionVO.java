package com.nougyou.ai.dto;

/**
 * 统计页「店铺」筛选选项。
 *
 * @param farmerId     商家账号 id，作为统计的 shopId 使用
 * @param shopName     店铺展示名（部门名 → 昵称 → 账号）
 * @param productCount 在架/全部商品数，用于下拉排序
 */
public record ShopOptionVO(Long farmerId, String shopName, int productCount) {
}
