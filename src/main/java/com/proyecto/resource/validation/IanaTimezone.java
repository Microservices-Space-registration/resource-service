package com.proyecto.resource.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Identificador de zona horaria IANA (America/Bogota); no se aceptan desfases como "UTC+5". */
@Documented
@Constraint(validatedBy = IanaTimezoneValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface IanaTimezone {
    String message() default "no es una zona horaria IANA válida (por ejemplo America/Bogota)";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
