package com.proyecto.resource.validation;

import com.proyecto.resource.domain.ScheduleRules;
import com.proyecto.resource.domain.TimeRange;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.List;
import java.util.Map;

public class ValidScheduleValidator implements ConstraintValidator<ValidSchedule, Map<String, List<TimeRange>>> {

    @Override
    public boolean isValid(Map<String, List<TimeRange>> schedule, ConstraintValidatorContext context) {
        return ScheduleRules.firstError(schedule).map(error -> Violations.report(context, error)).orElse(true);
    }
}
