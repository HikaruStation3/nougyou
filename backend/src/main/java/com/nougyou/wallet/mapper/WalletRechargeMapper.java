package com.nougyou.wallet.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nougyou.wallet.entity.WalletRecharge;
import org.apache.ibatis.annotations.Mapper;

/**
 * 沙箱充值单 CRUD。
 */
@Mapper
public interface WalletRechargeMapper extends BaseMapper<WalletRecharge> {
}
