-- =====================================================================
-- 农机售后服务 AI 工单系统 - 建库建表脚本
-- 执行方式（IDEA Database 面板打开本文件 -> 选中全部 -> 执行）
-- 字符集统一 utf8mb4：支持中文 + emoji，utf8 不支持 emoji
-- =====================================================================

CREATE DATABASE IF NOT EXISTS agri_ticket
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_general_ci;

USE agri_ticket;

-- 先删后建，方便反复调试（顺序：先删子表，再删父表）
DROP TABLE IF EXISTS ticket_event;
DROP TABLE IF EXISTS tool_call_log;
DROP TABLE IF EXISTS message;
DROP TABLE IF EXISTS ticket;
DROP TABLE IF EXISTS conversation;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS faq;
DROP TABLE IF EXISTS `user`;

-- ---------------------------------------------------------------------
-- 1. user 用户表
-- ---------------------------------------------------------------------
CREATE TABLE `user` (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL                COMMENT '登录名，唯一',
    password    VARCHAR(100) NOT NULL                COMMENT 'BCrypt 密文，长度固定 60',
    real_name   VARCHAR(50)           DEFAULT NULL   COMMENT '真实姓名',
    phone       VARCHAR(20)           DEFAULT NULL   COMMENT '手机号',
    role        TINYINT      NOT NULL DEFAULT 1      COMMENT '1=农户 2=维修师傅 3=管理员',
    status      TINYINT      NOT NULL DEFAULT 1      COMMENT '1=正常 0=禁用',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username) COMMENT '登录名唯一索引，登录查询走它'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户表';

-- ---------------------------------------------------------------------
-- 2. orders 农机订单表（一台农机 = 一条订单，报修时用它判断是否在保）
-- ---------------------------------------------------------------------
CREATE TABLE orders (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no      VARCHAR(32) NOT NULL                COMMENT '订单号',
    user_id       BIGINT      NOT NULL                COMMENT '下单用户',
    machine_model VARCHAR(100)         DEFAULT NULL   COMMENT '农机型号',
    machine_sn    VARCHAR(64)          DEFAULT NULL   COMMENT '机身编号',
    buy_time      DATE                 DEFAULT NULL   COMMENT '购买日期',
    warranty_end  DATE                 DEFAULT NULL   COMMENT '保修截止日期，判断在保的关键字段',
    status        TINYINT     NOT NULL DEFAULT 1      COMMENT '1=正常 0=已退',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user_id (user_id) COMMENT '按用户查他的农机列表'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '农机订单表';

-- ---------------------------------------------------------------------
-- 3. conversation 会话表（一次聊天 = 一个会话）
-- ---------------------------------------------------------------------
CREATE TABLE conversation (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT       NOT NULL                COMMENT '所属用户',
    title       VARCHAR(100)          DEFAULT NULL   COMMENT '会话标题，取首条消息前 20 字',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user_id (user_id) COMMENT '用户打开会话列表：按 user_id 查其所有会话'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '会话表';

-- ---------------------------------------------------------------------
-- 4. message 消息表（一条提问或一条回答 = 一条记录）
-- ---------------------------------------------------------------------
CREATE TABLE message (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    conversation_id BIGINT      NOT NULL                COMMENT '所属会话',
    role            VARCHAR(20) NOT NULL                COMMENT 'user/assistant/tool，对应大模型的消息角色',
    content         TEXT                 DEFAULT NULL   COMMENT '消息正文，TEXT 因为回答可能很长',
    create_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_conversation_id (conversation_id) COMMENT '按会话查历史消息，必须走索引否则全表扫'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '消息表';

-- ---------------------------------------------------------------------
-- 5. ticket 工单表（系统的核心业务表）
-- ---------------------------------------------------------------------
CREATE TABLE ticket (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    ticket_no       VARCHAR(32)  NOT NULL                COMMENT '工单号，对外展示用',
    user_id         BIGINT       NOT NULL                COMMENT '报修农户',
    order_id        BIGINT                DEFAULT NULL   COMMENT '关联农机订单',
    conversation_id BIGINT                DEFAULT NULL   COMMENT '来源会话，可追溯是哪次对话建的',
    fault_desc      VARCHAR(500)          DEFAULT NULL   COMMENT '故障描述，取自大模型抽取结果',
    address         VARCHAR(200)          DEFAULT NULL   COMMENT '报修地址',
    status          TINYINT      NOT NULL DEFAULT 0      COMMENT '0=草稿 1=已分配 2=处理中 3=已完成 4=已取消',
    assignee_id     BIGINT                DEFAULT NULL   COMMENT '维修师傅 user_id',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ticket_no (ticket_no),
    KEY idx_user_id (user_id)     COMMENT '农户查自己的工单',
    KEY idx_assignee (assignee_id) COMMENT '师傅查派给自己的工单',
    KEY idx_status (status)        COMMENT '后台按状态筛选，工单列表主查询条件'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '工单表';

-- ---------------------------------------------------------------------
-- 6. ticket_event 工单流转记录（每次状态变化留一条，只增不改）
-- ---------------------------------------------------------------------
CREATE TABLE ticket_event (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    ticket_id   BIGINT      NOT NULL                COMMENT '所属工单',
    from_status TINYINT              DEFAULT NULL   COMMENT '变更前状态，建单时为 NULL',
    to_status   TINYINT     NOT NULL                COMMENT '变更后状态',
    operator_id BIGINT               DEFAULT NULL   COMMENT '操作人，NULL 表示系统自动',
    remark      VARCHAR(255)         DEFAULT NULL   COMMENT '备注，例如"农户确认建单"',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_ticket_id (ticket_id) COMMENT '查某个工单的完整流转时间线'
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '工单流转记录表';

-- ---------------------------------------------------------------------
-- 7. tool_call_log 工具调用日志（大模型每次调工具都记一条，用于排错与演示）
-- ---------------------------------------------------------------------
CREATE TABLE tool_call_log (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    conversation_id BIGINT               DEFAULT NULL   COMMENT '所属会话',
    tool_name       VARCHAR(50) NOT NULL                COMMENT '工具名，如 queryOrder/queryWarranty/createTicketDraft',
    request_args    TEXT                 DEFAULT NULL   COMMENT '入参 JSON',
    response_result TEXT                 DEFAULT NULL   COMMENT '返回结果 JSON',
    success         TINYINT     NOT NULL DEFAULT 1      COMMENT '1=成功 0=失败',
    cost_ms         INT                  DEFAULT NULL   COMMENT '耗时毫秒，压测和优化用',
    create_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_conversation_id (conversation_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '工具调用日志表';

-- ---------------------------------------------------------------------
-- 8. faq 常见问题表（大模型超时/失败时的兜底答案来源）
-- ---------------------------------------------------------------------
CREATE TABLE faq (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    question    VARCHAR(255) NOT NULL                COMMENT '标准问题',
    answer      TEXT         NOT NULL                COMMENT '标准答案',
    category    VARCHAR(50)           DEFAULT NULL   COMMENT '分类：保修/保养/操作/收费',
    hit_count   INT          NOT NULL DEFAULT 0      COMMENT '被命中次数',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '常见问题表';

-- ---------------------------------------------------------------------
-- 种子数据：两个本地演示账号和一条订单，演示密码均为 123456
-- ---------------------------------------------------------------------
INSERT INTO `user` (username, password, real_name, phone, role, status)
VALUES ('farmer', '$2a$10$igd.qojUD7BwBBj.3WDmRO47TmDXPf3DP9bDL/6XIZO./hwE5XPg2', '演示农户', '13800000000', 1, 1);

INSERT INTO `user` (username, password, real_name, phone, role, status)
VALUES ('technician', '$2a$10$igd.qojUD7BwBBj.3WDmRO47TmDXPf3DP9bDL/6XIZO./hwE5XPg2', '维修师傅', '13800000001', 2, 1);

INSERT INTO orders (order_no, user_id, machine_model, machine_sn, buy_time, warranty_end, status)
VALUES ('AG2024001', 1, '雷沃谷神 4LZ-8', 'SN20240001', '2024-03-01', '2026-03-01', 1);

-- 检查结果：应该输出 8 行
SHOW TABLES;
