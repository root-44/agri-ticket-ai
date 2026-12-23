package com.agri.ticket.service;

import com.agri.ticket.common.BusinessException;
import com.agri.ticket.common.PageResult;
import com.agri.ticket.dto.TicketDetailResponse;
import com.agri.ticket.entity.Order;
import com.agri.ticket.entity.Ticket;
import com.agri.ticket.entity.TicketEvent;
import com.agri.ticket.entity.User;
import com.agri.ticket.mapper.TicketEventMapper;
import com.agri.ticket.mapper.TicketMapper;
import com.agri.ticket.security.LoginUser;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
public class TicketService {

    private final TicketMapper ticketMapper;
    private final TicketEventMapper eventMapper;
    private final UserService userService;

    public TicketService(TicketMapper ticketMapper, TicketEventMapper eventMapper, UserService userService) {
        this.ticketMapper = ticketMapper;
        this.eventMapper = eventMapper;
        this.userService = userService;
    }

    @Transactional
    public Ticket createDraft(Long userId, Long conversationId, Order order, String faultDesc, String address) {
        if (!StringUtils.hasText(faultDesc) || faultDesc.length() > 500) {
            throw BusinessException.badRequest("故障描述不能为空且不能超过 500 字");
        }
        if (address != null && address.length() > 200) {
            throw BusinessException.badRequest("报修地址不能超过 200 字");
        }
        Ticket ticket = new Ticket();
        ticket.setTicketNo(newTicketNo());
        ticket.setUserId(userId);
        ticket.setOrderId(order.getId());
        ticket.setConversationId(conversationId);
        ticket.setFaultDesc(faultDesc.trim());
        ticket.setAddress(address);
        ticket.setStatus(TicketStatus.DRAFT.getCode());
        ticketMapper.insert(ticket);
        addEvent(ticket.getId(), null, TicketStatus.DRAFT.getCode(), userId, "AI 创建工单草稿");
        return ticket;
    }

    public PageResult<Ticket> list(LoginUser operator, Integer status, long pageNum, long pageSize) {
        var query = Wrappers.<Ticket>lambdaQuery();
        if (Integer.valueOf(1).equals(operator.role())) {
            query.eq(Ticket::getUserId, operator.id());
        } else if (Integer.valueOf(2).equals(operator.role())) {
            query.eq(Ticket::getAssigneeId, operator.id());
        } else if (!operator.isAdmin()) {
            throw BusinessException.forbidden("未知角色，无权查询工单");
        }
        if (status != null) {
            query.eq(Ticket::getStatus, status);
        }
        query.orderByDesc(Ticket::getCreateTime).orderByDesc(Ticket::getId);
        return PageResult.of(ticketMapper.selectPage(new Page<>(pageNum, pageSize), query));
    }

    public TicketDetailResponse detail(Long ticketId, LoginUser operator) {
        Ticket ticket = getTicket(ticketId);
        checkAccess(ticket, operator);
        List<TicketEvent> events = eventMapper.selectList(Wrappers.<TicketEvent>lambdaQuery()
                .eq(TicketEvent::getTicketId, ticketId)
                .orderByAsc(TicketEvent::getCreateTime)
                .orderByAsc(TicketEvent::getId));
        return new TicketDetailResponse(ticket, events);
    }

    @Transactional
    public TicketDetailResponse confirm(Long ticketId, Long assigneeId, LoginUser operator) {
        return transition(ticketId, TicketStatus.ASSIGNED.getCode(), assigneeId, "农户确认并分配", operator);
    }

    @Transactional
    public TicketDetailResponse transition(Long ticketId, int toStatus, Long assigneeId,
                                           String remark, LoginUser operator) {
        Ticket ticket = getTicket(ticketId);
        checkAccess(ticket, operator);
        int fromStatus = ticket.getStatus();
        if (!TicketStatus.canTransition(fromStatus, toStatus)) {
            throw BusinessException.conflict("不允许从状态 " + fromStatus + " 流转到 " + toStatus);
        }
        if (toStatus == TicketStatus.ASSIGNED.getCode()) {
            if (!operator.isAdmin() && !Integer.valueOf(1).equals(operator.role())) {
                throw BusinessException.forbidden("只有农户或管理员可以确认并分配草稿");
            }
            validateTechnician(assigneeId);
        } else if (toStatus == TicketStatus.PROCESSING.getCode()
                || toStatus == TicketStatus.COMPLETED.getCode()) {
            if (!operator.isAdmin() && !Integer.valueOf(2).equals(operator.role())) {
                throw BusinessException.forbidden("只有被分配的师傅或管理员可以执行该操作");
            }
        }

        LambdaUpdateWrapper<Ticket> update = Wrappers.<Ticket>lambdaUpdate()
                .eq(Ticket::getId, ticketId)
                .eq(Ticket::getStatus, fromStatus)
                .set(Ticket::getStatus, toStatus)
                .set(Ticket::getUpdateTime, LocalDateTime.now());
        if (toStatus == TicketStatus.ASSIGNED.getCode()) {
            update.set(Ticket::getAssigneeId, assigneeId);
        }
        // 状态作为更新条件，两个并发请求中只有一个能成功。
        if (ticketMapper.update(null, update) != 1) {
            throw BusinessException.conflict("工单状态已被其他操作更新，请刷新后重试");
        }
        addEvent(ticketId, fromStatus, toStatus, operator.id(), remark);
        return detail(ticketId, operator);
    }

    private Ticket getTicket(Long ticketId) {
        Ticket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) {
            throw BusinessException.notFound("工单不存在");
        }
        return ticket;
    }

    private void checkAccess(Ticket ticket, LoginUser operator) {
        boolean allowed = operator.isAdmin()
                || (Integer.valueOf(1).equals(operator.role()) && operator.id().equals(ticket.getUserId()))
                || (Integer.valueOf(2).equals(operator.role()) && operator.id().equals(ticket.getAssigneeId()));
        if (!allowed) {
            throw BusinessException.forbidden("无权操作该工单");
        }
    }

    private void validateTechnician(Long assigneeId) {
        if (assigneeId == null) {
            throw BusinessException.badRequest("确认工单时必须指定维修师傅 assigneeId");
        }
        User technician = userService.getById(assigneeId);
        if (technician == null || !Integer.valueOf(2).equals(technician.getRole())
                || !Integer.valueOf(1).equals(technician.getStatus())) {
            throw BusinessException.badRequest("维修师傅不存在或不可用");
        }
    }

    private void addEvent(Long ticketId, Integer fromStatus, Integer toStatus, Long operatorId, String remark) {
        TicketEvent event = new TicketEvent();
        event.setTicketId(ticketId);
        event.setFromStatus(fromStatus);
        event.setToStatus(toStatus);
        event.setOperatorId(operatorId);
        event.setRemark(remark);
        eventMapper.insert(event);
    }

    private String newTicketNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "TK" + time + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
