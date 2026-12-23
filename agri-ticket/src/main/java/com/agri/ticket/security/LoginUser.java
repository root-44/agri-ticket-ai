package com.agri.ticket.security;

public record LoginUser(Long id, String username, String realName, Integer role) {

    public boolean isAdmin() {
        return Integer.valueOf(3).equals(role);
    }
}
