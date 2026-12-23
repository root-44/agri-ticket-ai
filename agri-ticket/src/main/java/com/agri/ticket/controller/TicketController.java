package com.agri.ticket.controller;

import com.agri.ticket.common.PageResult;
import com.agri.ticket.common.Result;
import com.agri.ticket.dto.TicketConfirmRequest;
import com.agri.ticket.dto.TicketDetailResponse;
import com.agri.ticket.dto.TicketStatusRequest;
import com.agri.ticket.entity.Ticket;
import com.agri.ticket.security.UserContext;
import com.agri.ticket.service.TicketService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public Result<PageResult<Ticket>> list(@RequestParam(required = false) @Min(0) @Max(4) Integer status,
                                           @RequestParam(defaultValue = "1") @Min(1) long page,
                                           @RequestParam(defaultValue = "20") @Min(1) @Max(100) long size) {
        return Result.success(ticketService.list(UserContext.getRequired(), status, page, size));
    }

    @GetMapping("/{id}")
    public Result<TicketDetailResponse> detail(@PathVariable Long id) {
        return Result.success(ticketService.detail(id, UserContext.getRequired()));
    }

    @PostMapping("/{id}/confirm")
    public Result<TicketDetailResponse> confirm(@PathVariable Long id,
                                                @Valid @RequestBody TicketConfirmRequest request) {
        return Result.success(ticketService.confirm(id, request.assigneeId(), UserContext.getRequired()));
    }

    /** 2、3、4 分别表示开始处理、完成和取消。 */
    @PostMapping("/{id}/transition")
    public Result<TicketDetailResponse> transition(@PathVariable Long id,
                                                    @Valid @RequestBody TicketStatusRequest request) {
        return Result.success(ticketService.transition(id, request.toStatus(), request.assigneeId(),
                request.remark(), UserContext.getRequired()));
    }
}
