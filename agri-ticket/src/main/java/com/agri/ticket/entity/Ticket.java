package com.agri.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@TableName("ticket")
public class Ticket {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ticketNo;
    private Long userId;
    private Long orderId;
    private Long conversationId;
    private String faultDesc;
    private String address;
    private Integer status;
    private Long assigneeId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
