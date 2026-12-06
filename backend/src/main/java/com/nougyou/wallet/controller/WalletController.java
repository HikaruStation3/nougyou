package com.nougyou.wallet.controller;

import com.nougyou.common.api.ApiResponse;
import com.nougyou.common.page.PageResult;
import com.nougyou.security.SecurityUtils;
import com.nougyou.wallet.dto.RechargeForm;
import com.nougyou.wallet.dto.RechargeQueryVO;
import com.nougyou.wallet.dto.RechargeResultVO;
import com.nougyou.wallet.dto.WalletTransactionVO;
import com.nougyou.wallet.dto.WalletTxnQuery;
import com.nougyou.wallet.dto.WalletVO;
import com.nougyou.wallet.dto.WithdrawForm;
import com.nougyou.wallet.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 我的钱包：余额、流水、充值、提现。
 * <p>
 * 充值优先走支付宝沙箱（RC 前缀充值单，回跳后由 /pay/alipay/query 查单入账）；
 * 未配置沙箱时自动降级为模拟到账，保证演示链路完整。
 */
@RestController
@RequestMapping({"/api/v1/wallet", "/api/wallet"})
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @GetMapping
    @PreAuthorize("hasAuthority('wallet:view')")
    public ApiResponse<WalletVO> wallet() {
        return ApiResponse.ok(walletService.getWallet(SecurityUtils.currentUser().userId()));
    }

    @GetMapping("/transactions")
    @PreAuthorize("hasAuthority('wallet:view')")
    public ApiResponse<PageResult<WalletTransactionVO>> transactions(WalletTxnQuery query) {
        return ApiResponse.ok(walletService.pageTransactions(
                SecurityUtils.currentUser().userId(), query));
    }

    @PostMapping("/recharge")
    @PreAuthorize("hasAuthority('wallet:recharge')")
    public ApiResponse<RechargeResultVO> recharge(@Valid @RequestBody RechargeForm form) {
        return ApiResponse.ok(walletService.recharge(
                SecurityUtils.currentUser().userId(), form));
    }

    @PostMapping("/withdraw")
    @PreAuthorize("hasAuthority('wallet:withdraw')")
    public ApiResponse<WalletVO> withdraw(@Valid @RequestBody WithdrawForm form) {
        return ApiResponse.ok(walletService.withdraw(
                SecurityUtils.currentUser().userId(), form));
    }

    /** 沙箱充值单状态，门户轮询用；也供测试直接查询 */
    @GetMapping("/recharge/{rechargeNo}")
    @PreAuthorize("hasAuthority('wallet:view')")
    public ApiResponse<RechargeQueryVO> rechargeStatus(@PathVariable String rechargeNo) {
        return ApiResponse.ok(walletService.queryRecharge(
                rechargeNo, SecurityUtils.currentUser().userId()));
    }
}
