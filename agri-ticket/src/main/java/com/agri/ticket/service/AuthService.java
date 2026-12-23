package com.agri.ticket.service;

import com.agri.ticket.common.BusinessException;
import com.agri.ticket.dto.LoginRequest;
import com.agri.ticket.dto.LoginResponse;
import com.agri.ticket.dto.RegisterRequest;
import com.agri.ticket.dto.UserDTO;
import com.agri.ticket.entity.User;
import com.agri.ticket.security.JwtService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public UserDTO register(RegisterRequest request) {
        if (userService.getByUsername(request.username()) != null) {
            throw BusinessException.conflict("用户名已存在");
        }
        User user = new User();
        user.setUsername(request.username().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRealName(request.realName());
        user.setPhone(request.phone());
        user.setRole(1);
        user.setStatus(1);
        try {
            userService.save(user);
        } catch (DuplicateKeyException ex) {
            throw BusinessException.conflict("用户名已存在");
        }
        return UserDTO.from(user);
    }

    public LoginResponse login(LoginRequest request) {
        User user = userService.getByUsername(request.username());
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw BusinessException.unauthorized("用户名或密码错误");
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw BusinessException.forbidden("账号已被禁用");
        }
        return new LoginResponse(jwtService.createToken(user), "Bearer",
                jwtService.getExpirationSeconds(), UserDTO.from(user));
    }

    public UserDTO me(Long userId) {
        User user = userService.getById(userId);
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            throw BusinessException.unauthorized("用户不存在或已禁用");
        }
        return UserDTO.from(user);
    }
}
