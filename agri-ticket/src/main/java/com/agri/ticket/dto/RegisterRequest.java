package com.agri.ticket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 50) String username,
        @NotBlank @Size(min = 6, max = 72) String password,
        @Size(max = 50) String realName,
        @Pattern(regexp = "^$|^1\\d{10}$", message = "手机号格式不正确") String phone) {
}
