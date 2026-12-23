package com.agri.ticket.controller;

import com.agri.ticket.common.BusinessException;
import com.agri.ticket.common.Result;
import com.agri.ticket.dto.UserDTO;
import com.agri.ticket.entity.User;
import com.agri.ticket.security.LoginUser;
import com.agri.ticket.security.UserContext;
import com.agri.ticket.service.UserService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/technicians")
    public Result<List<UserDTO>> technicians() {
        List<UserDTO> technicians = userService.list(Wrappers.<User>lambdaQuery()
                        .eq(User::getRole, 2)
                        .eq(User::getStatus, 1)
                        .orderByAsc(User::getId))
                .stream().map(UserDTO::from).toList();
        return Result.success(technicians);
    }

    @GetMapping("/{id}")
    public Result<UserDTO> getById(@PathVariable Long id) {
        LoginUser current = UserContext.getRequired();
        if (!current.isAdmin() && !current.id().equals(id)) {
            throw BusinessException.forbidden("无权查看其他用户信息");
        }
        User user = userService.getById(id);
        if (user == null) {
            throw BusinessException.notFound("用户不存在");
        }
        return Result.success(UserDTO.from(user));
    }
}
