package br.com.kairos.account;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${KAIROS_TEST_DB_URL:jdbc:h2:mem:kairos;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${KAIROS_TEST_DB_USER:sa}",
        "spring.datasource.password=${KAIROS_TEST_DB_PASSWORD:}"
})
@Import(RoutineKr0191HttpTest.ClockConfig.class)
class RoutineKr0191HttpTest {
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final String PASSWORD = "Senha ficticia rotina 2026!";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate database;

    @Autowired
    ObjectMapper json;

    @Autowired
    MutableClock clock;

    @BeforeAll
    static void contasFicticias(@Autowired AccountService accounts) {
        accounts.provision("rotina.titular", PASSWORD);
        accounts.provision("rotina.outra", PASSWORD);
        accounts.provision("rotina.categorias", PASSWORD);
        accounts.provision("rotina.exclusao", PASSWORD);
    }

    @BeforeEach
    void resetClock() {
        // Quarta-feira 2026-12-23 12:00 em America/Sao_Paulo
        clock.set(Instant.parse("2026-12-23T15:00:00Z"));
    }

    @Test
    void tarefaSuportaCategoriaEObservacaoComValidacaoEIsolamento() throws Exception {
        Browser owner = signedIn("rotina.titular");
        Browser other = signedIn("rotina.outra");
        Token token = owner.token();

        // Categoria inválida (> 40 caracteres ou NUL) retorna 400.
        assertThat(owner.send("POST", "/api/tasks", """
                {"title":"Inválida","category":"%s"}
                """.formatted("c".repeat(41)), token, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(owner.send("POST", "/api/tasks", """
                {"title":"Inválida","category":"Saúde\\u0000"}
                """, token, Browser.JSON).statusCode()).isEqualTo(400);

        // Criação com categoria, horário fixo sem duração e descrição.
        var created = owner.send("POST", "/api/tasks", """
                {
                  "title": "  Revisar rotina  ",
                  "category": "  Organização  ",
                  "notes": "Descrição opcional",
                  "scheduledDate": "2026-12-23",
                  "scheduledTime": "07:00"
                }
                """, token, Browser.JSON);
        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode createdNode = read(created);
        long taskId = createdNode.path("id").asLong();
        assertThat(createdNode.path("title").asString()).isEqualTo("Revisar rotina");
        assertThat(createdNode.path("category").asString()).isEqualTo("Organização");
        assertThat(createdNode.path("durationMinutes").isNull()).isTrue();
        assertThat(createdNode.path("observation").isNull()).isTrue();

        String taskPath = "/api/tasks/" + taskId;

        // Adicionar e editar observação com proteção CSRF e isolamento entre contas.
        assertThat(new Browser().send("PATCH", taskPath + "/observation",
                "{\"observation\":\"Nota\"}", null, Browser.JSON).statusCode()).isEqualTo(403);
        assertThat(other.send("PATCH", taskPath + "/observation",
                "{\"observation\":\"Invasão\"}", other.token(), Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(owner.send("PATCH", taskPath + "/observation",
                "{\"observation\":\"" + "x".repeat(501) + "\"}", token, Browser.JSON).statusCode()).isEqualTo(400);

        var withObs = owner.send("PATCH", taskPath + "/observation",
                "{\"observation\":\"  Separar documentos antes  \"}", token, Browser.JSON);
        assertThat(withObs.statusCode()).isEqualTo(200);
        assertThat(read(withObs).path("observation").asString()).isEqualTo("Separar documentos antes");

        // Marcar MISSED com observação sincroniza e desmarcar para PENDING preserva histórico e observação.
        var missed = owner.send("PATCH", taskPath + "/state", """
                {"state":"MISSED","reason":"IMPREVISTO","details":"Atraso externo"}
                """, token, Browser.JSON);
        assertThat(missed.statusCode()).isEqualTo(200);
        assertThat(read(missed).path("observation").asString()).isEqualTo("Atraso externo");

        var reopened = owner.send("PATCH", taskPath + "/state", "{\"state\":\"PENDING\"}", token, Browser.JSON);
        assertThat(reopened.statusCode()).isEqualTo(200);
        assertThat(read(reopened).path("state").asString()).isEqualTo("PENDING");
        assertThat(read(reopened).path("observation").asString()).isEqualTo("Atraso externo");
        assertThat(read(owner.get(taskPath + "/history"))).hasSize(2);
    }

    @Test
    void recorrentePermiteObservacaoEdicaoPorEscopoEExclusaoIndividualOuFuturaPreservandoHistorico() throws Exception {
        Browser owner = signedIn("rotina.exclusao");
        Browser other = signedIn("rotina.outra");
        Token token = owner.token();

        long habitId = read(owner.send("POST", "/api/habits", """
                {
                  "name": "Estudar inglês",
                  "category": "Estudos",
                  "description": "Prática diária",
                  "scheduledTime": "08:00",
                  "durationMinutes": 45,
                  "startDate": "2026-12-20",
                  "frequency": "DAILY"
                }
                """, token, Browser.JSON)).path("id").asLong();

        // Conclui dias 20 e 21 (histórico anterior) e marca não realizado no dia 22 com motivo.
        assertThat(owner.send("PATCH", "/api/habits/" + habitId + "/occurrences/2026-12-20/state",
                "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", "/api/habits/" + habitId + "/occurrences/2026-12-21/state",
                "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", "/api/habits/" + habitId + "/occurrences/2026-12-22/state", """
                {"state":"MISSED","reason":"CANSACO","details":"Dia longo"}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);

        // Observação em ocorrência pendente de hoje (23/12).
        String todayOcc = "/api/habits/" + habitId + "/occurrences/2026-12-23";
        assertThat(other.send("PATCH", todayOcc + "/observation",
                "{\"observation\":\"Invasão\"}", other.token(), Browser.JSON).statusCode()).isEqualTo(404);
        var obsResp = owner.send("PATCH", todayOcc + "/observation",
                "{\"observation\":\"  Focar em conversação  \"}", token, Browser.JSON);
        assertThat(obsResp.statusCode()).isEqualTo(200);
        assertThat(read(obsResp).path("observation").asString()).isEqualTo("Focar em conversação");

        // Edição THIS_AND_FOLLOWING atualizando metadados e horário a partir de 23/12.
        assertThat(owner.send("PATCH", todayOcc + "/scheduling", """
                {
                  "scope": "ONLY_THIS",
                  "selectedDate": "2026-12-23",
                  "effectiveDate": "2026-12-23",
                  "scheduledTime": "08:30",
                  "name": "Não permitido em ONLY_THIS"
                }
                """, token, Browser.JSON).statusCode()).isEqualTo(400);

        assertThat(owner.send("PATCH", todayOcc + "/scheduling", """
                {
                  "scope": "THIS_AND_FOLLOWING",
                  "selectedDate": "2026-12-23",
                  "scheduledTime": "08:30",
                  "durationMinutes": 60,
                  "frequency": "DAILY",
                  "weekdays": [],
                  "name": "Estudar inglês avançado",
                  "category": "Idiomas",
                  "description": "Conversação e leitura"
                }
                """, token, Browser.JSON).statusCode()).isEqualTo(204);

        JsonNode updatedToday = read(owner.get("/api/routine?date=2026-12-23")).path("items").get(0);
        assertThat(updatedToday.path("name").asString()).isEqualTo("Estudar inglês avançado");
        assertThat(updatedToday.path("category").asString()).isEqualTo("Idiomas");
        assertThat(updatedToday.path("scheduledTime").asString()).startsWith("08:30");
        assertThat(updatedToday.path("durationMinutes").asInt()).isEqualTo(60);

        // Exclusão individual (ONLY_THIS) do dia 22/12: some da rotina, não reaparece e preserva activity_state_change no banco.
        assertThat(other.send("DELETE",
                "/api/habits/" + habitId + "/occurrences/2026-12-22?scope=ONLY_THIS&selectedDate=2026-12-22",
                "", other.token(), null).statusCode()).isEqualTo(404);
        assertThat(owner.send("DELETE",
                "/api/habits/" + habitId + "/occurrences/2026-12-22?scope=ONLY_THIS&selectedDate=2026-12-22",
                "", token, null).statusCode()).isEqualTo(204);

        assertThat(hasHabit(read(owner.get("/api/routine?date=2026-12-22")), habitId)).isFalse();
        assertThat(hasHabit(read(owner.get("/api/routine/range?from=2026-12-22&to=2026-12-23")).get(0), habitId)).isFalse();
        assertThat(hasHabit(read(owner.get("/api/routine?date=2026-12-23")), habitId)).isTrue();
        assertThat(owner.send("PATCH", "/api/habits/" + habitId + "/occurrences/2026-12-22/state",
                "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM activity_state_change c
                JOIN habit_occurrence o ON o.id = c.occurrence_id
                WHERE o.habit_id = ? AND o.occurrence_date = DATE '2026-12-22' AND c.new_state = 'MISSED'
                """, Integer.class, habitId)).isEqualTo(1);

        // Exclusão desta e das próximas (THIS_AND_FOLLOWING) a partir de hoje (23/12):
        // remove 23/12 e datas futuras, mas preserva integralmente os registros históricos de 20/12 e 21/12!
        assertThat(owner.send("DELETE",
                "/api/habits/" + habitId + "/occurrences/2026-12-23?scope=THIS_AND_FOLLOWING&selectedDate=2026-12-23",
                "", token, null).statusCode()).isEqualTo(204);

        assertThat(hasHabit(read(owner.get("/api/routine?date=2026-12-23")), habitId)).isFalse();
        assertThat(hasHabit(read(owner.get("/api/routine?date=2026-12-24")), habitId)).isFalse();
        assertThat(read(owner.get("/api/routine?date=2026-12-20")).path("items").get(0).path("state").asString())
                .isEqualTo("DONE");
        assertThat(read(owner.get("/api/routine?date=2026-12-21")).path("items").get(0).path("state").asString())
                .isEqualTo("DONE");
        assertThat(read(owner.get("/api/habits/" + habitId)).path("status").asString()).isEqualTo("ARCHIVED");
    }

    @Test
    void progressoPorCategoriaIntegraTarefasEHabitosSemDuplicarEExcluiCanceladasESemCategoria() throws Exception {
        Browser owner = signedIn("rotina.categorias");
        Token token = owner.token();

        // Hábito em Saúde concluído em 23/12 (com reabertura e nova conclusão -> não pode duplicar!).
        long healthHabit = read(owner.send("POST", "/api/habits", """
                {"name":"Hidratar ao acordar","category":"Saúde","startDate":"2026-12-23","frequency":"DAILY"}
                """, token, Browser.JSON)).path("id").asLong();
        String occPath = "/api/habits/" + healthHabit + "/occurrences/2026-12-23/state";
        assertThat(owner.send("PATCH", occPath, "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", occPath, "{\"state\":\"PENDING\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", occPath, "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(200);

        // Tarefa em "saúde" (mesma categoria case-insensitive) concluída e outra pendente (já iniciada às 09:00).
        long doneHealthTask = read(owner.send("POST", "/api/tasks", """
                {"title":"Alongamento","category":"saúde","scheduledDate":"2026-12-23","scheduledTime":"08:00"}
                """, token, Browser.JSON)).path("id").asLong();
        assertThat(owner.send("PATCH", "/api/tasks/" + doneHealthTask + "/state",
                "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        // Reabre e conclui novamente para garantir zero duplicidade.
        assertThat(owner.send("PATCH", "/api/tasks/" + doneHealthTask + "/state",
                "{\"state\":\"PENDING\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", "/api/tasks/" + doneHealthTask + "/state",
                "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(200);

        assertThat(owner.send("POST", "/api/tasks", """
                {"title":"Consulta","category":"Saúde","scheduledDate":"2026-12-23","scheduledTime":"09:00"}
                """, token, Browser.JSON).statusCode()).isEqualTo(201);

        // Tarefa cancelada em Saúde -> não deve entrar no denominador nem no numerador!
        long cancelledHealthTask = read(owner.send("POST", "/api/tasks", """
                {"title":"Cancelada","category":"Saúde","scheduledDate":"2026-12-23","scheduledTime":"10:00"}
                """, token, Browser.JSON)).path("id").asLong();
        assertThat(owner.send("PATCH", "/api/tasks/" + cancelledHealthTask + "/state",
                "{\"state\":\"CANCELLED\"}", token, Browser.JSON).statusCode()).isEqualTo(200);

        // Tarefa sem categoria concluída -> não cria categoria vazia em categories.
        long uncategorizedTask = read(owner.send("POST", "/api/tasks", """
                {"title":"Sem categoria","scheduledDate":"2026-12-23","scheduledTime":"07:30"}
                """, token, Browser.JSON)).path("id").asLong();
        assertThat(owner.send("PATCH", "/api/tasks/" + uncategorizedTask + "/state",
                "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(200);

        JsonNode progress = read(owner.get("/api/progress?from=2026-12-23&to=2026-12-23"));
        JsonNode categories = progress.path("categories");
        assertThat(categories).hasSize(1);
        JsonNode saude = categories.get(0);
        assertThat(saude.path("category").asString()).isEqualTo("Saúde");
        assertThat(saude.path("completed").asInt()).isEqualTo(2);
        assertThat(saude.path("total").asInt()).isEqualTo(3);
        assertThat(saude.path("habitCompleted").asInt()).isEqualTo(1);
        assertThat(saude.path("taskCompleted").asInt()).isEqualTo(1);
        assertThat(saude.path("percentage").asDouble()).isEqualTo(66.7);
    }

    @Test
    void migracaoV11ParaV12PreservaTarefasEOcorrenciasExistentes() {
        String schema = "kr0191_migration_probe";
        Flyway.configure().dataSource(database.getDataSource()).schemas(schema).target("11").load().migrate();
        database.update("""
                INSERT INTO "kr0191_migration_probe".kairos_user (id, username, password_hash)
                VALUES (91, 'legado.v11', 'hashficticio')
                """);
        database.update("""
                INSERT INTO "kr0191_migration_probe".task
                  (id, owner_id, title, notes, scheduled_date, scheduled_time, completed, state, completed_at, version)
                VALUES (92, 91, 'Tarefa V11', 'Nota V11', DATE '2026-12-20', TIME '07:00:00', TRUE, 'DONE',
                        TIMESTAMP WITH TIME ZONE '2026-12-20 10:00:00+00', 1)
                """);
        database.update("""
                INSERT INTO "kr0191_migration_probe".habit (id, owner_id, name, category, start_date, status, version)
                VALUES (93, 91, 'Hábito V11', 'Saúde', DATE '2026-12-01', 'ACTIVE', 0)
                """);
        database.update("""
                INSERT INTO "kr0191_migration_probe".habit_occurrence
                  (id, habit_id, occurrence_date, effective_date, schedule_exception, state, completed_at)
                VALUES (94, 93, DATE '2026-12-20', DATE '2026-12-20', FALSE, 'DONE',
                        TIMESTAMP WITH TIME ZONE '2026-12-20 11:00:00+00')
                """);

        Flyway.configure().dataSource(database.getDataSource()).schemas(schema).load().migrate();

        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM "kr0191_migration_probe".task
                WHERE id = 92 AND title = 'Tarefa V11' AND category IS NULL AND observation IS NULL AND state = 'DONE'
                """, Integer.class)).isEqualTo(1);
        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM "kr0191_migration_probe".habit_occurrence
                WHERE id = 94 AND habit_id = 93 AND deleted = FALSE AND observation IS NULL AND state = 'DONE'
                """, Integer.class)).isEqualTo(1);
    }

    private static boolean hasHabit(JsonNode routineView, long habitId) {
        for (JsonNode item : routineView.path("items")) {
            if (item.path("habitId").asLong() == habitId) return true;
        }
        return false;
    }

    private Browser signedIn(String username) throws Exception {
        Browser browser = new Browser();
        assertThat(browser.login(username, PASSWORD, browser.token()).statusCode()).isEqualTo(204);
        return browser;
    }

    private JsonNode read(HttpResponse<String> response) {
        return json.readTree(response.body());
    }

    private class Browser {
        private static final String FORM = "application/x-www-form-urlencoded";
        private static final String JSON = "application/json";
        private final CookieManager cookies = new CookieManager();
        private final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies)
                .connectTimeout(Duration.ofSeconds(5)).build();

        HttpResponse<String> get(String path) throws Exception {
            return send("GET", path, "", null, null);
        }

        HttpResponse<String> login(String username, String password, Token token) throws Exception {
            return send("POST", "/api/auth/login",
                    "username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
                            + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8),
                    token, FORM);
        }

        Token token() throws Exception {
            var response = get("/api/auth/csrf");
            assertThat(response.statusCode()).isEqualTo(200);
            JsonNode body = read(response);
            return new Token(body.path("headerName").asString(), body.path("token").asString());
        }

        HttpResponse<String> send(String method, String path, String body, Token token, String contentType)
                throws Exception {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                    .timeout(Duration.ofSeconds(10)).header("Accept", "application/json, application/problem+json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
            if (token != null) {
                request.header(token.headerName(), token.value());
            }
            if (contentType != null) {
                request.header("Content-Type", contentType);
            }
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private record Token(String headerName, String value) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2026-12-23T15:00:00Z"), SAO_PAULO);
        }
    }

    static final class MutableClock extends Clock {
        private final AtomicReference<Instant> instant;
        private final ZoneId zone;

        MutableClock(Instant initial, ZoneId zone) {
            this.instant = new AtomicReference<>(initial);
            this.zone = zone;
        }

        void set(Instant value) {
            instant.set(value);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(instant.get(), zone);
        }

        @Override
        public Instant instant() {
            return instant.get();
        }
    }
}
