package com.xiaohongshu.interact.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.xiaohongshu.interact.entity.UserAction;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 用户行为Mapper接口
 */
public interface UserActionMapper extends BaseMapper<UserAction> {

    @Select("""
            SELECT COUNT(*)
            FROM user_action a
            JOIN post p ON p.id = a.target_id AND p.deleted = 0 AND p.status = 1
            WHERE a.user_id = #{userId} AND a.target_type = 1 AND a.action_type = #{actionType}
            """)
    long countActivePostActions(@Param("userId") Long userId, @Param("actionType") int actionType);
}
