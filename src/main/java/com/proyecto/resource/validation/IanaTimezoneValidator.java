package com.proyecto.resource.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.ZoneId;
import java.util.Set;

public class IanaTimezoneValidator implements ConstraintValidator<IanaTimezone, String> {

    /** Solo identificadores de región: ZoneId.of("UTC+5") o "Z" son válidos para Java pero no son IANA. */
    private static final Set<String> ZONES = ZoneId.getAvailableZoneIds();

    @Override
    public boolean isValid(String timezone, ConstraintValidatorContext context) {
        return timezone == null || ZONES.contains(timezone);
    }
}
