package com.proyecto.resource.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Horario semanal según RN-RES-03 (reglas en {@code ScheduleRules}); el mensaje describe el primer problema. */
@Documented
@Constraint(validatedBy = ValidScheduleValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidSchedule {
    String message() default "horario no válido";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
