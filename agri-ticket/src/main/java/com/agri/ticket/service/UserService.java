package com.agri.ticket.service;

import com.agri.ticket.entity.User;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * 用户业务层【接口】：只声明"能干什么"，不写怎么干。
 *
 * 继承 IService<User> 后白得一批通用业务方法：getById / save / updateById / removeById / list / page ...
 * 这就是为什么 Service 层几乎不用自己写简单 CRUD —— 通用能力在父接口里，复杂业务才自己加方法。
 *
 * 【为什么必须先写接口再写实现类】（面试题）
 *   1. Controller 只依赖接口，不依赖具体实现 -> 将来换实现（加 Redis 缓存版、换成远程调用版），
 *      Controller 一行都不用改；
 *   2. Spring 的 AOP（事务、日志）默认基于接口生成代理对象，写接口更顺；
 *   3. 团队协作时，接口就是契约，前后端/多人并行开发互不阻塞。
 */
public interface UserService extends IService<User> {

    /**
     * 按登录名查用户，登录功能要用（会走建表时创建的 uk_username 唯一索引）
     * @param username 登录名
     * @return 查到返回 User，查不到返回 null
     */
    User getByUsername(String username);
}
