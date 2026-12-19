package com.synergy.bookshop.security;

import com.vaadin.flow.server.VaadinSession;

/**
 * Хранит идентификатор вошедшего пользователя в HTTP-сессии Vaadin.
 * В сессии лежит только id — сами данные всегда читаются из БД.
 */
public final class AuthContext {

    private static final String USER_ID_ATTRIBUTE = "bookshop.currentUserId";

    private AuthContext() {
    }

    public static void login(Long userId) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(USER_ID_ATTRIBUTE, userId);
        }
    }

    public static Long getUserId() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(USER_ID_ATTRIBUTE);
        return value instanceof Long id ? id : null;
    }

    public static boolean isAuthenticated() {
        return getUserId() != null;
    }

    public static void logout() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(USER_ID_ATTRIBUTE, null);
        }
    }
}
