package com.xiaohongshu.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaohongshu.post.entity.Post;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 笔记Mapper接口
 */
public interface PostMapper extends BaseMapper<Post> {

    @Select("SELECT * FROM post WHERE id = #{postId} AND deleted = 0 FOR UPDATE")
    Post selectForUpdate(@Param("postId") Long postId);

    @Select("""
            SELECT p.* FROM post p
            JOIN user_follow f ON f.follow_user_id = p.user_id
            WHERE f.user_id = #{viewerId} AND p.status = 1 AND p.deleted = 0
            ORDER BY p.create_time DESC, p.id DESC
            """)
    Page<Post> selectFollowingPosts(Page<Post> page, @Param("viewerId") Long viewerId);

    @Select("""
            SELECT p.user_id FROM post p
            JOIN user_follow f ON f.follow_user_id = p.user_id
            JOIN sys_user u ON u.id = p.user_id AND u.deleted = 0
            WHERE f.user_id = #{viewerId} AND p.status = 1 AND p.deleted = 0
            GROUP BY p.user_id
            ORDER BY MAX(p.create_time) DESC, p.user_id DESC
            LIMIT 10
            """)
    List<Long> selectFollowingAuthorIds(@Param("viewerId") Long viewerId);
}
