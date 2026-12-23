package com.proyecto.resource.identity;

import java.util.UUID;
import java.util.regex.Pattern;

/** Identidad que el gateway pone en X-User-Id y X-User-Role tras validar el JWT (RN-AUTH-10). */
public record CurrentUser(UUID id, Role role) {

    public static final String ID_HEADER = "X-User-Id";
    public static final String ROLE_HEADER = "X-User-Role";

    private static final Pattern UUID_TEXT =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    /** Un id que no sea un UUID o un rol desconocido equivalen a no tener identidad. */
    public static CurrentUser fromHeaders(String id, String role) {
        if (id == null || role == null || !UUID_TEXT.matcher(id).matches()) {
            throw new UnauthorizedException();
        }
        try {
            return new CurrentUser(UUID.fromString(id), Role.valueOf(role));
        } catch (IllegalArgumentException e) {
            throw new UnauthorizedException();
        }
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
