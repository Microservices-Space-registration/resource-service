package com.proyecto.resource.domain;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;

/** Datos de un espacio ya validados y normalizados (siete días en el horario); lo que entra a crear o editar. */
public record SpaceData(String name, SpaceType type, int capacity, long pricePerHour, String timezone,
        Map<DayOfWeek, List<TimeRange>> schedule, Map<String, Object> attributes) {
}
