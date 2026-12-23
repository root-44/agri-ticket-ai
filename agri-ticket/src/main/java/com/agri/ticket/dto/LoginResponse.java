package com.agri.ticket.dto;

public record LoginResponse(String token, String tokenType, long expiresIn, UserDTO user) {
}
