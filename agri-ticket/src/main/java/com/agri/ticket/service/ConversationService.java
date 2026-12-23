package com.agri.ticket.service;

import com.agri.ticket.common.BusinessException;
import com.agri.ticket.common.PageResult;
import com.agri.ticket.entity.Conversation;
import com.agri.ticket.entity.Message;
import com.agri.ticket.mapper.ConversationMapper;
import com.agri.ticket.mapper.MessageMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class ConversationService {

    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;

    public ConversationService(ConversationMapper conversationMapper, MessageMapper messageMapper) {
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
    }

    public Conversation create(Long userId, String title) {
        Conversation conversation = new Conversation();
        conversation.setUserId(userId);
        conversation.setTitle(StringUtils.hasText(title) ? title.trim() : "新会话");
        conversationMapper.insert(conversation);
        return conversation;
    }

    public List<Conversation> listByUser(Long userId) {
        return conversationMapper.selectList(Wrappers.<Conversation>lambdaQuery()
                .eq(Conversation::getUserId, userId)
                .orderByDesc(Conversation::getUpdateTime)
                .orderByDesc(Conversation::getId));
    }

    public Conversation getOwned(Long conversationId, Long userId) {
        Conversation conversation = conversationMapper.selectOne(Wrappers.<Conversation>lambdaQuery()
                .eq(Conversation::getId, conversationId)
                .eq(Conversation::getUserId, userId));
        if (conversation == null) {
            throw BusinessException.notFound("会话不存在或不属于当前用户");
        }
        return conversation;
    }

    public PageResult<Message> pageMessages(Long conversationId, Long userId, long pageNum, long pageSize) {
        getOwned(conversationId, userId);
        Page<Message> page = messageMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<Message>lambdaQuery()
                        .eq(Message::getConversationId, conversationId)
                        .orderByAsc(Message::getCreateTime)
                        .orderByAsc(Message::getId));
        return PageResult.of(page);
    }

    @Transactional
    public Message saveUserMessage(Long conversationId, Long userId, String content) {
        Conversation conversation = getOwned(conversationId, userId);
        if (!StringUtils.hasText(conversation.getTitle()) || "新会话".equals(conversation.getTitle())) {
            conversation.setTitle(content.length() <= 20 ? content : content.substring(0, 20));
            conversationMapper.updateById(conversation);
        }
        return saveMessage(conversationId, "user", content);
    }

    public Message saveAssistantMessage(Long conversationId, String content) {
        return saveMessage(conversationId, "assistant", content);
    }

    private Message saveMessage(Long conversationId, String role, String content) {
        Message message = new Message();
        message.setConversationId(conversationId);
        message.setRole(role);
        message.setContent(content);
        messageMapper.insert(message);
        return message;
    }
}
