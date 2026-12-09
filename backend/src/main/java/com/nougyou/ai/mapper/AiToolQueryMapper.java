package com.nougyou.ai.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 工具链专用统计查询。角色口径按 sys_role.code 判断，不硬编码角色主键。
 */
@Mapper
public interface AiToolQueryMapper {

    @Select("""
            SELECT COUNT(*)
            FROM sys_user u
            JOIN sys_role r ON r.id = u.role_id
            WHERE u.deleted = 0 AND u.status = 1 AND r.code = #{roleCode}
            """)
    long countUsersByRole(@Param("roleCode") String roleCode);
}
