package com.proyecto.resource.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.resource.config.JacksonConfig;
import com.proyecto.resource.domain.Space;
import com.proyecto.resource.domain.SpaceData;
import com.proyecto.resource.domain.TimeRange;
import com.proyecto.resource.identity.WebConfig;
import com.proyecto.resource.service.SpaceNameAlreadyExistsException;
import com.proyecto.resource.service.SpaceService;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(SpaceController.class)
@Import({WebConfig.class, ApiExceptionHandler.class, JacksonConfig.class})
class SpaceControllerTest {

    private static final String PROBLEM = "application/problem+json";
    private static final String ID = "3f2b8c1e-5d4a-4e6b-9c7d-1a2b3c4d5e6f";
    private static final String SPACE_ID = "6f1c2d3e-4a5b-4c7d-8e9f-0a1b2c3d4e5f";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean SpaceService service;

    @BeforeEach
    void elServicioDevuelveElEspacioQueRecibe() {
        when(service.create(any())).thenAnswer(call -> new Space(SPACE_ID, call.getArgument(0, SpaceData.class)));
    }

    // ---------------------------------------------------------------- utilidades

    private static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String role) {
        return request.header("X-User-Id", ID).header("X-User-Role", role);
    }

    private static Map<String, Object> validBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Sala Andes");
        body.put("type", "MEETING_ROOM");
        body.put("capacity", 10);
        body.put("pricePerHour", 50000);
        body.put("timezone", "America/Bogota");
        Map<String, Object> schedule = new LinkedHashMap<>();
        for (String day : List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY")) {
            schedule.put(day, List.of(Map.of("open", "08:00", "close", "20:00")));
        }
        body.put("schedule", schedule);
        body.put("attributes", new LinkedHashMap<>(Map.of("proyector", true, "pizarra", true)));
        return body;
    }

    private ResultActions createAs(String role, String rawBody) throws Exception {
        return mvc.perform(as(post("/resources/spaces"), role).contentType(MediaType.APPLICATION_JSON).content(rawBody));
    }

    private ResultActions create(Map<String, Object> body) throws Exception {
        return createAs("ADMIN", json.writeValueAsString(body));
    }

    // ---------------------------------------------------------------- US-RES-01 CA-1

    @Nested
    class Creacion {

        @Test
        void US_RES_01_CA1_201ConLocationYElEspacioExactoQueConsumeBooking() throws Exception {
            create(validBody())
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", "http://localhost/resources/spaces/" + SPACE_ID))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(content().json("""
                            {"id":"6f1c2d3e-4a5b-4c7d-8e9f-0a1b2c3d4e5f","name":"Sala Andes","type":"MEETING_ROOM",
                             "capacity":10,"pricePerHour":50000,"timezone":"America/Bogota",
                             "schedule":{"MONDAY":[{"open":"08:00","close":"20:00"}],
                                         "TUESDAY":[{"open":"08:00","close":"20:00"}],
                                         "WEDNESDAY":[{"open":"08:00","close":"20:00"}],
                                         "THURSDAY":[{"open":"08:00","close":"20:00"}],
                                         "FRIDAY":[{"open":"08:00","close":"20:00"}],
                                         "SATURDAY":[],"SUNDAY":[]},
                             "attributes":{"proyector":true,"pizarra":true},"status":"ACTIVE"}
                            """, true));
        }

        @Test
        void elServicioRecibeLosDatosNormalizados() throws Exception {
            Map<String, Object> body = validBody();
            body.put("name", "   Sala Andes   ");
            body.remove("timezone");
            body.put("schedule", Map.of("FRIDAY", List.of(Map.of("open", "14:00", "close", "16:00"),
                    Map.of("open", "08:00", "close", "10:00"))));

            create(body).andExpect(status().isCreated());

            ArgumentCaptor<SpaceData> data = ArgumentCaptor.forClass(SpaceData.class);
            verify(service).create(data.capture());
            assertThat(data.getValue().name()).isEqualTo("Sala Andes");
            assertThat(data.getValue().timezone()).isEqualTo("America/Bogota");
            assertThat(data.getValue().schedule()).containsOnlyKeys(DayOfWeek.values());
            assertThat(data.getValue().schedule().get(DayOfWeek.FRIDAY))
                    .containsExactly(new TimeRange("08:00", "10:00"), new TimeRange("14:00", "16:00"));
            assertThat(data.getValue().schedule().get(DayOfWeek.MONDAY)).isEmpty();
        }

        @Test
        void soloLosCamposObligatoriosBastan() throws Exception {
            createAs("ADMIN", "{\"name\":\"Cancha\",\"type\":\"SPORTS_COURT\",\"capacity\":1,\"pricePerHour\":1}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.timezone").value("America/Bogota"))
                    .andExpect(jsonPath("$.attributes").isEmpty())
                    .andExpect(jsonPath("$.schedule.MONDAY").isEmpty())
                    .andExpect(jsonPath("$.schedule.SUNDAY").isEmpty());
        }

        @Test
        void elClienteNoDecideElEstadoNiElId() throws Exception {
            Map<String, Object> body = validBody();
            body.put("status", "INACTIVE");
            body.put("id", "otro-id");
            body.put("version", 99);

            create(body).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.id").value(SPACE_ID))
                    .andExpect(jsonPath("$.version").doesNotExist());
        }

        @ParameterizedTest
        @ValueSource(strings = {"MEETING_ROOM", "CLASSROOM", "COWORKING", "SPORTS_COURT", "OTHER"})
        void RN_RES_02_losCincoTiposPermitidosSeAceptan(String type) throws Exception {
            Map<String, Object> body = validBody();
            body.put("type", type);

            create(body).andExpect(status().isCreated()).andExpect(jsonPath("$.type").value(type));
        }
    }

    // ---------------------------------------------------------------- US-RES-01 CA-2

    @Nested
    class SinPermisos {

        @Test
        void US_RES_01_CA2_unUserRecibe403ProblemJsonYNoSeCreaNada() throws Exception {
            createAs("USER", json.writeValueAsString(validBody()))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.title").exists())
                    .andExpect(jsonPath("$.instance").value("/resources/spaces"));
            verifyNoInteractions(service);
        }

        @Test
        void unUserConUnCuerpoInvalidoRecibe403YNoUnaListaDeErroresDeValidacion() throws Exception {
            createAs("USER", "{\"capacity\":0}")
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.errors").doesNotExist());
            createAs("USER", "esto no es json").andExpect(status().isForbidden());
            verifyNoInteractions(service);
        }

        @Test
        void sinCabecerasDeIdentidadEs401() throws Exception {
            mvc.perform(post("/resources/spaces").contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(validBody())))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.status").value(401));
            verifyNoInteractions(service);
        }

        @ParameterizedTest
        @ValueSource(strings = {"no-es-uuid", "", "1-1-1-1-1"})
        void unIdQueNoEsUuidEs401(String id) throws Exception {
            mvc.perform(post("/resources/spaces").header("X-User-Id", id).header("X-User-Role", "ADMIN")
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized());
        }

        @ParameterizedTest
        @ValueSource(strings = {"SUPERADMIN", "admin", ""})
        void unRolDesconocidoEs401NoEs403(String role) throws Exception {
            createAs(role, "{}").andExpect(status().isUnauthorized());
            verifyNoInteractions(service);
        }

        @Test
        void sinIdentidadYConCuerpoRotoEs401() throws Exception {
            mvc.perform(post("/resources/spaces").contentType(MediaType.APPLICATION_JSON).content("{rotó"))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ---------------------------------------------------------------- US-RES-01 CA-3

    @Nested
    class DatosInvalidos {

        static Stream<Arguments> camposInvalidos() {
            return Stream.of(
                    Arguments.of("capacity", 0, "capacity"),
                    Arguments.of("capacity", -1, "capacity"),
                    Arguments.of("capacity", null, "capacity"),
                    Arguments.of("capacity", 1.5, "capacity"),
                    Arguments.of("capacity", "10", "capacity"),
                    Arguments.of("capacity", 3_000_000_000L, "capacity"),
                    Arguments.of("capacity", true, "capacity"),
                    Arguments.of("pricePerHour", 0, "pricePerHour"),
                    Arguments.of("pricePerHour", -50000, "pricePerHour"),
                    Arguments.of("pricePerHour", 50000.5, "pricePerHour"),
                    Arguments.of("pricePerHour", 50000.0, "pricePerHour"),
                    Arguments.of("pricePerHour", "50000", "pricePerHour"),
                    Arguments.of("pricePerHour", null, "pricePerHour"),
                    Arguments.of("pricePerHour", new java.math.BigInteger("9223372036854775808"), "pricePerHour"),
                    Arguments.of("name", "ab", "name"),
                    Arguments.of("name", "a".repeat(81), "name"),
                    Arguments.of("name", "      ", "name"),
                    Arguments.of("name", null, "name"),
                    Arguments.of("name", 12345, "name"),
                    Arguments.of("name", List.of("Sala"), "name"),
                    Arguments.of("name", "Sala\nAndes", "name"),
                    Arguments.of("type", "NO_EXISTE", "type"),
                    Arguments.of("type", "meeting_room", "type"),
                    Arguments.of("type", null, "type"),
                    Arguments.of("type", 2, "type"),
                    Arguments.of("type", 0, "type"),
                    Arguments.of("type", "", "type"),
                    Arguments.of("capacity", "", "capacity"),
                    Arguments.of("name", true, "name"),
                    Arguments.of("name", 1.5, "name"),
                    Arguments.of("timezone", "Mars/Phobos", "timezone"),
                    Arguments.of("timezone", "UTC+5", "timezone"),
                    Arguments.of("timezone", "", "timezone"),
                    Arguments.of("timezone", 5, "timezone"),
                    Arguments.of("schedule", Map.of("MONDAY", List.of(Map.of("open", "08:10", "close", "20:00"))), "schedule"),
                    Arguments.of("schedule", Map.of("MONDAY", List.of(Map.of("open", "08:00", "close", "20:15"))), "schedule"),
                    Arguments.of("schedule", Map.of("MONDAY", List.of(Map.of("open", "20:00", "close", "08:00"))), "schedule"),
                    Arguments.of("schedule", Map.of("MONDAY", List.of(Map.of("open", "8:00", "close", "20:00"))), "schedule"),
                    Arguments.of("schedule", Map.of("MONDAY", List.of(Map.of("open", "08:00"))), "schedule"),
                    Arguments.of("schedule", Map.of("LUNES", List.of(Map.of("open", "08:00", "close", "20:00"))), "schedule"),
                    Arguments.of("schedule", Map.of("MONDAY", List.of(Map.of("open", "08:00", "close", "12:00"),
                            Map.of("open", "11:00", "close", "14:00"))), "schedule"),
                    Arguments.of("schedule", Map.of("MONDAY", "08:00-20:00"), "schedule.MONDAY"),
                    Arguments.of("schedule", Map.of("MONDAY", List.of(Map.of("open", 8, "close", "20:00"))), "schedule.MONDAY[0].open"),
                    Arguments.of("schedule", List.of("MONDAY"), "schedule"),
                    Arguments.of("schedule", "lunes a viernes", "schedule"),
                    Arguments.of("attributes", Map.of("anidado", Map.of("a", 1)), "attributes"),
                    Arguments.of("attributes", Map.of("lista", List.of(1, 2)), "attributes"),
                    Arguments.of("attributes", new LinkedHashMap<>(Map.of("$ne", 1)), "attributes"),
                    Arguments.of("attributes", new LinkedHashMap<>(Map.of("a.b", 1)), "attributes"),
                    Arguments.of("attributes", Map.of("nota", "x".repeat(201)), "attributes"),
                    Arguments.of("attributes", List.of("proyector"), "attributes"),
                    Arguments.of("attributes", "proyector", "attributes"));
        }

        @ParameterizedTest(name = "{0}={1} => error en {2}")
        @MethodSource("camposInvalidos")
        void US_RES_01_CA3_400ConElDetalleDelCampoYNoSeCreaNada(String field, Object value, String errorField)
                throws Exception {
            Map<String, Object> body = validBody();
            body.put(field, value);

            create(body)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.errors['" + errorField + "']").exists());
            verifyNoInteractions(service);
        }

        @Test
        void reportaTodosLosCamposInvalidosAlaVez() throws Exception {
            Map<String, Object> body = validBody();
            body.put("capacity", 0);
            body.put("pricePerHour", -1);
            body.put("name", "ab");

            create(body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.capacity").value("debe ser al menos 1"))
                    .andExpect(jsonPath("$.errors.pricePerHour").value("debe ser un entero mayor que 0"))
                    .andExpect(jsonPath("$.errors.name").value("debe tener entre 3 y 80 caracteres"));
        }

        @ParameterizedTest
        @CsvSource(delimiter = '|', value = {"pricePerHour|50000.5|debe ser un número entero",
                "capacity|\"10\"|debe ser un número entero", "capacity|true|debe ser un número entero",
                "name|12345|debe ser un texto", "name|true|debe ser un texto", "timezone|5|debe ser un texto"})
        void unValorDeOtroTipoDiceQueSeEsperaUnEnteroOUnTexto(String field, String rawValue, String message) throws Exception {
            String body = json.writeValueAsString(validBody()).replaceFirst("\"" + field + "\":[^,}]+", "\"" + field + "\":" + rawValue);

            createAs("ADMIN", body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors." + field).value(message));
        }

        @Test
        void unTipoDesconocidoListaLosPermitidosSinRepetirLoEnviado() throws Exception {
            Map<String, Object> body = validBody();
            body.put("type", "SECRETO_XYZ");

            create(body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.type").value(containsString("MEETING_ROOM, CLASSROOM, COWORKING, SPORTS_COURT, OTHER")))
                    .andExpect(content().string(not(containsString("SECRETO_XYZ"))));
        }

        @Test
        void elMensajeDelHorarioDiceQueDiaYPorQue() throws Exception {
            Map<String, Object> body = validBody();
            body.put("schedule", Map.of("MONDAY", List.of(Map.of("open", "08:10", "close", "20:00"))));

            create(body).andExpect(jsonPath("$.errors.schedule").value("MONDAY: 08:10-20:00 no está alineado a 30 minutos"));
        }

        @Test
        void unaClaveDeAtributoPeligrosaNoSeRepiteEnLaRespuesta() throws Exception {
            Map<String, Object> body = validBody();
            body.put("attributes", new LinkedHashMap<>(Map.of("$where", "sleep(1000)")));

            create(body).andExpect(status().isBadRequest())
                    .andExpect(content().string(not(containsString("$where"))))
                    .andExpect(content().string(not(containsString("sleep"))));
        }

        @Test
        void unNombreDeCampoEnormeEnElJsonSeRecortaEnLosErrores() throws Exception {
            Map<String, Object> body = validBody();
            body.put("schedule", Map.of("a".repeat(5000), 1));

            String response = create(body).andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();

            assertThat(response.length()).isLessThan(1000);
        }

        @Test
        void jsonMalformadoEs400ProblemJsonSinErrores() throws Exception {
            createAs("ADMIN", "{\"name\":").andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.detail").value("El cuerpo de la petición falta o no es un JSON válido"))
                    .andExpect(jsonPath("$.errors").doesNotExist());
            verifyNoInteractions(service);
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "[]", "null", "\"texto\"", "12"})
        void unCuerpoQueNoEsUnObjetoEs400(String raw) throws Exception {
            createAs("ADMIN", raw).andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
            verifyNoInteractions(service);
        }

        @Test
        void sinCuerpoEs400() throws Exception {
            mvc.perform(as(post("/resources/spaces"), "ADMIN").contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void unObjetoVacioReportaLosCuatroCamposObligatorios() throws Exception {
            createAs("ADMIN", "{}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.name").exists())
                    .andExpect(jsonPath("$.errors.type").exists())
                    .andExpect(jsonPath("$.errors.capacity").exists())
                    .andExpect(jsonPath("$.errors.pricePerHour").exists())
                    .andExpect(jsonPath("$.errors.timezone").doesNotExist())
                    .andExpect(jsonPath("$.errors.schedule").doesNotExist());
        }

        @Test
        void contentTypeNoJsonEs415() throws Exception {
            mvc.perform(as(post("/resources/spaces"), "ADMIN").contentType(MediaType.TEXT_PLAIN).content("x"))
                    .andExpect(status().isUnsupportedMediaType())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
        }

        @Test
        void unMetodoNoPermitidoEs405() throws Exception {
            mvc.perform(as(delete("/resources/spaces"), "ADMIN")).andExpect(status().isMethodNotAllowed())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
        }
    }

    // ---------------------------------------------------------------- US-RES-01 CA-4 y fallos de infraestructura

    @Nested
    class Conflictos {

        @Test
        void US_RES_01_CA4_nombreDuplicadoEs409ProblemJson() throws Exception {
            doThrow(new SpaceNameAlreadyExistsException()).when(service).create(any());

            create(validBody()).andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.detail").value("Ya existe un espacio con ese nombre"));
        }

        @Test
        void siMongoNoRespondeEs503ProblemJsonSinFiltrarElError() throws Exception {
            doThrow(new DataAccessResourceFailureException("mongodb://usuario:clave@mongo:27017")).when(service).create(any());

            create(validBody()).andExpect(status().isServiceUnavailable())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.status").value(503))
                    .andExpect(content().string(not(containsString("clave"))));
        }

        @Test
        void unErrorInesperadoEs500ProblemJsonSinDetallesInternos() throws Exception {
            doThrow(new IllegalStateException("detalle interno secreto")).when(service).create(any());

            create(validBody()).andExpect(status().isInternalServerError())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.status").value(500))
                    .andExpect(content().string(not(containsString("secreto"))));
        }
    }

    @Test
    void laListaDeRangosDeUnDiaVacioSeAcepta() throws Exception {
        Map<String, Object> body = validBody();
        List<Object> empty = new ArrayList<>();
        body.put("schedule", Map.of("MONDAY", empty));

        create(body).andExpect(status().isCreated()).andExpect(jsonPath("$.schedule.MONDAY").isEmpty());
    }
}
