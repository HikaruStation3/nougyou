package com.nougyou.wallet.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nougyou.wallet.entity.WalletTransaction;
import org.apache.ibatis.annotations.Mapper;

/**
 * 钱包流水 CRUD（只写不改）。
 */
@Mapper
public interface WalletTransactionMapper extends BaseMapper<WalletTransaction> {
}
