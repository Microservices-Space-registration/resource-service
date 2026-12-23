package com.proyecto.resource.domain;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * RN-RES-04 sin dependencias de Spring: los atributos son pares clave-valor libres con valor booleano, numérico o
 * texto. La clave se limita a caracteres seguros: nunca contiene "$" ni "." y por eso no puede inyectar
 * operadores de MongoDB ni rutas anidadas, ni al guardar ni al filtrar.
 */
public final class AttributeRules {

    public static final int MAX_ATTRIBUTES = 30;
    public static final int MAX_TEXT_LENGTH = 200;

    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_-]{1,50}");
    /** Un número se reconoce en su forma canónica: "007" o "1e5" son texto (un código de sala no es un número). */
    private static final Pattern WHOLE = Pattern.compile("-?(0|[1-9][0-9]*)");
    private static final Pattern DECIMAL = Pattern.compile("-?(0|[1-9][0-9]*)\\.[0-9]+");

    private AttributeRules() {
    }

    public static boolean isValidKey(String key) {
        return key != null && KEY.matcher(key).matches();
    }

    /** Primer problema de los atributos o vacío si son válidos. Solo nombra claves ya validadas. */
    public static Optional<String> firstError(Map<String, Object> attributes) {
        if (attributes == null) {
            return Optional.empty();
        }
        if (attributes.size() > MAX_ATTRIBUTES) {
            return Optional.of("no puede tener más de " + MAX_ATTRIBUTES + " atributos");
        }
        for (Map.Entry<String, Object> entry : attributes.entrySet()) {
            if (!isValidKey(entry.getKey())) {
                return Optional.of("las claves solo admiten letras, números, guion y guion bajo (1 a 50 caracteres)");
            }
            Optional<String> error = valueError(entry.getKey(), entry.getValue());
            if (error.isPresent()) {
                return error;
            }
        }
        return Optional.empty();
    }

    /**
     * Valor tipado de un filtro attr.&lt;clave&gt;=&lt;texto&gt; (US-RES-04): true o false es booleano, un número en
     * forma canónica es número y cualquier otra cosa es texto.
     */
    public static Object parseFilterValue(String raw) {
        if (raw.equals("true") || raw.equals("false")) {
            return Boolean.parseBoolean(raw);
        }
        if (WHOLE.matcher(raw).matches()) {
            try {
                return Long.parseLong(raw);
            } catch (NumberFormatException outOfLongRange) {
                return Double.parseDouble(raw);
            }
        }
        if (DECIMAL.matcher(raw).matches()) {
            return Double.parseDouble(raw);
        }
        return raw;
    }

    private static Optional<String> valueError(String key, Object value) {
        if (value instanceof Boolean || value instanceof Integer || value instanceof Long || value instanceof Double) {
            return Optional.empty();
        }
        if (value instanceof String text) {
            return text.length() > MAX_TEXT_LENGTH
                    ? Optional.of("'" + key + "': el texto no puede superar " + MAX_TEXT_LENGTH + " caracteres")
                    : Optional.empty();
        }
        if (value instanceof Number) {
            return Optional.of("'" + key + "': el número está fuera de rango");
        }
        return Optional.of("'" + key + "': solo admite booleano, número o texto (no nulos, objetos ni arreglos)");
    }
}
