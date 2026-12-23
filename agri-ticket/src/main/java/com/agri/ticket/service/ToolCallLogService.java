package com.agri.ticket.service;

import com.agri.ticket.entity.ToolCallLog;
import com.agri.ticket.mapper.ToolCallLogMapper;
import org.springframework.stereotype.Service;

@Service
public class ToolCallLogService {

    private final ToolCallLogMapper toolCallLogMapper;

    public ToolCallLogService(ToolCallLogMapper toolCallLogMapper) {
        this.toolCallLogMapper = toolCallLogMapper;
    }

    public void record(Long conversationId, String toolName, String requestArgs,
                       String responseResult, boolean success, long costMs) {
        ToolCallLog log = new ToolCallLog();
        log.setConversationId(conversationId);
        log.setToolName(toolName);
        log.setRequestArgs(requestArgs);
        log.setResponseResult(responseResult);
        log.setSuccess(success ? 1 : 0);
        log.setCostMs(Math.toIntExact(costMs));
        toolCallLogMapper.insert(log);
    }
}
