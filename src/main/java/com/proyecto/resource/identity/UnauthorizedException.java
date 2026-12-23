package com.proyecto.resource.identity;

/** No hay identidad utilizable en la petición (401). */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException() {
        super("Falta la identidad del usuario");
    }
}
