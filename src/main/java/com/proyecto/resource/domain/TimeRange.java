package com.proyecto.resource.domain;

/** Rango [open, close) en hora local del espacio, ambos "HH:mm" (se guardan como texto, tal como viajan por la API). */
public record TimeRange(String open, String close) {
}
