package com.nougyou.ai.mapper;

import com.nougyou.ai.dto.ShopOptionVO;
import com.nougyou.ai.dto.row.ShopNameRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 店铺展示名查询：销量统计与管理端分析需要标明「商品属于哪家店铺」，
 * 否则平台视角下的备货建议没有接收方。
 */
@Mapper
public interface AiShopNameMapper {

    @Select("""
            <script>
            SELECT u.id AS userId,
                   COALESCE(NULLIF(d.name, ''), NULLIF(u.nickname, ''), u.username) AS shopName
            FROM sys_user u
            LEFT JOIN sys_dept d ON d.id = u.dept_id
            WHERE u.deleted = 0
              AND u.id IN
              <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<ShopNameRow> selectShopNames(@Param("ids") Collection<Long> ids);

    /**
     * 店铺下拉选项：管理员查全部商家账号，商品多的排前面。
     * <p>
     * 仅保留有商品的账号：种子数据里个别买家账号 role_id 也标成了农户商家，
     * 且 farmer04/farmer05 尚未开店，直接按「有商品」过滤最稳。
     */
    @Select("""
            SELECT u.id AS farmerId,
                   COALESCE(NULLIF(d.name, ''), NULLIF(u.nickname, ''), u.username) AS shopName,
                   (SELECT COUNT(*) FROM product p WHERE p.farmer_id = u.id AND p.deleted = 0) AS productCount
            FROM sys_user u
            LEFT JOIN sys_dept d ON d.id = u.dept_id
            WHERE u.deleted = 0
              AND u.role_id = 3
            HAVING productCount > 0
            ORDER BY productCount DESC, u.id
            """)
    List<ShopOptionVO> selectShopOptions();

    /**
     * 单个店铺选项（农户商家定位自己的店铺用）。
     */
    @Select("""
            SELECT u.id AS farmerId,
                   COALESCE(NULLIF(d.name, ''), NULLIF(u.nickname, ''), u.username) AS shopName,
                   (SELECT COUNT(*) FROM product p WHERE p.farmer_id = u.id AND p.deleted = 0) AS productCount
            FROM sys_user u
            LEFT JOIN sys_dept d ON d.id = u.dept_id
            WHERE u.deleted = 0
              AND u.id = #{farmerId}
            """)
    ShopOptionVO selectShopOption(@Param("farmerId") Long farmerId);
}
