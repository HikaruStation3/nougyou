package com.nougyou.wallet.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nougyou.common.exception.BusinessException;
import com.nougyou.common.page.PageResult;
import com.nougyou.payment.service.AlipayService;
import com.nougyou.wallet.dto.RechargeForm;
import com.nougyou.wallet.dto.RechargeQueryVO;
import com.nougyou.wallet.dto.RechargeResultVO;
import com.nougyou.wallet.dto.WalletTransactionVO;
import com.nougyou.wallet.dto.WalletTxnQuery;
import com.nougyou.wallet.dto.WalletVO;
import com.nougyou.wallet.dto.WithdrawForm;
import com.nougyou.wallet.entity.UserWallet;
import com.nougyou.wallet.entity.WalletRecharge;
import com.nougyou.wallet.entity.WalletTransaction;
import com.nougyou.wallet.mapper.UserWalletMapper;
import com.nougyou.wallet.mapper.WalletRechargeMapper;
import com.nougyou.wallet.mapper.WalletTransactionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 我的钱包：余额、流水、充值（支付宝沙箱 / 模拟）、提现（模拟）、
 * 余额支付扣款与售后退款入账。
 * <p>
 * 所有余额变动都在事务内先锁行（SELECT ... FOR UPDATE）再计算，
 * 余额与流水同事务提交，避免并发超扣和「钱变了没记录」。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final DateTimeFormatter NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    /** 模拟充值/提现的备注，页面上直接展示，说明不是真实资金 */
    private static final String MOCK_RECHARGE_REMARK = "模拟充值（未配置支付宝沙箱）";

    private final UserWalletMapper walletMapper;
    private final WalletTransactionMapper txnMapper;
    private final WalletRechargeMapper rechargeMapper;
    private final AlipayService alipayService;

    /** 钱包概览；首次访问自动开一个零余额账户 */
    public WalletVO getWallet(Long userId) {
        UserWallet wallet = ensureWallet(userId);
        return toVO(wallet);
    }

    /** 流水分页，按时间倒序 */
    public PageResult<WalletTransactionVO> pageTransactions(Long userId, WalletTxnQuery query) {
        long pageNum = Math.max(query.getPageNum(), 1);
        long pageSize = Math.min(Math.max(query.getPageSize(), 1), MAX_PAGE_SIZE);
        var wrapper = Wrappers.<WalletTransaction>lambdaQuery()
                .eq(WalletTransaction::getUserId, userId);
        if (query.getType() != null) {
            wrapper.eq(WalletTransaction::getType, query.getType());
        }
        wrapper.orderByDesc(WalletTransaction::getCreateTime).orderByDesc(WalletTransaction::getId);
        Page<WalletTransaction> page = txnMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return new PageResult<>(page.getRecords().stream().map(this::toVO).toList(), page.getTotal());
    }

    /**
     * 充值。
     * <p>
     * 支付宝三要素齐全时生成沙箱收银台地址（RC 前缀充值单）；
     * 未配置时直接入账，保证没有沙箱密钥也能演示钱包全链路。
     */
    @Transactional
    public RechargeResultVO recharge(Long userId, RechargeForm form) {
        BigDecimal amount = money(form.getAmount());
        UserWallet wallet = ensureWallet(userId);

        if (!alipayService.isReady()) {
            UserWallet locked = lockWallet(userId);
            BigDecimal before = locked.getBalance();
            UserWallet updated = change(locked, amount, WalletTransaction.TYPE_RECHARGE, true);
            writeTxn(updated, WalletTransaction.TYPE_RECHARGE, amount, before,
                    updated.getBalance(), "RECHARGE", null, MOCK_RECHARGE_REMARK);
            return new RechargeResultVO(null, amount, true, null, updated.getBalance(), false);
        }

        WalletRecharge recharge = new WalletRecharge();
        recharge.setRechargeNo(nextNo(WalletRecharge.NO_PREFIX));
        recharge.setUserId(userId);
        recharge.setAmount(amount);
        recharge.setStatus(WalletRecharge.STATUS_PENDING);
        recharge.setCreateTime(LocalDateTime.now());
        rechargeMapper.insert(recharge);

        String payUrl = alipayService.pagePayUrl(recharge.getRechargeNo(),
                "钱包充值-" + recharge.getRechargeNo(), amount);
        return new RechargeResultVO(recharge.getRechargeNo(), amount, false, payUrl,
                wallet.getBalance(), alipayService.isSandbox());
    }

    /**
     * 沙箱查单并落账。前端从收银台跳回后调用；异步通知也走这里，天然幂等。
     */
    @Transactional
    public RechargeQueryVO queryRecharge(String rechargeNo, Long userId) {
        WalletRecharge recharge = requireRecharge(rechargeNo);
        if (!recharge.getUserId().equals(userId)) {
            throw new BusinessException("无权查看该充值单");
        }
        if (WalletRecharge.STATUS_PAID == recharge.getStatus()) {
            return new RechargeQueryVO(rechargeNo, recharge.getAmount(), recharge.getStatus(),
                    true, recharge.getTradeNo(), null);
        }

        AlipayService.TradeResult result = alipayService.query(rechargeNo);
        if (!result.verified()) {
            return new RechargeQueryVO(rechargeNo, recharge.getAmount(), recharge.getStatus(),
                    false, null, result.message());
        }
        if (!result.paid()) {
            return new RechargeQueryVO(rechargeNo, recharge.getAmount(), recharge.getStatus(),
                    false, null, "尚未在支付宝完成付款");
        }
        WalletRecharge paid = creditRecharge(rechargeNo, result.tradeNo(), result.amount());
        return new RechargeQueryVO(rechargeNo, paid.getAmount(), paid.getStatus(),
                true, paid.getTradeNo(), null);
    }

    /**
     * 异步通知入账（仅公网部署时支付宝会调用）。金额必须与充值单一致。
     */
    @Transactional
    public void confirmRecharge(String rechargeNo, String tradeNo, BigDecimal paidAmount) {
        creditRecharge(rechargeNo, tradeNo, paidAmount);
    }

    /** 提现：演示环境为模拟到账，直接扣余额并记流水 */
    @Transactional
    public WalletVO withdraw(Long userId, WithdrawForm form) {
        BigDecimal amount = money(form.getAmount());
        UserWallet locked = lockWallet(userId);
        if (locked.getBalance().compareTo(amount) < 0) {
            throw new BusinessException("余额不足，当前可用 ￥" + locked.getBalance().toPlainString());
        }
        BigDecimal before = locked.getBalance();
        UserWallet updated = change(locked, amount, WalletTransaction.TYPE_WITHDRAW, false);
        String account = form.getAccount() == null || form.getAccount().isBlank()
                ? "支付宝" : form.getAccount().trim();
        writeTxn(updated, WalletTransaction.TYPE_WITHDRAW, amount, before,
                updated.getBalance(), "WITHDRAW", null, "提现到 " + account + "（模拟到账）");
        return toVO(updated);
    }

    /**
     * 余额支付扣款。由 OrderService 在支付事务内调用，余额不足直接抛业务异常。
     */
    @Transactional
    public void pay(Long userId, BigDecimal amount, String bizType, Long bizId, String remark) {
        BigDecimal money = money(amount);
        if (money.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        UserWallet locked = lockWallet(userId);
        if (locked.getBalance().compareTo(money) < 0) {
            throw new BusinessException("余额不足，当前可用 ￥" + locked.getBalance().toPlainString());
        }
        BigDecimal before = locked.getBalance();
        UserWallet updated = change(locked, money, WalletTransaction.TYPE_EXPENSE, false);
        writeTxn(updated, WalletTransaction.TYPE_EXPENSE, money, before,
                updated.getBalance(), bizType, bizId, remark);
    }

    /**
     * 售后退款入账。只在实际退款额大于 0 时调用，换货/咨询不会走这里。
     */
    @Transactional
    public void refund(Long userId, BigDecimal amount, String bizType, Long bizId, String remark) {
        BigDecimal money = money(amount);
        if (money.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        UserWallet locked = lockWallet(userId);
        BigDecimal before = locked.getBalance();
        UserWallet updated = change(locked, money, WalletTransaction.TYPE_REFUND, true);
        writeTxn(updated, WalletTransaction.TYPE_REFUND, money, before,
                updated.getBalance(), bizType, bizId, remark);
        log.info("售后退款入钱包：用户 {}，金额 {}，来源 {}", userId, money, bizId);
    }

    /**
     * 结算入账：委托分成、代销分成、自营货款都走这里。
     * <p>与退款的区别是流水类型记 5=结算收入，并累加 total_income，便于区分「赚的」和「退回来的」。</p>
     */
    @Transactional
    public void income(Long userId, BigDecimal amount, String bizType, Long bizId, String remark) {
        BigDecimal money = money(amount);
        if (money.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        UserWallet locked = lockWallet(userId);
        BigDecimal before = locked.getBalance();
        UserWallet updated = change(locked, money, WalletTransaction.TYPE_INCOME, true);
        writeTxn(updated, WalletTransaction.TYPE_INCOME, money, before,
                updated.getBalance(), bizType, bizId, remark);
        log.info("结算入账：用户 {}，金额 {}，来源 {}#{}", userId, money, bizType, bizId);
    }

    /* ============================ 内部实现 ============================ */

    private WalletRecharge creditRecharge(String rechargeNo, String tradeNo, BigDecimal paidAmount) {
        WalletRecharge recharge = requireRecharge(rechargeNo);
        if (WalletRecharge.STATUS_PAID == recharge.getStatus()) {
            return recharge;
        }
        if (paidAmount != null && money(paidAmount).compareTo(recharge.getAmount()) != 0) {
            throw new BusinessException("支付金额与充值单不一致，已拒绝入账");
        }
        // 条件更新抢占：并发的查单/通知只有一个能把状态从 0 改成 1
        int rows = rechargeMapper.update(null, Wrappers.<WalletRecharge>lambdaUpdate()
                .eq(WalletRecharge::getId, recharge.getId())
                .eq(WalletRecharge::getStatus, WalletRecharge.STATUS_PENDING)
                .set(WalletRecharge::getStatus, WalletRecharge.STATUS_PAID)
                .set(WalletRecharge::getTradeNo, tradeNo)
                .set(WalletRecharge::getPayTime, LocalDateTime.now()));
        if (rows == 0) {
            return requireRecharge(rechargeNo);
        }

        UserWallet locked = lockWallet(recharge.getUserId());
        BigDecimal before = locked.getBalance();
        UserWallet updated = change(locked, recharge.getAmount(), WalletTransaction.TYPE_RECHARGE, true);
        writeTxn(updated, WalletTransaction.TYPE_RECHARGE, recharge.getAmount(), before,
                updated.getBalance(), "RECHARGE", recharge.getId(),
                "支付宝沙箱充值 " + (tradeNo == null ? "" : tradeNo));
        return requireRecharge(rechargeNo);
    }

    /**
     * 计算并更新余额。income=true 表示入账（充值/退款），false 表示出账（消费/提现）。
     */
    private UserWallet change(UserWallet locked, BigDecimal amount, int type, boolean income) {
        BigDecimal before = locked.getBalance();
        BigDecimal after = income ? before.add(amount) : before.subtract(amount);
        UserWallet patch = new UserWallet();
        patch.setId(locked.getId());
        patch.setBalance(after);
        if (type == WalletTransaction.TYPE_RECHARGE) {
            patch.setTotalRecharge(locked.getTotalRecharge().add(amount));
        }
        if (type == WalletTransaction.TYPE_EXPENSE || type == WalletTransaction.TYPE_WITHDRAW) {
            patch.setTotalExpense(locked.getTotalExpense().add(amount));
        }
        if (type == WalletTransaction.TYPE_INCOME) {
            patch.setTotalIncome(locked.getTotalIncome().add(amount));
        }
        walletMapper.updateById(patch);
        locked.setBalance(after);
        if (patch.getTotalRecharge() != null) {
            locked.setTotalRecharge(patch.getTotalRecharge());
        }
        if (patch.getTotalExpense() != null) {
            locked.setTotalExpense(patch.getTotalExpense());
        }
        if (patch.getTotalIncome() != null) {
            locked.setTotalIncome(patch.getTotalIncome());
        }
        return locked;
    }

    private void writeTxn(UserWallet wallet, int type, BigDecimal amount, BigDecimal before,
                          BigDecimal after, String bizType, Long bizId, String remark) {
        WalletTransaction txn = new WalletTransaction();
        txn.setTxnNo(nextNo("WT"));
        txn.setUserId(wallet.getUserId());
        txn.setType(type);
        txn.setAmount(amount);
        txn.setBalanceBefore(before);
        txn.setBalanceAfter(after);
        txn.setBizType(bizType);
        txn.setBizId(bizId);
        txn.setRemark(remark);
        txn.setCreateTime(LocalDateTime.now());
        txnMapper.insert(txn);
    }

    private UserWallet lockWallet(Long userId) {
        ensureWallet(userId);
        UserWallet wallet = walletMapper.lockByUserId(userId);
        if (wallet == null) {
            throw new BusinessException("钱包账户初始化失败，请稍后重试");
        }
        return wallet;
    }

    private UserWallet ensureWallet(Long userId) {
        walletMapper.insertIgnore(userId);
        UserWallet wallet = walletMapper.selectOne(Wrappers.<UserWallet>lambdaQuery()
                .eq(UserWallet::getUserId, userId).last("limit 1"));
        if (wallet == null) {
            throw new BusinessException("钱包账户初始化失败，请稍后重试");
        }
        return wallet;
    }

    private WalletRecharge requireRecharge(String rechargeNo) {
        WalletRecharge recharge = rechargeMapper.selectOne(Wrappers.<WalletRecharge>lambdaQuery()
                .eq(WalletRecharge::getRechargeNo, rechargeNo).last("limit 1"));
        if (recharge == null) {
            throw new BusinessException("充值单不存在");
        }
        return recharge;
    }

    private WalletVO toVO(UserWallet wallet) {
        return new WalletVO(wallet.getUserId(), wallet.getBalance(),
                wallet.getTotalRecharge(), wallet.getTotalExpense(),
                wallet.getTotalIncome() == null ? BigDecimal.ZERO : wallet.getTotalIncome());
    }

    private WalletTransactionVO toVO(WalletTransaction txn) {
        return new WalletTransactionVO(txn.getId(), txn.getTxnNo(), txn.getType(),
                typeName(txn.getType()), txn.getAmount(), txn.getBalanceBefore(), txn.getBalanceAfter(),
                txn.getBizType(), txn.getRemark(), txn.getCreateTime());
    }

    private static String typeName(Integer type) {
        if (type == null) {
            return "未知";
        }
        return switch (type) {
            case WalletTransaction.TYPE_RECHARGE -> "充值";
            case WalletTransaction.TYPE_EXPENSE -> "消费";
            case WalletTransaction.TYPE_REFUND -> "退款";
            case WalletTransaction.TYPE_WITHDRAW -> "提现";
            case WalletTransaction.TYPE_INCOME -> "结算收入";
            default -> "未知";
        };
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String nextNo(String prefix) {
        return prefix + LocalDateTime.now().format(NO_TIME)
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }
}
