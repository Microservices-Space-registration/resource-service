package com.proyecto.resource.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.proyecto.resource.domain.SpaceData;
import com.proyecto.resource.domain.SpaceType;
import com.proyecto.resource.domain.TimeRange;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.DayOfWeek;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CreateSpaceRequestTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();
    private static final Map<String, List<TimeRange>> LUNES = Map.of("MONDAY", List.of(new TimeRange("08:00", "20:00")));

    private static CreateSpaceRequest request(String name, SpaceType type, Integer capacity, Long price, String timezone,
            Map<String, List<TimeRange>> schedule, Map<String, Object> attributes) {
        return new CreateSpaceRequest(name, type, capacity, price, timezone, schedule, attributes);
    }

    private static CreateSpaceRequest withName(String name) {
        return request(name, SpaceType.MEETING_ROOM, 10, 50000L, "America/Bogota", LUNES, Map.of());
    }

    private static Set<String> invalidFields(CreateSpaceRequest request) {
        return VALIDATOR.validate(request).stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    }

    private static String messageOf(CreateSpaceRequest request, String field) {
        return VALIDATOR.validate(request).stream().filter(v -> v.getPropertyPath().toString().equals(field))
                .map(ConstraintViolation::getMessage).findFirst().orElseThrow();
    }

    @Test
    void US_RES_01_CA1_datosValidosNoTienenErrores() {
        CreateSpaceRequest request = request("Sala Andes", SpaceType.MEETING_ROOM, 10, 50000L, "America/Bogota", LUNES,
                Map.of("proyector", true));

        assertThat(invalidFields(request)).isEmpty();
    }

    @Nested
    class Nombre {

        @ParameterizedTest
        @ValueSource(strings = {"abc", "Sala", "Sañá Ñandú", "Sala 3° piso — norte", "日本語の部屋", "ñ ñ"})
        void RN_RES_01_nombresValidos(String name) {
            assertThat(invalidFields(withName(name))).isEmpty();
        }

        @Test
        void borde_tresCaracteresSiYDosNo() {
            assertThat(invalidFields(withName("abc"))).isEmpty();
            assertThat(invalidFields(withName("ab"))).containsExactly("name");
        }

        @Test
        void borde_ochentaCaracteresSiYOchentaYUnoNo() {
            assertThat(invalidFields(withName("a".repeat(80)))).isEmpty();
            assertThat(invalidFields(withName("a".repeat(81)))).containsExactly("name");
        }

        @Test
        void elLargoSeMideDespuesDeQuitarLosEspaciosDeLosExtremos() {
            assertThat(withName("  abc  ").name()).isEqualTo("abc");
            assertThat(invalidFields(withName("  abc  "))).isEmpty();
            assertThat(invalidFields(withName("  ab  "))).containsExactly("name");
            assertThat(invalidFields(withName(" ".repeat(10) + "a".repeat(80) + " ".repeat(10)))).isEmpty();
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "   ", "\t", "\n", " "})
        void nuloVacioOSoloEspaciosEsInvalido(String name) {
            assertThat(invalidFields(withName(name))).containsExactly("name");
        }

        @Test
        void nuloDiceEsObligatorioYMuyCortoDiceElRango() {
            assertThat(messageOf(withName(null), "name")).isEqualTo("es obligatorio");
            assertThat(messageOf(withName("ab"), "name")).isEqualTo("debe tener entre 3 y 80 caracteres");
        }

        @ParameterizedTest
        @ValueSource(strings = {"Sala\tAndes", "Sala\nAndes", "Sala\u0000Andes", "Sala\u007fAndes", "Sala\r\nAndes"})
        void losCaracteresDeControlInternosSeRechazan(String name) {
            assertThat(invalidFields(withName(name))).containsExactly("name");
        }
    }

    @Nested
    class TipoCapacidadYPrecio {

        @Test
        void elTipoEsObligatorio() {
            assertThat(invalidFields(request("Sala", null, 10, 50000L, null, null, null))).containsExactly("type");
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 2, 10, 500, Integer.MAX_VALUE})
        void capacidadDeUnoEnAdelanteEsValida(int capacity) {
            assertThat(invalidFields(request("Sala", SpaceType.OTHER, capacity, 1L, null, null, null))).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1, -50, Integer.MIN_VALUE})
        void US_RES_01_CA3_capacidadCeroONegativaEsInvalida(int capacity) {
            assertThat(invalidFields(request("Sala", SpaceType.OTHER, capacity, 1L, null, null, null)))
                    .containsExactly("capacity");
        }

        @Test
        void capacidadAusenteEsInvalida() {
            CreateSpaceRequest request = request("Sala", SpaceType.OTHER, null, 1L, null, null, null);

            assertThat(invalidFields(request)).containsExactly("capacity");
            assertThat(messageOf(request, "capacity")).isEqualTo("es obligatoria");
        }

        @ParameterizedTest
        @ValueSource(longs = {1, 50000, Long.MAX_VALUE})
        void precioDeUnoEnAdelanteEsValido(long price) {
            assertThat(invalidFields(request("Sala", SpaceType.OTHER, 1, price, null, null, null))).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(longs = {0, -1, -50000, Long.MIN_VALUE})
        void US_RES_01_CA3_precioCeroONegativoEsInvalido(long price) {
            assertThat(invalidFields(request("Sala", SpaceType.OTHER, 1, price, null, null, null)))
                    .containsExactly("pricePerHour");
        }

        @Test
        void precioAusenteEsInvalido() {
            assertThat(invalidFields(request("Sala", SpaceType.OTHER, 1, null, null, null, null)))
                    .containsExactly("pricePerHour");
        }
    }

    @Nested
    class ZonaHoraria {

        @Test
        void siFaltaSeUsaAmericaBogota() {
            assertThat(request("Sala", SpaceType.OTHER, 1, 1L, null, null, null).timezone()).isEqualTo("America/Bogota");
        }

        @ParameterizedTest
        @ValueSource(strings = {"America/Bogota", "America/New_York", "Europe/Madrid", "Asia/Kolkata", "UTC", "Etc/GMT+5",
                "Pacific/Chatham"})
        void zonasIanaValidas(String zone) {
            assertThat(invalidFields(request("Sala", SpaceType.OTHER, 1, 1L, zone, null, null))).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "UTC+5", "+05:00", "Z", "GMT+2", "Mars/Phobos", "america/bogota", "AMERICA/BOGOTA",
                "Bogota", "America/", "America\\Bogota", "EST", "PST8PDT2"})
        void loQueNoEsUnaZonaIanaEsInvalido(String zone) {
            assertThat(invalidFields(request("Sala", SpaceType.OTHER, 1, 1L, zone, null, null))).containsExactly("timezone");
        }

        @Test
        void losEspaciosDeLosExtremosSeQuitan() {
            CreateSpaceRequest request = request("Sala", SpaceType.OTHER, 1, 1L, "  America/Bogota ", null, null);

            assertThat(request.timezone()).isEqualTo("America/Bogota");
            assertThat(invalidFields(request)).isEmpty();
        }
    }

    @Nested
    class HorarioYAtributos {

        @Test
        void US_RES_01_CA3_unHorarioNoAlineadoSeReportaEnElCampoSchedule() {
            CreateSpaceRequest request = request("Sala", SpaceType.OTHER, 1, 1L, null,
                    Map.of("MONDAY", List.of(new TimeRange("08:10", "20:00"))), null);

            assertThat(invalidFields(request)).containsExactly("schedule");
            assertThat(messageOf(request, "schedule")).startsWith("MONDAY").contains("30 minutos");
        }

        @Test
        void unAtributoInvalidoSeReportaEnElCampoAttributes() {
            Map<String, Object> attributes = new HashMap<>();
            attributes.put("$where", true);

            assertThat(invalidFields(request("Sala", SpaceType.OTHER, 1, 1L, null, null, attributes))).containsExactly("attributes");
        }

        @Test
        void elMensajeNuncaSeInterpretaComoPlantillaDeValidacion() {
            // un valor ya validado no puede traer llaves ni "$", pero el escape protege si alguna regla futura repite texto
            Map<String, Object> attributes = Map.of("nota", "x".repeat(201));

            assertThat(messageOf(request("Sala", SpaceType.OTHER, 1, 1L, null, null, attributes), "attributes"))
                    .contains("'nota'").doesNotContain("${");
        }

        @Test
        void toDataCompletaLosSieteDiasYLosAtributosVacios() {
            SpaceData data = request("  Sala Andes ", SpaceType.COWORKING, 4, 1000L, null, LUNES, null).toData();

            assertThat(data.name()).isEqualTo("Sala Andes");
            assertThat(data.timezone()).isEqualTo("America/Bogota");
            assertThat(data.schedule()).containsOnlyKeys(DayOfWeek.values());
            assertThat(data.schedule().get(DayOfWeek.MONDAY)).containsExactly(new TimeRange("08:00", "20:00"));
            assertThat(data.schedule().get(DayOfWeek.SUNDAY)).isEmpty();
            assertThat(data.attributes()).isEmpty();
        }
    }
}
