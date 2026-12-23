package com.agri.ticket.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {
    private String apiKey;
    private String baseUrl;
    private String model = "qwen-plus";
}
