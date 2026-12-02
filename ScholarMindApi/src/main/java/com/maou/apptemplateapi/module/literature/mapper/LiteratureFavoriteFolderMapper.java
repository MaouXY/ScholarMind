package com.maou.apptemplateapi.module.literature.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.maou.apptemplateapi.module.literature.entity.LiteratureFavoriteFolder;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LiteratureFavoriteFolderMapper extends BaseMapper<LiteratureFavoriteFolder> {

    /**
     * 物理删除某用户的某个收藏夹（连同同名历史逻辑删除的残留行）。
     *
     * 背景：表上的唯一索引是 (user_id, name, deleted)。若删夹走逻辑删除，
     * 反复「建「待读」→ 删 → 再建「待读」→ 再删」时，第二次删夹会把 deleted 再置为 1，
     * 与上一轮遗留的 deleted=1 行冲突，抛 DuplicateKeyException，对外表现为 HTTP 500。
     * 收藏夹只是一层分组标签，不需要审计留痕，因此删除改为物理删除，保证任意轮次都幂等。
     * 按 (user_id, name) 而不是按 id 删除：可一并清掉历史逻辑删除残留行，使唯一索引不再被占用
     * （同名校验只认 deleted=0，「建 → 删 → 建」的合法流程不会因此被误拦）。
     */
    @Delete("DELETE FROM literature_favorite_folder WHERE user_id = #{userId} AND name = #{name}")
    int hardDeleteByUserAndName(@Param("userId") Long userId, @Param("name") String name);
}
