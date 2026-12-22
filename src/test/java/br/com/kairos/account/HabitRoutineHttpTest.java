package br.com.kairos.account;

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
import org.springframework.dao.DataIntegrityViolationException;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${KAIROS_TEST_DB_URL:jdbc:h2:mem:kairos;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${KAIROS_TEST_DB_USER:sa}",
        "spring.datasource.password=${KAIROS_TEST_DB_PASSWORD:}"
})
@Import(HabitRoutineHttpTest.ClockConfig.class)
class HabitRoutineHttpTest {
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final String PASSWORD = "Senha fictícia hábitos 2026!";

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
        accounts.provision("habito.alfa", PASSWORD);
        accounts.provision("habito.beta", PASSWORD);
    }

    @BeforeEach
    void resetClock() {
        // 2026-12-21 12:00 em America/Sao_Paulo (segunda-feira)
        clock.set(Instant.parse("2026-12-21T15:00:00Z"));
    }

    @Test
    void contratoDailyPadronizadoECicloDeVidaDeHabitos() throws Exception {
        Browser owner = signedIn("habito.alfa");
        var token = owner.token();

        var created = owner.send("POST", "/api/habits", """
                {
                  "name": "  Meditar  ",
                  "description": "Respiração guiada",
                  "category": "Saúde",
                  "scheduledTime": "07:00",
                  "durationMinutes": 15,
                  "startDate": "2026-12-21",
                  "frequency": "DAILY",
                  "weekdays": []
                }
                """, token, Browser.JSON);
        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode createdBody = read(created);
        long id = createdBody.path("id").asLong();
        assertThat(createdBody.path("name").asString()).isEqualTo("Meditar");
        assertThat(createdBody.path("frequency").asString()).isEqualTo("DAILY");
        assertThat(createdBody.path("weekdays").isEmpty()).isTrue();
        assertThat(createdBody.path("status").asString()).isEqualTo("ACTIVE");

        // Round-trip: o payload devolvido para DAILY deve ser aceito no PUT sem conflito de weekdays.
        var roundTrip = owner.send("PUT", "/api/habits/" + id, """
                {
                  "name": "Meditar 20 min",
                  "description": "Respiração guiada",
                  "category": "Saúde",
                  "scheduledTime": "07:15",
                  "durationMinutes": 20,
                  "startDate": "2026-12-21",
                  "frequency": "DAILY",
                  "weekdays": []
                }
                """, token, Browser.JSON);
        assertThat(roundTrip.statusCode()).isEqualTo(200);
        assertThat(read(roundTrip).path("name").asString()).isEqualTo("Meditar 20 min");
        assertThat(read(roundTrip).path("weekdays").isEmpty()).isTrue();

        // Semanal com todos os 7 dias normaliza para DAILY com weekdays vazio.
        var sevenDays = owner.send("POST", "/api/habits", """
                {
                  "name": "Alongar",
                  "startDate": "2026-12-21",
                  "frequency": "WEEKLY",
                  "weekdays": [1, 2, 3, 4, 5, 6, 7]
                }
                """, token, Browser.JSON);
        assertThat(sevenDays.statusCode()).isEqualTo(201);
        assertThat(read(sevenDays).path("frequency").asString()).isEqualTo("DAILY");
        assertThat(read(sevenDays).path("weekdays").isEmpty()).isTrue();

        // Pausa, retomada, arquivamento e transições inválidas.
        assertThat(owner.send("POST", "/api/habits/" + id + "/resume", "", token, Browser.JSON).statusCode())
                .isEqualTo(409);
        var paused = owner.send("POST", "/api/habits/" + id + "/pause", "", token, Browser.JSON);
        assertThat(paused.statusCode()).isEqualTo(200);
        assertThat(read(paused).path("status").asString()).isEqualTo("PAUSED");
        assertThat(owner.send("POST", "/api/habits/" + id + "/pause", "", token, Browser.JSON).statusCode())
                .isEqualTo(409);

        var resumed = owner.send("POST", "/api/habits/" + id + "/resume", "", token, Browser.JSON);
        assertThat(resumed.statusCode()).isEqualTo(200);
        assertThat(read(resumed).path("status").asString()).isEqualTo("ACTIVE");

        var archived = owner.send("POST", "/api/habits/" + id + "/archive", "", token, Browser.JSON);
        assertThat(archived.statusCode()).isEqualTo(200);
        assertThat(read(archived).path("status").asString()).isEqualTo("ARCHIVED");
        assertThat(owner.send("POST", "/api/habits/" + id + "/archive", "", token, Browser.JSON).statusCode())
                .isEqualTo(409);
        assertThat(owner.send("POST", "/api/habits/" + id + "/resume", "", token, Browser.JSON).statusCode())
                .isEqualTo(409);
        assertThat(owner.send("PUT", "/api/habits/" + id, """
                {"name":"Alterado","startDate":"2026-12-21","frequency":"DAILY","weekdays":[]}
                """, token, Browser.JSON).statusCode()).isEqualTo(409);
    }

    @Test
    void calendarioEmLotePreservaOcorrenciasEIsolaContas() throws Exception {
        String path = "/api/routine/range?from=2026-12-21&to=2026-12-27";
        assertThat(new Browser().get(path).statusCode()).isEqualTo(401);
        Browser owner = signedIn("habito.alfa");
        Browser other = signedIn("habito.beta");
        var token = owner.token();
        var created = owner.send("POST", "/api/habits", """
                {"name":"Calendário em lote","startDate":"2026-12-21","frequency":"WEEKLY","weekdays":[1,3]}
                """, token, Browser.JSON);
        assertThat(created.statusCode()).isEqualTo(201);
        long id = read(created).path("id").asLong();
        assertThat(owner.send("PATCH", "/api/habits/" + id + "/occurrences/2026-12-21",
                """
                {"completed":true}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);
        var response = owner.get(path);
        assertThat(response.statusCode()).isEqualTo(200);
        var week = read(response);
        assertThat(week.size()).isEqualTo(7);
        assertThat(week.get(0).path("date").asString()).isEqualTo("2026-12-21");
        assertThat(week.get(6).path("date").asString()).isEqualTo("2026-12-27");
        assertThat(itemState(week.get(0), id)).isEqualTo("DONE");
        assertThat(hasItem(week.get(1), id)).isFalse();
        assertThat(itemState(week.get(2), id)).isEqualTo("PENDING");
        assertThat(hasItem(read(other.get(path)).get(0), id)).isFalse();
        assertThat(owner.get("/api/routine/range?from=2026-12-21&to=2026-12-20").statusCode()).isEqualTo(400);
        assertThat(owner.get("/api/routine/range?from=2026-12-01&to=2027-01-12").statusCode()).isEqualTo(400);
        assertThat(read(owner.get("/api/routine/range?from=2027-12-22&to=2027-12-28")).size()).isEqualTo(1);
    }

    @Test
    void rotinaDiariaFusoHorarioIndependenciaEDuplicidade() throws Exception {
        Browser owner = signedIn("habito.alfa");
        var token = owner.token();

        // 2026-12-22 01:30 UTC ainda é 2026-12-21 22:30 em America/Sao_Paulo (segunda-feira).
        clock.set(Instant.parse("2026-12-22T01:30:00Z"));
        var dailyId = createHabit(owner, token, """
                {"name":"Ler","category":"Estudos","scheduledTime":"08:00","durationMinutes":30,
                 "startDate":"2026-12-21","frequency":"DAILY"}
                """);
        var weeklyId = createHabit(owner, token, """
                {"name":"Correr","category":"Saúde","scheduledTime":"06:30","durationMinutes":40,
                 "startDate":"2026-12-21","frequency":"WEEKLY","weekdays":[1, 3, 5]}
                """);

        JsonNode monday = read(owner.get("/api/routine"));
        assertThat(monday.path("today").asString()).isEqualTo("2026-12-21");
        assertThat(monday.path("date").asString()).isEqualTo("2026-12-21");
        assertThat(itemState(monday, dailyId)).isEqualTo("PENDING");
        assertThat(itemState(monday, weeklyId)).isEqualTo("PENDING");

        // Bloqueia conclusão em data futura e anterior ao início.
        assertThat(owner.send("PATCH", "/api/habits/" + dailyId + "/occurrences/2026-12-22",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(owner.send("PATCH", "/api/habits/" + dailyId + "/occurrences/2026-12-20",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(400);

        // Conclui segunda-feira duas vezes: idempotente e sem duplicidade no banco.
        var done1 = owner.send("PATCH", "/api/habits/" + dailyId + "/occurrences/2026-12-21",
                "{\"completed\":true}", token, Browser.JSON);
        assertThat(done1.statusCode()).isEqualTo(200);
        assertThat(read(done1).path("state").asString()).isEqualTo("DONE");
        var done2 = owner.send("PATCH", "/api/habits/" + dailyId + "/occurrences/2026-12-21",
                "{\"completed\":true}", token, Browser.JSON);
        assertThat(done2.statusCode()).isEqualTo(200);
        assertThat(database.queryForObject(
                "SELECT COUNT(*) FROM habit_occurrence WHERE habit_id = ? AND occurrence_date = ?",
                Integer.class, dailyId, LocalDate.of(2026, 12, 21))).isEqualTo(1);
        assertThatThrownBy(() -> database.update(
                "INSERT INTO habit_occurrence (habit_id, occurrence_date, completed_at) VALUES (?, ?, CURRENT_TIMESTAMP)",
                dailyId, LocalDate.of(2026, 12, 21))).isInstanceOf(DataIntegrityViolationException.class);

        // Avança para 2026-12-22 03:05 UTC = 2026-12-22 00:05 em America/Sao_Paulo (terça-feira).
        clock.set(Instant.parse("2026-12-22T03:05:00Z"));
        JsonNode tuesday = read(owner.get("/api/routine"));
        assertThat(tuesday.path("today").asString()).isEqualTo("2026-12-22");
        assertThat(itemState(tuesday, dailyId)).isEqualTo("PENDING"); // ocorrência independente da de segunda
        assertThat(hasItem(tuesday, weeklyId)).isFalse(); // terça não está programada

        // Segunda-feira: dailyId continua DONE e weeklyId virou MISSED.
        JsonNode pastMonday = read(owner.get("/api/routine?date=2026-12-21"));
        assertThat(itemState(pastMonday, dailyId)).isEqualTo("DONE");
        assertThat(itemState(pastMonday, weeklyId)).isEqualTo("MISSED");

        // Terça-feira não programada não pode ser concluída.
        assertThat(owner.send("PATCH", "/api/habits/" + weeklyId + "/occurrences/2026-12-22",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(409);

        // Reabertura de ocorrência realizada.
        var reopened = owner.send("PATCH", "/api/habits/" + dailyId + "/occurrences/2026-12-21",
                "{\"completed\":false}", token, Browser.JSON);
        assertThat(reopened.statusCode()).isEqualTo(200);
        assertThat(read(reopened).path("state").asString()).isEqualTo("MISSED");
    }

    @Test
    void preservaHistoricoEmMudancasDeFrequenciaPausaEArquivamentoEPermiteCorrecaoPassada() throws Exception {
        Browser owner = signedIn("habito.alfa");
        var token = owner.token();

        // Dia 1: segunda 2026-12-14 -> cria hábito diário e conclui dia 14.
        clock.set(Instant.parse("2026-12-14T15:00:00Z"));
        long id = createHabit(owner, token, """
                {"name":"Escrever diário","startDate":"2026-12-14","frequency":"DAILY"}
                """);
        assertThat(owner.send("PATCH", "/api/habits/" + id + "/occurrences/2026-12-14",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(200);

        // Dia 3: quarta 2026-12-16 -> muda frequência para sexta-feira apenas ([5]).
        // A ocorrência do dia atual (16/12) deve ser preservada; a nova frequência vale a partir de 17/12.
        clock.set(Instant.parse("2026-12-16T15:00:00Z"));
        assertThat(owner.send("PUT", "/api/habits/" + id, """
                {"name":"Escrever diário","startDate":"2026-12-14","frequency":"WEEKLY","weekdays":[5]}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-16")), id)).isEqualTo("PENDING");

        // Dia 5: sexta 2026-12-18 -> pausa o hábito: preserva a ocorrência programada de hoje (18/12) e interrompe de 19/12 em diante.
        clock.set(Instant.parse("2026-12-18T15:00:00Z"));
        assertThat(owner.send("POST", "/api/habits/" + id + "/pause", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-18")), id)).isEqualTo("PENDING");
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-25")), id)).isFalse();

        // Dia 8: segunda 2026-12-21 -> arquiva o hábito.
        clock.set(Instant.parse("2026-12-21T15:00:00Z"));
        assertThat(owner.send("POST", "/api/habits/" + id + "/archive", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);

        // Histórico: 14 (DONE), 15 (MISSED), 16 (MISSED, dia da mudança) e 18 (MISSED, dia da pausa).
        // Dia 17 (não programado) e 19..21 (pausado/arquivado) não contam como MISSED.
        JsonNode history = read(owner.get("/api/habits/" + id + "/history?from=2026-12-14&to=2026-12-21"));
        assertThat(history).hasSize(4);
        assertThat(history.get(0).path("date").asString()).isEqualTo("2026-12-18");
        assertThat(history.get(0).path("state").asString()).isEqualTo("MISSED");
        assertThat(history.get(1).path("date").asString()).isEqualTo("2026-12-16");
        assertThat(history.get(1).path("state").asString()).isEqualTo("MISSED");
        assertThat(history.get(2).path("date").asString()).isEqualTo("2026-12-15");
        assertThat(history.get(2).path("state").asString()).isEqualTo("MISSED");
        assertThat(history.get(3).path("date").asString()).isEqualTo("2026-12-14");
        assertThat(history.get(3).path("state").asString()).isEqualTo("DONE");

        // Mesmo arquivado, permite corrigir as ocorrências passadas válidas (15/12, 16/12 e 18/12).
        var fixed = owner.send("PATCH", "/api/habits/" + id + "/occurrences/2026-12-15",
                "{\"completed\":true}", token, Browser.JSON);
        assertThat(fixed.statusCode()).isEqualTo(200);
        assertThat(read(fixed).path("state").asString()).isEqualTo("DONE");
        assertThat(owner.send("PATCH", "/api/habits/" + id + "/occurrences/2026-12-16",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", "/api/habits/" + id + "/occurrences/2026-12-18",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(200);

        // Mas rejeita concluir dia não programado (17/12) ou após arquivamento (21/12).
        assertThat(owner.send("PATCH", "/api/habits/" + id + "/occurrences/2026-12-17",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(409);
        assertThat(owner.send("PATCH", "/api/habits/" + id + "/occurrences/2026-12-21",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(409);
    }

    @Test
    void habitoComInicioFuturoAplicaEdicaoPausaRetomadaEArquivamentoDesdeAPrimeiraOcorrencia() throws Exception {
        Browser owner = signedIn("habito.alfa");
        var token = owner.token();

        // Hoje é segunda 2026-12-21; hábito inicia na próxima segunda 2026-12-28 (segunda e quarta).
        long id = createHabit(owner, token, """
                {"name":"Planejar semana","startDate":"2026-12-28","frequency":"WEEKLY","weekdays":[1, 3]}
                """);
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-21")), id)).isFalse();
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-28")), id)).isTrue();

        // Altera dias para terça-feira [2] enquanto início ainda é futuro.
        var edited = owner.send("PUT", "/api/habits/" + id, """
                {"name":"Planejar semana","startDate":"2026-12-28","frequency":"WEEKLY","weekdays":[2]}
                """, token, Browser.JSON);
        assertThat(edited.statusCode()).isEqualTo(200);
        assertThat(read(edited).path("weekdays")).hasSize(1);
        assertThat(read(edited).path("weekdays").get(0).asInt()).isEqualTo(2);
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-28")), id)).isFalse();
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-29")), id)).isTrue();

        // Pausa antes da data de início: não deve aparecer na primeira terça (29/12).
        assertThat(owner.send("POST", "/api/habits/" + id + "/pause", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-29")), id)).isFalse();

        // Antecipa a data de início ainda no futuro (22/12, terça) enquanto pausado: segue pausado.
        assertThat(owner.send("PUT", "/api/habits/" + id, """
                {"name":"Planejar semana","startDate":"2026-12-22","frequency":"WEEKLY","weekdays":[2]}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-22")), id)).isFalse();

        // Retoma antes do início: deve aparecer em 22/12 e 29/12.
        assertThat(owner.send("POST", "/api/habits/" + id + "/resume", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-22")), id)).isTrue();
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-29")), id)).isTrue();

        // Arquiva antes do início: não aparece em nenhuma data futura.
        assertThat(owner.send("POST", "/api/habits/" + id + "/archive", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-22")), id)).isFalse();
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-29")), id)).isFalse();
    }

    @Test
    void alteracaoDeRecorrenciaPreservaOcorrenciasAteODiaAtual() throws Exception {
        Browser owner = signedIn("habito.alfa");
        var token = owner.token();

        // Hábito iniciado na semana anterior (segunda 14/12) e hábito iniciado hoje (segunda 21/12).
        clock.set(Instant.parse("2026-12-21T15:00:00Z"));
        long startedEarlier = createHabit(owner, token, """
                {"name":"Revisar metas","startDate":"2026-12-14","frequency":"WEEKLY","weekdays":[1, 3]}
                """);
        long startedToday = createHabit(owner, token, """
                {"name":"Beber chá","startDate":"2026-12-21","frequency":"DAILY"}
                """);

        // Hoje (segunda 21/12), altera ambos para terça e quinta ([2, 4]).
        var updatedEarlier = owner.send("PUT", "/api/habits/" + startedEarlier, """
                {"name":"Revisar metas","startDate":"2026-12-14","frequency":"WEEKLY","weekdays":[2, 4]}
                """, token, Browser.JSON);
        assertThat(updatedEarlier.statusCode()).isEqualTo(200);
        assertThat(read(updatedEarlier).path("weekdays").toString()).isEqualTo("[2,4]");

        // Múltiplas alterações no mesmo dia (inclusive ida e volta para DAILY) não apagam a ocorrência de hoje.
        assertThat(owner.send("PUT", "/api/habits/" + startedToday, """
                {"name":"Beber chá","startDate":"2026-12-21","frequency":"WEEKLY","weekdays":[5]}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PUT", "/api/habits/" + startedToday, """
                {"name":"Beber chá","startDate":"2026-12-21","frequency":"DAILY","weekdays":[]}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PUT", "/api/habits/" + startedToday, """
                {"name":"Beber chá","startDate":"2026-12-21","frequency":"WEEKLY","weekdays":[2, 4]}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(database.queryForObject(
                "SELECT COUNT(*) FROM habit_schedule WHERE habit_id = ?", Integer.class, startedToday)).isEqualTo(2);

        // Na rotina de hoje (21/12), as ocorrências continuam programadas e pendentes.
        JsonNode routineToday = read(owner.get("/api/routine?date=2026-12-21"));
        assertThat(itemState(routineToday, startedEarlier)).isEqualTo("PENDING");
        assertThat(itemScheduled(routineToday, startedEarlier)).isTrue();
        assertThat(itemState(routineToday, startedToday)).isEqualTo("PENDING");
        assertThat(itemScheduled(routineToday, startedToday)).isTrue();

        // Concluir e reabrir hoje preserva a ocorrência programada de hoje.
        var doneToday = owner.send("PATCH", "/api/habits/" + startedToday + "/occurrences/2026-12-21",
                "{\"completed\":true}", token, Browser.JSON);
        assertThat(doneToday.statusCode()).isEqualTo(200);
        assertThat(read(doneToday).path("scheduled").asBoolean()).isTrue();
        var reopenedToday = owner.send("PATCH", "/api/habits/" + startedToday + "/occurrences/2026-12-21",
                "{\"completed\":false}", token, Browser.JSON);
        assertThat(reopenedToday.statusCode()).isEqualTo(200);
        assertThat(read(reopenedToday).path("state").asString()).isEqualTo("PENDING");
        assertThat(read(reopenedToday).path("scheduled").asBoolean()).isTrue();

        // Não permite avançar startDate apagando ocorrências não realizadas (14/12, 16/12) ou pendentes de hoje (21/12).
        assertThat(owner.send("PUT", "/api/habits/" + startedEarlier, """
                {"name":"Revisar metas","startDate":"2026-12-15","frequency":"WEEKLY","weekdays":[2, 4]}
                """, token, Browser.JSON).statusCode()).isEqualTo(409);
        assertThat(owner.send("PUT", "/api/habits/" + startedToday, """
                {"name":"Beber chá","startDate":"2026-12-22","frequency":"WEEKLY","weekdays":[2, 4]}
                """, token, Browser.JSON).statusCode()).isEqualTo(409);

        // Hábito criado hoje sem ocorrência até hoje (apenas sexta [5]) pode ter início adiado para o futuro.
        long noOccurrenceYet = createHabit(owner, token, """
                {"name":"Resumo semanal","startDate":"2026-12-21","frequency":"WEEKLY","weekdays":[5]}
                """);
        assertThat(owner.send("PUT", "/api/habits/" + noOccurrenceYet, """
                {"name":"Resumo semanal","startDate":"2026-12-28","frequency":"WEEKLY","weekdays":[5]}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);

        // Avança para terça 22/12: nova recorrência [2, 4] entra em vigor e ocorrências até 21/12 seguem no histórico.
        clock.set(Instant.parse("2026-12-22T15:00:00Z"));
        JsonNode routineTuesday = read(owner.get("/api/routine?date=2026-12-22"));
        assertThat(itemState(routineTuesday, startedEarlier)).isEqualTo("PENDING");
        assertThat(itemState(routineTuesday, startedToday)).isEqualTo("PENDING");

        JsonNode historyEarlier = read(owner.get(
                "/api/habits/" + startedEarlier + "/history?from=2026-12-14&to=2026-12-22"));
        assertThat(historyEarlier.findValues("date").stream().map(JsonNode::asString).toList())
                .containsExactly("2026-12-22", "2026-12-21", "2026-12-16", "2026-12-14");

        // Em 22/12 (terça), pausa startedEarlier (pendente hoje) e arquiva startedToday (concluído hoje):
        // ambos preservam as ocorrências de 22/12 e interrompem de 23/12 em diante.
        assertThat(owner.send("POST", "/api/habits/" + startedEarlier + "/pause", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-22")), startedEarlier)).isEqualTo("PENDING");
        assertThat(itemScheduled(read(owner.get("/api/routine?date=2026-12-22")), startedEarlier)).isTrue();
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-24")), startedEarlier)).isFalse();

        // Retomada no mesmo dia cancela a pausa futura sem afetar hoje; nova pausa volta a interromper o futuro.
        assertThat(owner.send("POST", "/api/habits/" + startedEarlier + "/resume", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-24")), startedEarlier)).isTrue();
        assertThat(owner.send("POST", "/api/habits/" + startedEarlier + "/pause", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);

        assertThat(owner.send("PATCH", "/api/habits/" + startedToday + "/occurrences/2026-12-22",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("POST", "/api/habits/" + startedToday + "/archive", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);
        JsonNode afterArchiveToday = read(owner.get("/api/routine?date=2026-12-22"));
        assertThat(itemState(afterArchiveToday, startedToday)).isEqualTo("DONE");
        assertThat(itemScheduled(afterArchiveToday, startedToday)).isTrue();
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-24")), startedToday)).isFalse();

        // Em quinta 24/12, retomar hábito pausado em dia anterior reativa imediatamente na própria quinta 24/12.
        clock.set(Instant.parse("2026-12-24T15:00:00Z"));
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-24")), startedEarlier)).isFalse();
        assertThat(owner.send("POST", "/api/habits/" + startedEarlier + "/resume", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-24")), startedEarlier)).isEqualTo("PENDING");
    }

    @Test
    void isolaDadosEntreContasEValidaEntradas() throws Exception {
        Browser guest = new Browser();
        assertThat(guest.get("/api/habits").statusCode()).isEqualTo(401);
        assertThat(guest.get("/api/routine").statusCode()).isEqualTo(401);

        Browser alfa = signedIn("habito.alfa");
        Browser beta = signedIn("habito.beta");
        var alfaToken = alfa.token();
        var betaToken = beta.token();

        long id = createHabit(alfa, alfaToken, """
                {"name":"Estudar Java","startDate":"2026-12-21","frequency":"DAILY"}
                """);

        // Sem CSRF retorna 403.
        assertThat(alfa.send("POST", "/api/habits", """
                {"name":"Sem CSRF","startDate":"2026-12-21","frequency":"DAILY"}
                """, null, Browser.JSON).statusCode()).isEqualTo(403);

        // Conta beta não enxerga nem altera hábitos, rotina, histórico ou ocorrências de alfa.
        assertThat(read(beta.get("/api/habits")).findValues("id")).noneMatch(v -> v.asLong() == id);
        assertThat(hasItem(read(beta.get("/api/routine")), id)).isFalse();
        assertThat(beta.get("/api/habits/" + id).statusCode()).isEqualTo(404);
        assertThat(beta.get("/api/habits/" + id + "/history").statusCode()).isEqualTo(404);
        assertThat(beta.send("PUT", "/api/habits/" + id, """
                {"name":"Invasão","startDate":"2026-12-21","frequency":"DAILY"}
                """, betaToken, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(beta.send("POST", "/api/habits/" + id + "/pause", "", betaToken, Browser.JSON).statusCode())
                .isEqualTo(404);
        assertThat(beta.send("POST", "/api/habits/" + id + "/resume", "", betaToken, Browser.JSON).statusCode())
                .isEqualTo(404);
        assertThat(beta.send("POST", "/api/habits/" + id + "/archive", "", betaToken, Browser.JSON).statusCode())
                .isEqualTo(404);
        assertThat(beta.send("PATCH", "/api/habits/" + id + "/occurrences/2026-12-21",
                "{\"completed\":true}", betaToken, Browser.JSON).statusCode()).isEqualTo(404);

        // Entradas inválidas retornam 400.
        for (String invalidBody : new String[]{
                "{\"name\":\" \",\"startDate\":\"2026-12-21\",\"frequency\":\"DAILY\"}",
                "{\"name\":\"Hábito\",\"startDate\":\"2026-12-21\",\"frequency\":\"DAILY\",\"weekdays\":[1]}",
                "{\"name\":\"Hábito\",\"startDate\":\"2026-12-21\",\"frequency\":\"WEEKLY\",\"weekdays\":[]}",
                "{\"name\":\"Hábito\",\"startDate\":\"2026-12-21\",\"frequency\":\"WEEKLY\",\"weekdays\":[8]}",
                "{\"name\":\"Hábito\",\"startDate\":\"2026-12-21\",\"frequency\":\"DAILY\",\"ownerId\":99}",
                "{\"name\":\"Hábito\",\"startDate\":\"2026-12-21\",\"frequency\":\"DAILY\",\"durationMinutes\":1.5}",
                "{\"name\":\"Hábito\\u0000\",\"startDate\":\"2026-12-21\",\"frequency\":\"DAILY\"}",
                "{\"name\":\"Hábito\",\"startDate\":\"2026-12-21\",\"frequency\":\"DAILY\",\"scheduledTime\":\"08:00:05\"}"
        }) {
            assertThat(alfa.send("POST", "/api/habits", invalidBody, alfaToken, Browser.JSON).statusCode())
                    .as("body: %s", invalidBody).isEqualTo(400);
        }
        assertThat(alfa.get("/api/habits/" + id + "/history?from=2026-12-21&to=2026-12-22").statusCode())
                .isEqualTo(400);
        assertThat(alfa.get("/api/habits/" + id + "/history?from=2026-12-21&to=2026-12-20").statusCode())
                .isEqualTo(400);
        assertThat(alfa.get("/api/routine?date=data-invalida").statusCode()).isEqualTo(400);
    }

    private long createHabit(Browser browser, Token token, String payload) throws Exception {
        var response = browser.send("POST", "/api/habits", payload, token, Browser.JSON);
        assertThat(response.statusCode()).isEqualTo(201);
        return read(response).path("id").asLong();
    }

    private boolean hasItem(JsonNode routineView, long habitId) {
        for (JsonNode item : routineView.path("items")) {
            if (item.path("habitId").asLong() == habitId) {
                return true;
            }
        }
        return false;
    }

    private String itemState(JsonNode routineView, long habitId) {
        for (JsonNode item : routineView.path("items")) {
            if (item.path("habitId").asLong() == habitId) {
                return item.path("state").asString();
            }
        }
        throw new AssertionError("Hábito " + habitId + " não encontrado na rotina: " + routineView);
    }

    private boolean itemScheduled(JsonNode routineView, long habitId) {
        for (JsonNode item : routineView.path("items")) {
            if (item.path("habitId").asLong() == habitId) {
                return item.path("scheduled").asBoolean();
            }
        }
        throw new AssertionError("Hábito " + habitId + " não encontrado na rotina: " + routineView);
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
            return new MutableClock(Instant.parse("2026-12-21T15:00:00Z"), SAO_PAULO);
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
