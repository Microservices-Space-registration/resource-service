package com.proyecto.resource.web;

import com.proyecto.resource.domain.ScheduleRules;
import com.proyecto.resource.domain.SpaceData;
import com.proyecto.resource.domain.SpaceType;
import com.proyecto.resource.domain.TimeRange;
import com.proyecto.resource.validation.IanaTimezone;
import com.proyecto.resource.validation.ValidAttributes;
import com.proyecto.resource.validation.ValidSchedule;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Cuerpo de POST /resources/spaces (RN-RES-01 a RN-RES-04). El estado no se envía: un espacio nuevo es ACTIVE. */
public record CreateSpaceRequest(
        @Schema(example = "Sala Andes", description = "3 a 80 caracteres sin contar los espacios de los extremos; "
                + "único sin distinguir mayúsculas")
        @NotNull(message = "es obligatorio")
        @Size(min = 3, max = 80, message = "debe tener entre 3 y 80 caracteres")
        @Pattern(regexp = "[^\\p{Cntrl}]*", message = "no puede contener caracteres de control") String name,
        @Schema(example = "MEETING_ROOM") @NotNull(message = "es obligatorio") SpaceType type,
        @Schema(example = "10", description = "Personas que caben; entero de 1 o más")
        @NotNull(message = "es obligatoria") @Min(value = 1, message = "debe ser al menos 1") Integer capacity,
        @Schema(example = "50000", description = "COP por hora; entero mayor que 0")
        @NotNull(message = "es obligatorio") @Min(value = 1, message = "debe ser un entero mayor que 0") Long pricePerHour,
        @Schema(example = CreateSpaceRequest.DEFAULT_TIMEZONE, description = "Zona horaria IANA del horario; si falta, "
                + CreateSpaceRequest.DEFAULT_TIMEZONE)
        @IanaTimezone String timezone,
        @Schema(description = "Rangos [open, close) HH:mm en hora local por día (MONDAY a SUNDAY), alineados a 30 minutos, "
                + "sin solaparse ni tocarse. Los días ausentes o vacíos están cerrados.",
                example = "{\"MONDAY\":[{\"open\":\"08:00\",\"close\":\"20:00\"}],\"TUESDAY\":[{\"open\":\"08:00\",\"close\":\"20:00\"}]}")
        @ValidSchedule Map<String, List<TimeRange>> schedule,
        @Schema(description = "Hasta 30 pares clave-valor; valor booleano, número o texto (máx. 200). "
                + "Clave: letras, números, guion y guion bajo (1 a 50).",
                example = "{\"proyector\":true,\"pizarra\":true}")
        @ValidAttributes Map<String, Object> attributes) {

    public static final String DEFAULT_TIMEZONE = "America/Bogota";

    public CreateSpaceRequest {
        name = name == null ? null : name.strip(); // 3 a 80 caracteres se mide ya sin los espacios de los extremos
        timezone = timezone == null ? DEFAULT_TIMEZONE : timezone.strip();
    }

    public SpaceData toData() {
        return new SpaceData(name, type, capacity, pricePerHour, timezone, ScheduleRules.normalize(schedule),
                attributes == null ? new LinkedHashMap<>() : new LinkedHashMap<>(attributes));
    }
}
