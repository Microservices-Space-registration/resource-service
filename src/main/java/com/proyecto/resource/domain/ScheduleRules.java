package com.proyecto.resource.domain;

import static java.util.Comparator.comparing;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * RN-RES-03 sin dependencias de Spring: el horario semanal define, por día, rangos [apertura, cierre) en hora
 * local alineados a 30 minutos. Un día sin rangos está cerrado.
 */
public final class ScheduleRules {

    /** Granularidad de las franjas (glosario): la unidad mínima de reserva. */
    public static final int SLOT_MINUTES = 30;

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);
    private static final String DAYS = Arrays.stream(DayOfWeek.values()).map(Enum::name).collect(Collectors.joining(", "));

    private ScheduleRules() {
    }

    /**
     * Primer problema del horario o vacío si es válido. Las claves son nombres de {@link DayOfWeek}; los rangos
     * deben ser "HH:mm" alineados, con apertura anterior al cierre, y no solaparse ni tocarse dentro del día
     * (dos rangos pegados son uno solo: así quien consulta nunca tiene que unirlos). Nunca repite texto recibido.
     */
    public static Optional<String> firstError(Map<String, List<TimeRange>> schedule) {
        if (schedule == null) {
            return Optional.empty();
        }
        if (!schedule.keySet().stream().allMatch(ScheduleRules::isDay)) {
            return Optional.of("los días válidos son " + DAYS);
        }
        for (DayOfWeek day : DayOfWeek.values()) {
            List<TimeRange> ranges = schedule.get(day.name());
            Optional<String> error = ranges == null ? Optional.empty() : dayError(day, ranges);
            if (error.isPresent()) {
                return error;
            }
        }
        return Optional.empty();
    }

    /** Los siete días siempre presentes (los ausentes, cerrados) y los rangos ordenados. Requiere un horario válido. */
    public static Map<DayOfWeek, List<TimeRange>> normalize(Map<String, List<TimeRange>> schedule) {
        Map<DayOfWeek, List<TimeRange>> week = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            List<TimeRange> ranges = schedule == null ? null : schedule.get(day.name());
            // "HH:mm" con ceros a la izquierda ordena como el reloj
            week.put(day, ranges == null ? List.of() : ranges.stream().sorted(comparing(TimeRange::open)).toList());
        }
        return week;
    }

    private record Span(LocalTime open, LocalTime close) {
        @Override
        public String toString() {
            return HH_MM.format(open) + "-" + HH_MM.format(close);
        }
    }

    private static Optional<String> dayError(DayOfWeek day, List<TimeRange> ranges) {
        List<Span> spans = new ArrayList<>();
        for (TimeRange range : ranges) {
            if (range == null || range.open() == null || range.close() == null) {
                return Optional.of(day + ": cada rango necesita open y close");
            }
            LocalTime open = parseTime(range.open());
            LocalTime close = parseTime(range.close());
            if (open == null || close == null) {
                return Optional.of(day + ": las horas deben tener formato HH:mm (por ejemplo 08:00)");
            }
            Span span = new Span(open, close);
            if (open.getMinute() % SLOT_MINUTES != 0 || close.getMinute() % SLOT_MINUTES != 0) {
                return Optional.of(day + ": " + span + " no está alineado a " + SLOT_MINUTES + " minutos");
            }
            if (!open.isBefore(close)) {
                return Optional.of(day + ": la apertura de " + span + " debe ser anterior al cierre");
            }
            spans.add(span);
        }
        spans.sort(comparing(Span::open));
        for (int i = 1; i < spans.size(); i++) {
            if (!spans.get(i).open().isAfter(spans.get(i - 1).close())) {
                return Optional.of(day + ": los rangos " + spans.get(i - 1) + " y " + spans.get(i)
                        + " se solapan o se tocan; únalos en uno solo");
            }
        }
        return Optional.empty();
    }

    private static boolean isDay(String key) {
        return Arrays.stream(DayOfWeek.values()).anyMatch(day -> day.name().equals(key));
    }

    private static LocalTime parseTime(String text) {
        try {
            return LocalTime.parse(text, HH_MM);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
