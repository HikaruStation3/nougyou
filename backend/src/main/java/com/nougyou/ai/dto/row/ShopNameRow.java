package com.nougyou.ai.dto.row;

/**
 * 商家 id → 店铺展示名。取值顺序：部门名（店铺注册名）→ 昵称 → 账号。
 */
public record ShopNameRow(Long userId, String shopName) {
}
