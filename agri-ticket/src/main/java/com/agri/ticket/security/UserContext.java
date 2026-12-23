package com.agri.ticket.security;

import com.agri.ticket.common.BusinessException;

/** 仅保存当前请求用户；拦截器在请求结束时必须清理，防止线程复用串号。 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser getRequired() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw BusinessException.unauthorized("未登录或登录已过期");
        }
        return user;
    }

    public static void remove() {
        HOLDER.remove();
    }
}
