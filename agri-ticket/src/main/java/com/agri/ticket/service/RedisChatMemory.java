package com.agri.ticket.service;

import com.agri.ticket.common.BusinessException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/** Redis List 中每个元素是一条消息，trim 到 20 条即最近 10 轮。 */
@Component
public class RedisChatMemory {

    public static final int MAX_MESSAGES = 20;
    private static final Duration TTL = Duration.ofMinutes(30);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisChatMemory(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public List<ChatMemoryItem> load(Long conversationId) {
        try {
            List<String> values = redisTemplate.opsForList().range(key(conversationId), 0, -1);
            if (values == null) {
                return List.of();
            }
            return values.stream().map(this::deserialize).toList();
        } catch (Exception ex) {
            throw BusinessException.internal("Redis 对话上下文不可用，请检查 Redis 配置");
        }
    }

    public void appendUser(Long conversationId, String content) {
        append(conversationId, new ChatMemoryItem("user", content));
    }

    public void appendAssistant(Long conversationId, String content) {
        append(conversationId, new ChatMemoryItem("assistant", content));
    }

    private void append(Long conversationId, ChatMemoryItem item) {
        String key = key(conversationId);
        try {
            redisTemplate.opsForList().rightPush(key, serialize(item));
            redisTemplate.opsForList().trim(key, -MAX_MESSAGES, -1);
            redisTemplate.expire(key, TTL);
        } catch (Exception ex) {
            throw BusinessException.internal("Redis 对话上下文写入失败，请检查 Redis 配置");
        }
    }

    private String key(Long conversationId) {
        return "agri:chat:" + conversationId;
    }

    private String serialize(ChatMemoryItem item) {
        try {
            return objectMapper.writeValueAsString(item);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("对话上下文序列化失败", ex);
        }
    }

    private ChatMemoryItem deserialize(String value) {
        try {
            return objectMapper.readValue(value, ChatMemoryItem.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("对话上下文反序列化失败", ex);
        }
    }

    public record ChatMemoryItem(String role, String content) {
    }
}
