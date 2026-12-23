package com.agri.ticket.service.ai;

import com.agri.ticket.common.BusinessException;
import com.agri.ticket.config.AiProperties;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ChatClientProvider {

    private final AiProperties properties;
    private volatile ChatClient chatClient;

    public ChatClientProvider(AiProperties properties) {
        this.properties = properties;
    }

    public ChatClient getRequired() {
        if (!StringUtils.hasText(properties.getApiKey())) {
            throw BusinessException.internal("未配置 DASHSCOPE_API_KEY，无法调用通义千问");
        }
        if (!StringUtils.hasText(properties.getBaseUrl())) {
            throw BusinessException.internal("未配置 DASHSCOPE_BASE_URL");
        }
        ChatClient current = chatClient;
        if (current == null) {
            synchronized (this) {
                if (chatClient == null) {
                    OpenAiApi api = OpenAiApi.builder()
                            .baseUrl(properties.getBaseUrl())
                            .apiKey(properties.getApiKey())
                            .build();
                    OpenAiChatOptions options = OpenAiChatOptions.builder()
                            .model(properties.getModel())
                            .temperature(0.2)
                            .build();
                    OpenAiChatModel model = OpenAiChatModel.builder()
                            .openAiApi(api)
                            .defaultOptions(options)
                            .build();
                    chatClient = ChatClient.create(model);
                }
                current = chatClient;
            }
        }
        return current;
    }
}
