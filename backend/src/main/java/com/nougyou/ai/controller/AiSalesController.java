package com.nougyou.ai.controller;

import com.nougyou.ai.dto.AiAnalysisVO;
import com.nougyou.ai.dto.SalesAnalysisRequest;
import com.nougyou.ai.dto.SalesStatResultVO;
import com.nougyou.ai.dto.ShopCheckRequest;
import com.nougyou.ai.dto.ShopCheckVO;
import com.nougyou.ai.dto.ShopOptionVO;
import com.nougyou.ai.service.AiSalesService;
import com.nougyou.common.api.ApiResponse;
import com.nougyou.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 销售统计与分析接口（FR-027 / FR-028）+ 店铺经营体检。
 * <p>
 * 数据范围按角色区分：农户商家只能看本店（传入的 shopId 会被忽略，防越权）；
 * 管理员（ROLE_ADMIN）为平台视角，可通过 shopId 缩小到某一家店铺，不传则汇总全平台。
 */
@RestController
@RequestMapping("/api/v1/ai/sales")
@RequiredArgsConstructor
public class AiSalesController {

    private final AiSalesService salesService;

    /**
     * 店铺下拉选项：管理员拿到全部店铺，农户商家只拿到自己。
     */
    @GetMapping("/shops")
    @PreAuthorize("hasAuthority('ai:salesStat')")
    public ApiResponse<List<ShopOptionVO>> shops() {
        Long userId = SecurityUtils.currentUser().userId();
        return ApiResponse.ok(salesService.shopOptions(isAdmin() ? null : userId));
    }

    @GetMapping("/stat")
    @PreAuthorize("hasAuthority('ai:salesStat')")
    public ApiResponse<SalesStatResultVO> stat(@RequestParam(required = false) Long shopId,
                                               @RequestParam(required = false) Long productId,
                                               @RequestParam(required = false) String startDate,
                                               @RequestParam(required = false) String endDate,
                                               @RequestParam(required = false) String groupBy) {
        Long userId = SecurityUtils.currentUser().userId();
        return ApiResponse.ok(salesService.stat(
                scopeFarmerId(userId, shopId), productId, startDate, endDate, groupBy));
    }

    @PostMapping("/analysis")
    @PreAuthorize("hasAuthority('ai:analysis')")
    public ApiResponse<AiAnalysisVO> analysis(@Valid @RequestBody SalesAnalysisRequest request) {
        Long userId = SecurityUtils.currentUser().userId();
        return ApiResponse.ok(salesService.analysis(scopeFarmerId(userId, null), userId, request));
    }

    /**
     * 店铺经营体检：主体是店铺，产出「这家店经营是否健康、风险在哪」。
     */
    @PostMapping("/shop-check")
    @PreAuthorize("hasAuthority('ai:salesStat')")
    public ApiResponse<ShopCheckVO> shopCheck(@RequestBody(required = false) ShopCheckRequest request) {
        Long userId = SecurityUtils.currentUser().userId();
        // 管理员必须显式给出 shopId；农户商家一律用自身 id，忽略传入值
        Long shopId = isAdmin() ? (request == null ? null : request.shopId()) : userId;
        return ApiResponse.ok(salesService.shopCheck(shopId, userId, request));
    }

    private static boolean isAdmin() {
        return SecurityUtils.hasAuthority("ROLE_ADMIN");
    }

    /**
     * 统计范围：管理员返回 shopId（null = 平台全量），其余账号返回自身 userId。
     */
    private static Long scopeFarmerId(Long userId, Long shopId) {
        return isAdmin() ? shopId : userId;
    }
}
