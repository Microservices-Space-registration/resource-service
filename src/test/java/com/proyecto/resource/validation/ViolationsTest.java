package com.proyecto.resource.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.Test;

class ViolationsTest {

    @Test
    void escapaLasLlavesElDolarYLaBarraQueInterpretaLaPlantilla() {
        assertThat(Violations.escape("${1+1}")).isEqualTo("\\$\\{1+1\\}");
        assertThat(Violations.escape("{clave}")).isEqualTo("\\{clave\\}");
        assertThat(Violations.escape("a\\b")).isEqualTo("a\\\\b");
    }

    @Test
    void unTextoSinCaracteresEspecialesQuedaIgual() {
        assertThat(Violations.escape("MONDAY: 08:10-20:00 no está alineado a 30 minutos"))
                .isEqualTo("MONDAY: 08:10-20:00 no está alineado a 30 minutos");
    }

    @Test
    void reportaElMensajeEscapadoYSinLaViolacionPorDefecto() {
        ConstraintValidatorContext context = mock(ConstraintValidatorContext.class);
        ConstraintValidatorContext.ConstraintViolationBuilder builder =
                mock(ConstraintValidatorContext.ConstraintViolationBuilder.class);
        when(context.buildConstraintViolationWithTemplate(anyString())).thenReturn(builder);

        boolean valid = Violations.report(context, "uso de ${x}");

        assertThat(valid).isFalse();
        verify(context).disableDefaultConstraintViolation();
        verify(context).buildConstraintViolationWithTemplate("uso de \\$\\{x\\}");
        verify(builder).addConstraintViolation();
    }
}
