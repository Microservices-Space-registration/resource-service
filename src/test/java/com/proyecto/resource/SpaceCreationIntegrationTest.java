package com.proyecto.resource;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.model.Filters;
import com.proyecto.resource.domain.Space;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

class SpaceCreationIntegrationTest extends IntegrationTestBase {

    private static final String ADMIN_ID = "3f2b8c1e-5d4a-4e6b-9c7d-1a2b3c4d5e6f";

    @Autowired TestRestTemplate http;
    @Autowired MongoTemplate mongo;

    @BeforeEach
    void coleccionVacia() {
        mongo.remove(new Query(), Space.class); // borra documentos, conserva los índices
    }

    private static Map<String, Object> body(String name) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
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

    private ResponseEntity<String> post(String role, Object body, String... extraHeaders) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (role != null) {
            headers.add("X-User-Id", ADMIN_ID);
            headers.add("X-User-Role", role);
        }
        for (int i = 0; i < extraHeaders.length; i += 2) {
            headers.add(extraHeaders[i], extraHeaders[i + 1]);
        }
        return http.exchange("/resources/spaces", HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
    }

    private long stored() {
        return mongo.count(new Query(), Space.class);
    }

    private Document rawDocument(String id) {
        return mongo.getCollection("spaces").find(Filters.eq("_id", id)).first();
    }

    @Test
    void US_RES_01_CA1_creaElEspacioActivoYLoGuardaEnMongoTalComoSeEnvio() {
        ResponseEntity<String> response = post("ADMIN", body("Sala Andes"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String id = JsonPath.read(response.getBody(), "$.id");
        assertThat(response.getHeaders().getLocation().getPath()).isEqualTo("/resources/spaces/" + id);
        assertThat(JsonPath.<String>read(response.getBody(), "$.name")).isEqualTo("Sala Andes");
        assertThat(JsonPath.<String>read(response.getBody(), "$.type")).isEqualTo("MEETING_ROOM");
        assertThat(JsonPath.<Integer>read(response.getBody(), "$.capacity")).isEqualTo(10);
        assertThat(JsonPath.<Integer>read(response.getBody(), "$.pricePerHour")).isEqualTo(50000);
        assertThat(JsonPath.<String>read(response.getBody(), "$.status")).isEqualTo("ACTIVE");
        assertThat(JsonPath.<Map<String, Object>>read(response.getBody(), "$.schedule")).hasSize(7);
        assertThat(JsonPath.<List<?>>read(response.getBody(), "$.schedule.SATURDAY")).isEmpty();

        Document stored = rawDocument(id);
        assertThat(stored).isNotNull();
        assertThat(stored.get("_id")).isInstanceOf(String.class);
        assertThat(stored.getString("status")).isEqualTo("ACTIVE");
        assertThat(stored.getString("name")).isEqualTo("Sala Andes");
        assertThat(stored.getString("type")).isEqualTo("MEETING_ROOM");
        assertThat(stored.getInteger("capacity")).isEqualTo(10);
        assertThat(stored.get("pricePerHour")).isEqualTo(50000L);
        assertThat(stored.get("version")).isEqualTo(0L);
        Document schedule = stored.get("schedule", Document.class);
        assertThat(schedule.keySet()).containsExactly("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");
        assertThat(schedule.getList("MONDAY", Document.class)).singleElement()
                .satisfies(range -> assertThat(range).containsEntry("open", "08:00").containsEntry("close", "20:00"));
        assertThat(schedule.getList("SUNDAY", Document.class)).isEmpty();
        assertThat(stored.get("attributes", Document.class)).containsEntry("proyector", true).containsEntry("pizarra", true);
    }

    @Test
    void losAtributosConservanSuTipoEnMongo() {
        Map<String, Object> body = body("Sala tipos");
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("proyector", true);
        attributes.put("pisos", 3);
        attributes.put("metros", 4_000_000_000L);
        attributes.put("area", 12.5);
        attributes.put("sede", "Norte");
        body.put("attributes", attributes);

        String id = JsonPath.read(post("ADMIN", body).getBody(), "$.id");

        Document stored = rawDocument(id).get("attributes", Document.class);
        assertThat(stored.get("proyector")).isEqualTo(true);
        assertThat(stored.get("pisos")).isEqualTo(3);
        assertThat(stored.get("metros")).isEqualTo(4_000_000_000L);
        assertThat(stored.get("area")).isEqualTo(12.5);
        assertThat(stored.get("sede")).isEqualTo("Norte");
    }

    @Test
    void soloConLosCamposObligatoriosSeUsanLosValoresPorDefecto() {
        ResponseEntity<String> response = post("ADMIN", Map.of("name", "Cancha mínima", "type", "SPORTS_COURT",
                "capacity", 1, "pricePerHour", 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(JsonPath.<String>read(response.getBody(), "$.timezone")).isEqualTo("America/Bogota");
        assertThat(JsonPath.<Map<String, Object>>read(response.getBody(), "$.attributes")).isEmpty();
        assertThat(JsonPath.<Map<String, Object>>read(response.getBody(), "$.schedule")).hasSize(7);
    }

    @Test
    void elNombreSeGuardaSinLosEspaciosDeLosExtremosYSeAceptaUnicode() {
        ResponseEntity<String> response = post("ADMIN", body("  Sala Ñandú 🚀  "));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String id = JsonPath.read(response.getBody(), "$.id");
        assertThat(rawDocument(id).getString("name")).isEqualTo("Sala Ñandú 🚀");
    }

    @Test
    void losRangosSeGuardanOrdenadosYTodosLosDiasPresentes() {
        Map<String, Object> body = body("Sala ordenada");
        body.put("schedule", Map.of("FRIDAY", List.of(Map.of("open", "14:00", "close", "16:00"),
                Map.of("open", "08:00", "close", "10:00"))));

        String id = JsonPath.read(post("ADMIN", body).getBody(), "$.id");

        Document schedule = rawDocument(id).get("schedule", Document.class);
        assertThat(schedule.getList("FRIDAY", Document.class)).extracting(range -> range.getString("open"))
                .containsExactly("08:00", "14:00");
        assertThat(schedule.keySet()).hasSize(7);
    }

    @Test
    void US_RES_01_CA2_unUserRecibe403YNoSeCreaNada() {
        ResponseEntity<String> response = post("USER", body("Sala Andes"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getHeaders().getContentType().toString()).contains("problem+json");
        assertThat(stored()).isZero();
    }

    @Test
    void sinIdentidadRecibe401YNoSeCreaNada() {
        ResponseEntity<String> response = post(null, body("Sala Andes"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getHeaders().getContentType().toString()).contains("problem+json");
        assertThat(stored()).isZero();
    }

    @Test
    void US_RES_01_CA3_datosInvalidosRecibenElDetalleYNoCreanNada() {
        Map<String, Object> body = body("Sala invalida");
        body.put("capacity", 0);
        body.put("pricePerHour", -5);
        body.put("schedule", Map.of("MONDAY", List.of(Map.of("open", "08:10", "close", "20:00"))));

        ResponseEntity<String> response = post("ADMIN", body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType().toString()).contains("problem+json");
        assertThat(JsonPath.<Map<String, String>>read(response.getBody(), "$.errors")).containsKeys("capacity", "pricePerHour", "schedule");
        assertThat(stored()).isZero();
    }

    @Test
    void unPrecioDecimalNoSeTruncaAEnteroYUnTipoNumericoNoEsUnOrdinal() {
        Map<String, Object> decimal = body("Sala decimal");
        decimal.put("pricePerHour", 50000.5);
        Map<String, Object> ordinal = body("Sala ordinal");
        ordinal.put("type", 2);
        Map<String, Object> texto = body("Sala texto");
        texto.put("capacity", "10");

        for (Map<String, Object> invalid : List.of(decimal, ordinal, texto)) {
            assertThat(post("ADMIN", invalid).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
        assertThat(stored()).isZero();
    }

    @Test
    void US_RES_01_CA4_elNombreDuplicadoEs409SinImportarMayusculasNiEspaciosDeLosExtremos() {
        assertThat(post("ADMIN", body("Sala Andes")).getStatusCode()).isEqualTo(HttpStatus.CREATED);

        for (String repeated : List.of("Sala Andes", "sala andes", "SALA ANDES", "  Sala Andes  ", "sAlA aNdEs")) {
            ResponseEntity<String> response = post("ADMIN", body(repeated));
            assertThat(response.getStatusCode()).as(repeated).isEqualTo(HttpStatus.CONFLICT);
            assertThat(response.getHeaders().getContentType().toString()).contains("problem+json");
        }
        assertThat(stored()).isEqualTo(1);
    }

    @Test
    void borde_unNombreQueSoloCambiaEnLaTildeEsOtroNombre() {
        assertThat(post("ADMIN", body("Sala Andes")).getStatusCode()).isEqualTo(HttpStatus.CREATED);

        assertThat(post("ADMIN", body("Sala Andés")).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(stored()).isEqualTo(2);
    }

    @Test
    void concurrencia_variasAltasSimultaneasDelMismoNombreSoloCreanUnEspacio() throws Exception {
        int requests = 8;
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<HttpStatus>> results = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                String name = i % 2 == 0 ? "Sala Carrera" : "SALA CARRERA";
                Callable<HttpStatus> task = () -> {
                    start.await();
                    return HttpStatus.valueOf(post("ADMIN", body(name)).getStatusCode().value());
                };
                results.add(pool.submit(task));
            }
            start.countDown();

            List<HttpStatus> statuses = new ArrayList<>();
            for (Future<HttpStatus> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).filteredOn(HttpStatus.CREATED::equals).hasSize(1);
            assertThat(statuses).filteredOn(HttpStatus.CONFLICT::equals).hasSize(requests - 1);
            assertThat(stored()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void elNombreEsUnicoPorUnIndiceConCollationDeFuerzaDos() {
        IndexInfo index = mongo.indexOps(Space.class).getIndexInfo().stream()
                .filter(info -> info.getName().equals("uk_spaces_name_ci")).findFirst().orElseThrow();

        assertThat(index.isUnique()).isTrue();
        assertThat(index.getIndexFields()).singleElement().satisfies(field -> assertThat(field.getKey()).isEqualTo("name"));
        assertThat(index.getCollation()).hasValueSatisfying(collation -> {
            assertThat(collation.getString("locale")).isEqualTo("es");
            assertThat(collation.getInteger("strength")).isEqualTo(2);
        });
    }

    @Test
    void tras_elGateway_elLocationUsaLaUrlPublicaYNoElNombreInternoDelServicio() {
        ResponseEntity<String> response = post("ADMIN", body("Sala Gateway"),
                "X-Forwarded-Host", "localhost:8080", "X-Forwarded-Proto", "http", "X-Forwarded-Prefix", "/api");

        String id = JsonPath.read(response.getBody(), "$.id");
        assertThat(response.getHeaders().getLocation()).isEqualTo(URI.create("http://localhost:8080/api/resources/spaces/" + id));
    }

    @Test
    void OpenAPI_documentaElAltaConTodosSusCodigos() {
        String docs = http.getForObject("/v3/api-docs", String.class);

        assertThat(JsonPath.<Map<String, Object>>read(docs, "$.paths['/resources/spaces'].post.responses"))
                .containsKeys("201", "400", "401", "403", "409");
        assertThat(JsonPath.<String>read(docs, "$.paths['/resources/spaces'].post.summary")).contains("US-RES-01");
        assertThat(JsonPath.<Map<String, Object>>read(docs, "$.components.schemas.CreateSpaceRequest.properties"))
                .containsKeys("name", "type", "capacity", "pricePerHour", "timezone", "schedule", "attributes");
        assertThat(docs).contains("application/problem+json");
    }
}
