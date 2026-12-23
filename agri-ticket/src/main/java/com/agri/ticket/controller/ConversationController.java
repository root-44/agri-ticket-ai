package com.agri.ticket.controller;

import com.agri.ticket.common.PageResult;
import com.agri.ticket.common.Result;
import com.agri.ticket.dto.CreateConversationRequest;
import com.agri.ticket.entity.Conversation;
import com.agri.ticket.entity.Message;
import com.agri.ticket.security.UserContext;
import com.agri.ticket.service.ConversationService;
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

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping
    public Result<Conversation> create(@Valid @RequestBody(required = false) CreateConversationRequest request) {
        return Result.success(conversationService.create(UserContext.getRequired().id(),
                request == null ? null : request.title()));
    }

    @GetMapping
    public Result<List<Conversation>> list() {
        return Result.success(conversationService.listByUser(UserContext.getRequired().id()));
    }

    @GetMapping("/{id}/messages")
    public Result<PageResult<Message>> messages(@PathVariable Long id,
                                                @RequestParam(defaultValue = "1") @Min(1) long page,
                                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) long size) {
        return Result.success(conversationService.pageMessages(id, UserContext.getRequired().id(), page, size));
    }
}
