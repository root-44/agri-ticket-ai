package com.agri.ticket.service.ai;

import com.agri.ticket.common.BusinessException;
import com.agri.ticket.security.LoginUser;
import com.agri.ticket.service.ConversationService;
import com.agri.ticket.service.OrderService;
import com.agri.ticket.service.RedisChatMemory;
import com.agri.ticket.service.TicketService;
import com.agri.ticket.service.ToolCallLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);
    private static final long SSE_TIMEOUT_MS = 120_000L;
    private static final String SYSTEM_PROMPT = """
            你是农机售后服务助手，只回答农机售后、故障排查、保修、保养和维修工单相关问题。
            信息不足时必须追问，不得编造型号、订单、保修状态或处理结果。
            查询订单或保修时必须调用对应工具。创建工单前要收集订单号和故障描述，尽量收集地址，
            先调用 queryOrder 与 queryWarranty 核实，再调用 createTicketDraft。
            只有 createTicketDraft 返回 success=true 时才能告知草稿创建成功，并展示工单号；
            不得把草稿说成已分配或已完成。工具返回失败时如实说明，不要重复伪造结果。
            回答使用简洁中文，安全相关的复杂故障应建议停机并等待专业维修。
            """;

    private final ChatClientProvider clientProvider;
    private final ConversationService conversationService;
    private final RedisChatMemory chatMemory;
    private final OrderService orderService;
    private final TicketService ticketService;
    private final ToolCallLogService logService;
    private final ObjectMapper objectMapper;

    public AiChatService(ChatClientProvider clientProvider, ConversationService conversationService,
                         RedisChatMemory chatMemory, OrderService orderService, TicketService ticketService,
                         ToolCallLogService logService, ObjectMapper objectMapper) {
        this.clientProvider = clientProvider;
        this.conversationService = conversationService;
        this.chatMemory = chatMemory;
        this.orderService = orderService;
        this.ticketService = ticketService;
        this.logService = logService;
        this.objectMapper = objectMapper;
    }

    public SseEmitter stream(Long conversationId, String content, LoginUser loginUser) {
        ChatClient chatClient = clientProvider.getRequired();
        conversationService.getOwned(conversationId, loginUser.id());
        List<RedisChatMemory.ChatMemoryItem> history = chatMemory.load(conversationId);
        conversationService.saveUserMessage(conversationId, loginUser.id(), content);
        chatMemory.appendUser(conversationId, content);

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicReference<Disposable> subscriptionRef = new AtomicReference<>();
        emitter.onCompletion(() -> dispose(subscriptionRef.get()));
        emitter.onError(ex -> dispose(subscriptionRef.get()));
        emitter.onTimeout(() -> {
            dispose(subscriptionRef.get());
            safeSend(emitter, "error", "AI 响应超时");
            emitter.completeWithError(new TimeoutException("AI 响应超时"));
        });

        List<Message> promptHistory = history.stream().map(this::toAiMessage).toList();
        AgriTicketTools tools = new AgriTicketTools(orderService, ticketService, logService,
                objectMapper, loginUser.id(), conversationId);
        StringBuilder answer = new StringBuilder();

        Disposable subscription = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .messages(promptHistory)
                .user(content)
                .tools(tools)
                .stream()
                .content()
                .doOnNext(chunk -> {
                    if (chunk != null && !chunk.isEmpty()) {
                        answer.append(chunk);
                        send(emitter, "message", chunk);
                    }
                })
                .then(Mono.fromRunnable(() -> {
                    conversationService.saveAssistantMessage(conversationId, answer.toString());
                    chatMemory.appendAssistant(conversationId, answer.toString());
                }))
                // Mono.fromRunnable 完成时不发射值，补一个完成标记以触发 emitter.complete。
                .thenReturn("completed")
                .subscribeOn(Schedulers.boundedElastic())
                .subscribe(ignored -> complete(emitter), ex -> fail(emitter, ex));
        subscriptionRef.set(subscription);
        return emitter;
    }

    private Message toAiMessage(RedisChatMemory.ChatMemoryItem item) {
        if ("assistant".equals(item.role())) {
            return new AssistantMessage(item.content());
        }
        return new UserMessage(item.content());
    }

    private void complete(SseEmitter emitter) {
        try {
            send(emitter, "done", "[DONE]");
            emitter.complete();
        } catch (Exception ex) {
            emitter.completeWithError(ex);
        }
    }

    private void fail(SseEmitter emitter, Throwable error) {
        log.error("AI 流式对话失败", error);
        String message = error instanceof BusinessException
                ? error.getMessage() : "AI 服务调用失败，请稍后重试";
        safeSend(emitter, "error", message);
        emitter.completeWithError(error);
    }

    private void send(SseEmitter emitter, String event, String data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data, MediaType.TEXT_PLAIN));
        } catch (IOException ex) {
            throw new IllegalStateException("SSE 客户端连接已断开", ex);
        }
    }

    private void safeSend(SseEmitter emitter, String event, String data) {
        try {
            send(emitter, event, data);
        } catch (Exception ignored) {
            // 客户端已断开时仍以 completeWithError 结束生命周期。
        }
    }

    private void dispose(Disposable disposable) {
        if (disposable != null && !disposable.isDisposed()) {
            disposable.dispose();
        }
    }
}
