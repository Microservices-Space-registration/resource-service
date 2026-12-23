package com.proyecto.resource.validation;

import jakarta.validation.ConstraintValidatorContext;

/** Reporta un mensaje propio de las reglas puras; se escapa para que nunca se interprete como plantilla EL. */
final class Violations {

    private Violations() {
    }

    static boolean report(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(escape(message)).addConstraintViolation();
        return false;
    }

    static String escape(String message) {
        return message.replace("\\", "\\\\").replace("{", "\\{").replace("}", "\\}").replace("$", "\\$");
    }
}
