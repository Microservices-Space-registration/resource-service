package com.proyecto.resource.validation;

import com.proyecto.resource.domain.AttributeRules;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Map;

public class ValidAttributesValidator implements ConstraintValidator<ValidAttributes, Map<String, Object>> {

    @Override
    public boolean isValid(Map<String, Object> attributes, ConstraintValidatorContext context) {
        return AttributeRules.firstError(attributes).map(error -> Violations.report(context, error)).orElse(true);
    }
}
