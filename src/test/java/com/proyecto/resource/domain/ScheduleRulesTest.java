package com.proyecto.resource.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ScheduleRulesTest {

    private static TimeRange range(String open, String close) {
        return new TimeRange(open, close);
    }

    private static Map<String, List<TimeRange>> monday(TimeRange... ranges) {
        return Map.of("MONDAY", List.of(ranges));
    }

    @Nested
    class Validos {

        @Test
        void US_RES_01_CA1_lunesAViernesDeOchoAVeinte() {
            Map<String, List<TimeRange>> schedule = new HashMap<>();
            for (String day : List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY")) {
                schedule.put(day, List.of(range("08:00", "20:00")));
            }

            assertThat(ScheduleRules.firstError(schedule)).isEmpty();
        }

        @Test
        void sinHorarioOHorarioVacioEsValido_todoCerrado() {
            assertThat(ScheduleRules.firstError(null)).isEmpty();
            assertThat(ScheduleRules.firstError(Map.of())).isEmpty();
        }

        @Test
        void unDiaConListaVaciaOSinListaEstaCerrado() {
            Map<String, List<TimeRange>> schedule = new HashMap<>();
            schedule.put("MONDAY", List.of());
            schedule.put("TUESDAY", null);

            assertThat(ScheduleRules.firstError(schedule)).isEmpty();
        }

        @Test
        void variosRangosSeparadosPorUnaFranjaLibre() {
            assertThat(ScheduleRules.firstError(monday(range("08:00", "12:00"), range("12:30", "18:00")))).isEmpty();
        }

        @Test
        void aceptaRangosDesordenados() {
            assertThat(ScheduleRules.firstError(monday(range("14:00", "18:00"), range("08:00", "12:00")))).isEmpty();
        }

        @ParameterizedTest
        @CsvSource({"00:00,00:30", "23:00,23:30", "00:00,23:30", "08:30,09:00"})
        void borde_unRangoDeUnaSolaFranjaOElDiaCompleto(String open, String close) {
            assertThat(ScheduleRules.firstError(monday(range(open, close)))).isEmpty();
        }

        @Test
        void borde_elMaximoPosibleSonVeinticuatroRangosSeparadosPorUnaFranja() {
            List<TimeRange> ranges = new ArrayList<>();
            for (int hour = 0; hour < 24; hour++) {
                ranges.add(range(String.format("%02d:00", hour), String.format("%02d:30", hour)));
            }

            assertThat(ScheduleRules.firstError(Map.of("SUNDAY", ranges))).isEmpty();
        }
    }

    @Nested
    class Invalidos {

        @ParameterizedTest
        @CsvSource({"08:10,20:00", "08:00,20:15", "08:45,09:30", "08:29,09:00", "08:01,08:30"})
        void US_RES_01_CA3_horarioNoAlineadoATreintaMinutos(String open, String close) {
            assertThat(ScheduleRules.firstError(monday(range(open, close))))
                    .hasValueSatisfying(error -> assertThat(error).startsWith("MONDAY").contains("30 minutos"));
        }

        @ParameterizedTest
        @CsvSource({"08:00,08:00", "20:00,08:00", "00:00,00:00", "23:30,00:00"})
        void aperturaNoAnteriorAlCierre(String open, String close) {
            assertThat(ScheduleRules.firstError(monday(range(open, close))))
                    .hasValueSatisfying(error -> assertThat(error).contains("anterior al cierre"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"8:00", "08:0", "0800", "08:00:00", " 08:00", "08:00 ", "08:00\n", "24:00", "25:00",
                "08:60", "ab:cd", "", "  ", "08-00", "٠٨:٠٠"})
        void formatoQueNoEsHHmm(String bad) {
            assertThat(ScheduleRules.firstError(monday(range(bad, "20:00"))))
                    .hasValueSatisfying(error -> assertThat(error).contains("HH:mm"));
            assertThat(ScheduleRules.firstError(monday(range("08:00", bad))))
                    .hasValueSatisfying(error -> assertThat(error).contains("HH:mm"));
        }

        @Test
        void unRangoSinAperturaOSinCierreOUnRangoNulo() {
            List<TimeRange> withNull = new ArrayList<>();
            withNull.add(null);

            assertThat(ScheduleRules.firstError(monday(range(null, "20:00")))).hasValueSatisfying(e -> assertThat(e).contains("open y close"));
            assertThat(ScheduleRules.firstError(monday(range("08:00", null)))).hasValueSatisfying(e -> assertThat(e).contains("open y close"));
            assertThat(ScheduleRules.firstError(Map.of("MONDAY", withNull))).hasValueSatisfying(e -> assertThat(e).contains("open y close"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"monday", "Monday", "LUNES", "", " MONDAY", "MONDAY ", "FUNDAY", "1"})
        void diaDesconocidoNoSeRepiteEnElMensaje(String day) {
            assertThat(ScheduleRules.firstError(Map.of(day, List.of(range("08:00", "09:00")))))
                    .hasValueSatisfying(error -> assertThat(error).contains("MONDAY", "SUNDAY").doesNotContain("FUNDAY", "LUNES"));
        }

        @Test
        void unaClaveNulaEsUnDiaDesconocido() {
            Map<String, List<TimeRange>> schedule = new HashMap<>();
            schedule.put(null, List.of());

            assertThat(ScheduleRules.firstError(schedule)).isPresent();
        }

        @ParameterizedTest
        @CsvSource({
                "08:00,12:00,11:00,14:00",  // se solapan
                "08:00,12:00,08:00,12:00",  // idénticos
                "08:00,20:00,10:00,12:00",  // uno contiene al otro
                "08:00,12:00,12:00,14:00",  // pegados: deben ser un solo rango
                "10:00,12:00,08:00,10:00",  // pegados y en desorden
                "10:00,12:00,08:00,11:30"   // solapados y en desorden
        })
        void rangosQueSeSolapanOSeTocan(String open1, String close1, String open2, String close2) {
            assertThat(ScheduleRules.firstError(monday(range(open1, close1), range(open2, close2))))
                    .hasValueSatisfying(error -> assertThat(error).contains("se solapan o se tocan"));
        }

        @Test
        void elErrorSeReportaPorElPrimerDiaEnOrdenDeSemana() {
            Map<String, List<TimeRange>> schedule = new HashMap<>();
            schedule.put("SUNDAY", List.of(range("08:10", "09:00")));
            schedule.put("TUESDAY", List.of(range("09:00", "08:00")));

            assertThat(ScheduleRules.firstError(schedule)).hasValueSatisfying(error -> assertThat(error).startsWith("TUESDAY"));
        }
    }

    @Nested
    class Normalizacion {

        @Test
        void completaLosSieteDiasEnOrdenDeSemanaYLosAusentesQuedanCerrados() {
            Map<DayOfWeek, List<TimeRange>> week = ScheduleRules.normalize(monday(range("08:00", "20:00")));

            assertThat(week).containsOnlyKeys(DayOfWeek.values());
            assertThat(week.keySet()).containsExactly(DayOfWeek.values());
            assertThat(week.get(DayOfWeek.MONDAY)).containsExactly(range("08:00", "20:00"));
            assertThat(week.get(DayOfWeek.TUESDAY)).isEmpty();
            assertThat(week.get(DayOfWeek.SUNDAY)).isEmpty();
        }

        @ParameterizedTest
        @NullSource
        void sinHorarioTodoQuedaCerrado(Map<String, List<TimeRange>> schedule) {
            assertThat(ScheduleRules.normalize(schedule).values()).hasSize(7).allSatisfy(ranges -> assertThat(ranges).isEmpty());
        }

        @Test
        void ordenaLosRangosDeCadaDia() {
            Map<DayOfWeek, List<TimeRange>> week = ScheduleRules
                    .normalize(monday(range("14:00", "18:00"), range("08:00", "12:00"), range("12:30", "13:30")));

            assertThat(week.get(DayOfWeek.MONDAY))
                    .containsExactly(range("08:00", "12:00"), range("12:30", "13:30"), range("14:00", "18:00"));
        }

        @Test
        void unDiaConListaNulaQuedaCerrado() {
            Map<String, List<TimeRange>> schedule = new HashMap<>();
            schedule.put("FRIDAY", null);

            assertThat(ScheduleRules.normalize(schedule).get(DayOfWeek.FRIDAY)).isEmpty();
        }
    }
}
