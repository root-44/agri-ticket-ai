package com.agri.ticket.service.impl;

import com.agri.ticket.entity.User;
import com.agri.ticket.mapper.UserMapper;
import com.agri.ticket.service.UserService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * 用户业务层【实现类】。
 *
 * @Service：把这个类注册成 Bean，Spring 启动时 new 出来放进容器，
 *           这样 UserController 里的 @Autowired 才能找到它。
 *
 * extends ServiceImpl<UserMapper, User>：把 Mapper 和实体类型告诉父类，
 *   父类里就准备好了 baseMapper 字段（也就是 UserMapper 的代理对象），
 *   所以下面直接 getOne(...) 就能查库，不用自己 @Autowired UserMapper。
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    /**
     * 按登录名查一条。
     *
     * Wrappers.lambdaQuery()：MyBatis-Plus 的条件构造器，链式拼 WHERE 条件，
     *   最终生成 SQL：SELECT id, username, ... FROM `user` WHERE username = ?
     *   用 User::getUsername 这种"方法引用"指定字段，字段名写错编译期就报错；
     *   而 .eq("username", x) 这种字符串写法，写错只能等运行时才炸。
     *
     * getOne 查不到时返回 null；如果查出多条会抛异常（username 有唯一索引，不会出现多条）
     */
    @Override
    public User getByUsername(String username) {
        return getOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
    }
}
