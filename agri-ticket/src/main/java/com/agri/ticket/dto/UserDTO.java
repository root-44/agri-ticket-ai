package com.agri.ticket.dto;

import com.agri.ticket.entity.User;

import java.time.LocalDateTime;

public record UserDTO(Long id, String username, String realName, String phone,
                      Integer role, Integer status, LocalDateTime createTime) {

    public static UserDTO from(User user) {
        return new UserDTO(user.getId(), user.getUsername(), user.getRealName(), user.getPhone(),
                user.getRole(), user.getStatus(), user.getCreateTime());
    }
}
