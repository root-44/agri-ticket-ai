package com.agri.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户实体：一个 User 对象 = 数据库 user 表的一行记录。
 *
 * 为什么不手写 getter/setter：
 *   Lombok 的注解在【编译期】生成代码，编译出来的 .class 里有完整方法，
 *   源码里看不到，所以代码干净。
 *
 * @Data               -> 生成所有字段的 getter/setter、toString、equals、hashCode
 * @NoArgsConstructor  -> 生成无参构造器。MyBatis 查库时是"先 new 空对象，再反射塞值"，必须有它
 * @TableName          -> 告诉 MyBatis-Plus 这个类对应哪张表。user 在 SQL 里容易和关键字撞车，
 *                        用反引号包起来，生成的 SQL 就是 SELECT ... FROM `user`，最稳
 */
@Data
@NoArgsConstructor
@TableName("`user`")
public class User {

    /**
     * 主键，MySQL 里是 BIGINT AUTO_INCREMENT -> Java 用 Long 接
     * @TableId(type = IdType.AUTO)：主键由数据库自增生成，插入时不用自己给值
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录名，唯一 */
    private String username;

    /**
     * 密码：存的是 BCrypt 加密后的密文，永远不存明文
     * @JsonIgnore：Jackson 转 JSON 时直接跳过这个字段，防止密码密文返回给前端
     * （这是昨天提到的漏洞，现在补上了）
     */
    @JsonIgnore
    private String password;

    /** 真实姓名（表字段 real_name，靠驼峰映射自动对应） */
    private String realName;

    /** 手机号 */
    private String phone;

    /** 角色：1=农户 2=维修师傅 3=管理员。用 Integer 而不是 int，因为数据库里可能为 NULL */
    private Integer role;

    /** 状态：1=正常 0=禁用 */
    private Integer status;

    /** 创建时间：数据库 DATETIME -> Java 用 LocalDateTime（JDK8 之后的时间类型，线程安全） */
    private LocalDateTime createTime;

    /** 更新时间：数据库里配了 ON UPDATE CURRENT_TIMESTAMP，改记录时由 MySQL 自动刷新 */
    private LocalDateTime updateTime;
}
