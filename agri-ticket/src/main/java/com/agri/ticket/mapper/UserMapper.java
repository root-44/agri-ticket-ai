package com.agri.ticket.mapper;

import com.agri.ticket.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户表的数据访问层（Dao 层）。
 *
 * 这个接口一行方法都没写，但已经白得 17 个方法，全部来自 BaseMapper：
 *   selectById(id)       -> SELECT * FROM `user` WHERE id = ?
 *   selectList(wrapper)  -> SELECT * FROM `user` WHERE ...
 *   insert(user)         -> INSERT INTO `user` (...)
 *   updateById(user)     -> UPDATE `user` SET ... WHERE id = ?
 *   deleteById(id)       -> DELETE FROM `user` WHERE id = ?
 *
 * 原理：@Mapper 让 MyBatis 在启动时用【动态代理】为这个接口生成实现类，
 *      代理对象会根据方法名和你实体上的注解，在运行时拼出真正的 SQL。
 *      所以接口没有实现类也能调用 —— 你项目里以后看到"只有接口没有实现"的 Mapper，
 *      就是 MyBatis 干的。
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
