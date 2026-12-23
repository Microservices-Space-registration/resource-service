package com.proyecto.resource.service;

/** Ya existe un espacio con ese nombre, sin distinguir mayúsculas (409). */
public class SpaceNameAlreadyExistsException extends RuntimeException {
    public SpaceNameAlreadyExistsException() {
        super("Ya existe un espacio con ese nombre");
    }
}
