package com.nougyou.ai.dto;

/**
 * 店铺经营体检请求。
 *
 * @param shopId    目标店铺（商家账号 id）。管理员必填；农户商家传值会被忽略，强制用自身 id
 * @param months    统计跨度（月），默认 6
 * @param sessionId 传入已有会话可继续追问
 */
public record ShopCheckRequest(Long shopId, Integer months, Long sessionId) {
}
