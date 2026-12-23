package com.agri.ticket.security;

import com.agri.ticket.common.Result;
import com.agri.ticket.entity.User;
import com.agri.ticket.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;
    private final UserService userService;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(JwtService jwtService, UserService userService, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.userService = userService;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String token = bearerToken(request.getHeader("Authorization"));
        // 原生 EventSource 不能设置请求头，只给 SSE 端点开放查询参数替代方案。
        if (token == null && "/api/chat/stream".equals(request.getRequestURI())) {
            token = request.getParameter("token");
        }
        if (!StringUtils.hasText(token)) {
            writeUnauthorized(response);
            return false;
        }
        try {
            User user = userService.getById(jwtService.parseUserId(token));
            if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
                writeUnauthorized(response);
                return false;
            }
            UserContext.set(new LoginUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole()));
            return true;
        } catch (Exception ex) {
            writeUnauthorized(response);
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.remove();
    }

    private String bearerToken(String authorization) {
        if (StringUtils.hasText(authorization) && authorization.startsWith("Bearer ")) {
            return authorization.substring(7).trim();
        }
        return null;
    }

    private void writeUnauthorized(HttpServletResponse response) throws Exception {
        UserContext.remove();
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), Result.fail(401, "未登录或 token 无效、已过期"));
    }
}
