package com.proyecto.resource.identity;

/** La identidad es válida pero su rol no alcanza para la operación (403). */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException() {
        super("Solo un administrador puede realizar esta operación");
    }
}
