package com.nougyou.wallet.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nougyou.wallet.entity.UserWallet;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 钱包账户 CRUD。余额变动统一用行锁读取，避免并发超扣。
 */
@Mapper
public interface UserWalletMapper extends BaseMapper<UserWallet> {

    /** 首次访问钱包时补一条零余额账户，并发安全 */
    @Insert("INSERT IGNORE INTO user_wallet(user_id, balance, total_recharge, total_expense) "
            + "VALUES(#{userId}, 0.00, 0.00, 0.00)")
    int insertIgnore(@Param("userId") Long userId);

    /** 事务内锁定账户行，读出后再计算，保证扣款不超支 */
    @Select("SELECT * FROM user_wallet WHERE user_id = #{userId} FOR UPDATE")
    UserWallet lockByUserId(@Param("userId") Long userId);
}
