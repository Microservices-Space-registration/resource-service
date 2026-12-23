package com.proyecto.resource.web;

import com.proyecto.resource.domain.Space;
import com.proyecto.resource.domain.SpaceStatus;
import com.proyecto.resource.domain.SpaceType;
import com.proyecto.resource.domain.TimeRange;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;

/** El espacio tal como lo consumen booking-service y el frontend (contrato §3.6 del brief del equipo). */
public record SpaceResponse(
        @Schema(example = "6f1c2d3e-4a5b-4c7d-8e9f-0a1b2c3d4e5f") String id,
        @Schema(example = "Sala Andes") String name,
        SpaceType type,
        @Schema(example = "10") int capacity,
        @Schema(example = "50000", description = "COP por hora (precio vigente)") long pricePerHour,
        @Schema(example = "America/Bogota") String timezone,
        @Schema(description = "Siempre los siete días; [] significa cerrado. Horas HH:mm en la zona del espacio.")
        Map<DayOfWeek, List<TimeRange>> schedule,
        @Schema(example = "{\"proyector\":true,\"pizarra\":true}") Map<String, Object> attributes,
        SpaceStatus status) {

    public static SpaceResponse from(Space space) {
        return new SpaceResponse(space.getId(), space.getName(), space.getType(), space.getCapacity(),
                space.getPricePerHour(), space.getTimezone(), space.getSchedule(), space.getAttributes(),
                space.getStatus());
    }
}
