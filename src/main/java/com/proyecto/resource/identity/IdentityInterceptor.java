package com.proyecto.resource.identity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Comprueba la identidad antes de enlazar y validar el cuerpo: sin identidad 401 y, en los endpoints
 * {@link AdminOnly}, rol distinto de ADMIN 403 (así un USER nunca ve errores de validación).
 */
@Component
public class IdentityInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        CurrentUser user = CurrentUser.fromHeaders(
                request.getHeader(CurrentUser.ID_HEADER), request.getHeader(CurrentUser.ROLE_HEADER));
        if (handler instanceof HandlerMethod method && method.hasMethodAnnotation(AdminOnly.class) && !user.isAdmin()) {
            throw new ForbiddenException();
        }
        return true;
    }
}
