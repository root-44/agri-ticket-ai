package com.agri.ticket.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查接口，只用来验证"工程能跑起来"。
 * 上线后运维探活、前端联调前自检都用它。
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    /**
     * @RestController = @Controller + @ResponseBody，
     * 返回的 Map 会被 Jackson 自动序列化成 JSON，不用手写 JSON 字符串。
     */
    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "UP");
        result.put("app", "agri-ticket");
        result.put("time", LocalDateTime.now().toString());
        return result;
    }
}
