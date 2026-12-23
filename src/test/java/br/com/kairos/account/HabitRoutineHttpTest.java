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
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
        accounts.provision("habito.estados", PASSWORD);
        accounts.provision("habito.isolado", PASSWORD);
        accounts.provision("habito.progresso", PASSWORD);
        accounts.provision("agenda.excecao", PASSWORD);
        accounts.provision("agenda.outra", PASSWORD);
        accounts.provision("agenda.serie", PASSWORD);
        accounts.provision("agenda.concorrente", PASSWORD);
        accounts.provision("agenda.historico", PASSWORD);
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

        // Segunda-feira: dailyId continua DONE e weeklyId continua pendente.
        JsonNode pastMonday = read(owner.get("/api/routine?date=2026-12-21"));
        assertThat(itemState(pastMonday, dailyId)).isEqualTo("DONE");
        assertThat(itemState(pastMonday, weeklyId)).isEqualTo("PENDING");

        // Terça-feira não programada não pode ser concluída.
        assertThat(owner.send("PATCH", "/api/habits/" + weeklyId + "/occurrences/2026-12-22",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(409);

        // Reabertura de ocorrência realizada.
        var reopened = owner.send("PATCH", "/api/habits/" + dailyId + "/occurrences/2026-12-21",
                "{\"completed\":false}", token, Browser.JSON);
        assertThat(reopened.statusCode()).isEqualTo(200);
        assertThat(read(reopened).path("state").asString()).isEqualTo("PENDING");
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

        // Histórico: 14 (DONE), 15 (PENDING), 16 (PENDING, dia da mudança) e 18 (PENDING, dia da pausa).
        // Dia 17 (não programado) e 19..21 (pausado/arquivado) não aparecem no histórico.
        JsonNode history = read(owner.get("/api/habits/" + id + "/history?from=2026-12-14&to=2026-12-21"));
        assertThat(history).hasSize(4);
        assertThat(history.get(0).path("date").asString()).isEqualTo("2026-12-18");
        assertThat(history.get(0).path("state").asString()).isEqualTo("PENDING");
        assertThat(history.get(1).path("date").asString()).isEqualTo("2026-12-16");
        assertThat(history.get(1).path("state").asString()).isEqualTo("PENDING");
        assertThat(history.get(2).path("date").asString()).isEqualTo("2026-12-15");
        assertThat(history.get(2).path("state").asString()).isEqualTo("PENDING");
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

    @Test
    void estadosDeTarefaComDetalhesOpcionaisCorrecaoEIsolamento() throws Exception {
        Browser owner = signedIn("habito.estados");
        Browser other = signedIn("habito.isolado");
        var token = owner.token();
        var created = owner.send("POST", "/api/tasks", """
                {"title":"Revisar material fictício","scheduledDate":"2026-12-20"}
                """, token, Browser.JSON);
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(read(created).path("state").asString()).isEqualTo("PENDING");
        String path = "/api/tasks/" + read(created).path("id").asLong();
        assertThat(new Browser().get(path + "/history").statusCode()).isEqualTo(401);
        assertThat(other.get(path + "/history").statusCode()).isEqualTo(404);
        assertThat(change(other, other.token(), path, "{\"state\":\"MISSED\"}").statusCode()).isEqualTo(404);
        assertThat(change(owner, null, path, "{\"state\":\"MISSED\"}").statusCode()).isEqualTo(403);
        assertThat(change(owner, token, path, "{\"state\":\"LATE\"}").statusCode()).isEqualTo(400);
        assertThat(change(owner, token, path, "{\"state\":1}").statusCode()).isEqualTo(400);
        assertThat(change(owner, token, path, "{\"state\":\"DONE\",\"reason\":\"OUTRO\"}").statusCode()).isEqualTo(400);
        assertThat(change(owner, token, path, "{\"state\":\"MISSED\",\"details\":\""
                + "a".repeat(501) + "\"}").statusCode()).isEqualTo(400);
        assertThat(change(owner, token, path, "{\"state\":\"MISSED\"}").statusCode()).isEqualTo(200);
        String correction = """
                {"state":"MISSED","reason":"MUDANCA_PRIORIDADE","details":"  Prioridade revisada  "}
                """;
        clock.set(clock.instant().plusSeconds(60));
        assertThat(change(owner, token, path, correction).statusCode()).isEqualTo(200);
        assertThat(change(owner, token, path, correction).statusCode()).isEqualTo(200);
        assertThat(change(owner, token, path, "{\"state\":\"CANCELLED\"}").statusCode()).isEqualTo(409);
        assertThat(change(owner, token, path, "{\"state\":\"PENDING\"}").statusCode()).isEqualTo(200);
        assertThat(change(owner, token, path, "{\"state\":\"CANCELLED\"}").statusCode()).isEqualTo(200);
        var events = read(owner.get(path + "/history"));
        assertThat(events).hasSize(4);
        assertThat(events.get(0).path("newState").asString()).isEqualTo("CANCELLED");
        assertThat(events.get(2).path("previousState").asString()).isEqualTo("MISSED");
        assertThat(events.get(2).path("details").asString()).isEqualTo("Prioridade revisada");
        assertThat(events.get(2).path("reason").asString()).isEqualTo("MUDANCA_PRIORIDADE");
        assertThat(events.get(2).path("changedAt").asString()).isEqualTo("2026-12-21T15:01:00Z");
        assertThat(events.get(3).path("reason").isNull()).isTrue();
        assertThat(events.get(3).path("details").isNull()).isTrue();
    }

    @Test
    void conclusaoDeTarefaValidaConfirmacaoELimitesDaProgramacao() throws Exception {
        Browser owner = signedIn("habito.estados");
        Token token = owner.token();
        String path = createTaskForCompletion(owner, token, """
                {"title":"Tarefa futura fictícia","scheduledDate":"2026-12-22",
                 "scheduledTime":"23:50","durationMinutes":20}
                """);
        String done = "{\"state\":\"DONE\"}";
        String completion = "{\"completed\":true}";

        assertThat(change(owner, token, path, done).statusCode()).isEqualTo(409);
        assertThat(owner.send("PATCH", path + "/completion", completion, token, Browser.JSON).statusCode()).isEqualTo(409);
        assertThat(owner.send("PATCH", path + "/state?confirmedScheduledDate=2026-12-23", done, token, Browser.JSON)
                .statusCode()).isEqualTo(409);
        assertThat(read(owner.get(path + "/history"))).isEmpty();

        String confirmed = path + "/completion?confirmedScheduledDate=2026-12-22";
        var response = owner.send("PATCH", confirmed, completion, token, Browser.JSON);
        assertThat(response.statusCode()).isEqualTo(200);
        var early = read(response);
        assertThat(early.path("scheduledDate").asString()).isEqualTo("2026-12-22");
        assertThat(early.path("scheduledTime").asString()).startsWith("23:50");
        assertThat(early.path("durationMinutes").asInt()).isEqualTo(20);
        assertThat(early.path("completedAt").asString()).isEqualTo("2026-12-21T15:00:00Z");
        assertThat(early.path("punctuality").asString()).isEqualTo("EARLY");

        clock.set(Instant.parse("2026-12-23T02:50:00Z"));
        assertThat(read(change(owner, token, path, done)).path("completedAt")).isEqualTo(early.path("completedAt"));
        assertThat(read(owner.get(path + "/history"))).hasSize(1);
        assertThat(read(change(owner, token, path, "{\"state\":\"PENDING\"}")).path("completedAt").isNull()).isTrue();
        assertThat(read(change(owner, token, path, done)).path("punctuality").asString()).isEqualTo("ON_TIME");

        clock.set(Instant.parse("2026-12-23T03:10:00Z"));
        change(owner, token, path, "{\"state\":\"PENDING\"}");
        assertThat(read(change(owner, token, path, done)).path("punctuality").asString()).isEqualTo("ON_TIME");
        clock.set(clock.instant().plusSeconds(1));
        change(owner, token, path, "{\"state\":\"PENDING\"}");
        var late = read(change(owner, token, path, done));
        assertThat(late.path("punctuality").asString()).isEqualTo("LATE");
        assertThat(late.path("completedAt").asString()).isEqualTo("2026-12-23T03:10:01Z");
        assertThat(read(owner.get(path))).isEqualTo(late);
        var history = read(owner.get(path + "/history"));
        assertThat(history).hasSize(7);
        assertThat(history.get(0).path("changedAt")).isEqualTo(late.path("completedAt"));
    }

    @Test
    void conclusaoDeTarefaComDadosIncompletosOuLegadosNaoInventaPontualidade() throws Exception {
        Browser owner = signedIn("habito.estados");
        Token token = owner.token();
        for (String body : List.of(
                "{\"title\":\"Sem horário\",\"scheduledDate\":\"2026-12-21\"}",
                "{\"title\":\"Sem duração\",\"scheduledDate\":\"2026-12-21\",\"scheduledTime\":\"11:00\"}",
                "{\"title\":\"Sem data\",\"scheduledTime\":\"11:00\",\"durationMinutes\":30}")) {
            var done = read(change(owner, token, createTaskForCompletion(owner, token, body), "{\"state\":\"DONE\"}"));
            assertThat(done.path("completedAt").asString()).isEqualTo("2026-12-21T15:00:00Z");
            assertThat(done.path("punctuality").isNull()).isTrue();
        }

        String legacy = createTaskForCompletion(owner, token, """
                {"title":"Conclusão legada","scheduledDate":"2026-12-21","scheduledTime":"11:00","durationMinutes":30}
                """);
        database.update("UPDATE task SET state = 'DONE', completed = true WHERE id = ?",
                Long.parseLong(legacy.substring(legacy.lastIndexOf('/') + 1)));
        var unchanged = read(change(owner, token, legacy, "{\"state\":\"DONE\"}"));
        assertThat(unchanged.path("state").asString()).isEqualTo("DONE");
        assertThat(unchanged.path("completedAt").isNull()).isTrue();
        assertThat(unchanged.path("punctuality").isNull()).isTrue();
        assertThat(read(owner.get(legacy + "/history"))).isEmpty();
    }

    private String createTaskForCompletion(Browser owner, Token token, String body) throws Exception {
        var response = owner.send("POST", "/api/tasks", body, token, Browser.JSON);
        assertThat(response.statusCode()).isEqualTo(201);
        return response.headers().firstValue("Location").orElseThrow();
    }

    @Test
    void cancelamentoEReaberturaEmUmaOcorrenciaPreservamRecorrenciaEIndicadores() throws Exception {
        Browser owner = signedIn("habito.estados");
        Browser other = signedIn("habito.isolado");
        var token = owner.token();
        String progress = "/api/progress?from=2026-12-20&to=2026-12-21";
        var before = read(owner.get(progress)).path("days");
        long id = createHabit(owner, token, """
                {"name":"Treino fictício","startDate":"2026-12-20","frequency":"DAILY"}
                """);
        String path = "/api/habits/" + id + "/occurrences/";
        String yesterday = path + "2026-12-20";
        String today = path + "2026-12-21";
        String tomorrow = path + "2026-12-22";
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-20")), id)).isEqualTo("PENDING");
        assertThat(change(owner, token, yesterday, "{\"state\":\"DONE\"}").statusCode()).isEqualTo(200);
        assertThat(change(owner, token, today, "{\"state\":\"MISSED\",\"details\":\"Choveu\"}").statusCode()).isEqualTo(200);
        assertThat(change(owner, token, today, "{\"state\":\"PENDING\"}").statusCode()).isEqualTo(200);
        assertThat(change(owner, token, today, "{\"state\":\"CANCELLED\"}").statusCode()).isEqualTo(200);
        assertThat(change(owner, token, tomorrow, "{\"state\":\"MISSED\"}").statusCode()).isEqualTo(400);
        assertThat(change(owner, token, tomorrow, "{\"state\":\"CANCELLED\"}").statusCode()).isEqualTo(200);
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-22")), id)).isEqualTo("CANCELLED");
        assertThat(change(owner, token, tomorrow, "{\"state\":\"PENDING\"}").statusCode()).isEqualTo(200);
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-22")), id)).isEqualTo("PENDING");
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-20")), id)).isEqualTo("DONE");
        assertThat(itemState(read(owner.get("/api/routine")), id)).isEqualTo("CANCELLED");
        var days = read(owner.get(progress)).path("days");
        assertThat(days.get(0).path("habits").path("completed").asInt())
                .isEqualTo(before.get(0).path("habits").path("completed").asInt() + 1);
        assertThat(days.get(1).path("habits")).isEqualTo(before.get(1).path("habits"));
        assertThat(read(owner.get(today + "/history"))).hasSize(3);
        assertThat(other.get(today + "/history").statusCode()).isEqualTo(404);
        assertThat(change(other, other.token(), today, "{\"state\":\"PENDING\"}").statusCode()).isEqualTo(404);
        assertThat(database.queryForObject("SELECT COUNT(*) FROM habit_occurrence WHERE habit_id = ?",
                Integer.class, id)).isEqualTo(3);
    }

    @Test
    void transicoesConcorrentesPartindoDaMesmaOcorrenciaCriamUmEvento() throws Exception {
        Browser owner = signedIn("habito.estados");
        var token = owner.token();
        long id = createHabit(owner, token, """
                {"name":"Concorrência fictícia","startDate":"2026-12-21","frequency":"DAILY"}
                """);
        String path = "/api/habits/" + id + "/occurrences/2026-12-21";
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var done = pool.submit(() -> {
                start.await();
                return change(owner, token, path, "{\"state\":\"DONE\",\"expectedState\":\"PENDING\"}").statusCode();
            });
            var cancelled = pool.submit(() -> {
                start.await();
                return change(owner, token, path, "{\"state\":\"CANCELLED\",\"expectedState\":\"PENDING\"}").statusCode();
            });
            start.countDown();
            assertThat(new int[]{done.get(15, TimeUnit.SECONDS), cancelled.get(15, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(200, 409);
        }
        assertThat(read(owner.get(path + "/history"))).hasSize(1);
    }

    @Test
    void progressoEmHorarioFuturoDeHojeIncluiRealizadoENaoRealizadoEExcluiPendenteECancelado() throws Exception {
        Browser owner = signedIn("habito.progresso");
        var token = owner.token();
        long missedId = createHabit(owner, token, """
                {"name":"Futuro não realizado","startDate":"2026-12-21","frequency":"DAILY","scheduledTime":"18:00"}
                """);
        long doneId = createHabit(owner, token, """
                {"name":"Futuro realizado","startDate":"2026-12-21","frequency":"DAILY","scheduledTime":"19:00"}
                """);
        long cancelledId = createHabit(owner, token, """
                {"name":"Futuro cancelado","startDate":"2026-12-21","frequency":"DAILY","scheduledTime":"20:00"}
                """);
        createHabit(owner, token, """
                {"name":"Futuro pendente","startDate":"2026-12-21","frequency":"DAILY","scheduledTime":"21:00"}
                """);
        String query = "/api/progress?from=2026-12-21&to=2026-12-21";

        // Às 12:00 (America/Sao_Paulo), todas as 4 ocorrências futuras em PENDING ficam fora do denominador.
        var initial = read(owner.get(query)).path("days").get(0).path("habits");
        assertThat(initial.path("scheduled").asInt()).isZero();
        assertThat(initial.path("completed").asInt()).isZero();
        assertThat(initial.path("completedAsScheduled").asInt()).isZero();

        // MISSED explícito entra imediatamente no denominador, mesmo antes das 18:00.
        assertThat(change(owner, token, "/api/habits/" + missedId + "/occurrences/2026-12-21",
                "{\"state\":\"MISSED\",\"reason\":\"IMPREVISTO\"}").statusCode()).isEqualTo(200);
        var afterMissed = read(owner.get(query)).path("days").get(0).path("habits");
        assertThat(afterMissed.path("scheduled").asInt()).isEqualTo(1);
        assertThat(afterMissed.path("completed").asInt()).isZero();
        assertThat(afterMissed.path("completedAsScheduled").asInt()).isZero();

        // DONE entra em scheduled, completed e completedAsScheduled; CANCELLED e PENDING permanecem fora.
        assertThat(change(owner, token, "/api/habits/" + doneId + "/occurrences/2026-12-21",
                "{\"state\":\"DONE\"}").statusCode()).isEqualTo(200);
        assertThat(change(owner, token, "/api/habits/" + cancelledId + "/occurrences/2026-12-21",
                "{\"state\":\"CANCELLED\"}").statusCode()).isEqualTo(200);
        var midday = read(owner.get(query)).path("days").get(0).path("habits");
        assertThat(midday.path("scheduled").asInt()).isEqualTo(2);
        assertThat(midday.path("completed").asInt()).isEqualTo(1);
        assertThat(midday.path("completedAsScheduled").asInt()).isEqualTo(1);

        // Às 22:00 do mesmo dia em São Paulo, o PENDING das 21:00 passa a contar, mas o CANCELLED das 20:00 segue excluído.
        clock.set(Instant.parse("2026-12-22T01:00:00Z"));
        var night = read(owner.get(query)).path("days").get(0).path("habits");
        assertThat(night.path("scheduled").asInt()).isEqualTo(3);
        assertThat(night.path("completed").asInt()).isEqualTo(1);
        assertThat(night.path("completedAsScheduled").asInt()).isEqualTo(1);

        // Reaberto para PENDING antes do horário programado, volta a ser tratado como ocorrência futura pendente.
        resetClock();
        assertThat(change(owner, token, "/api/habits/" + missedId + "/occurrences/2026-12-21",
                "{\"state\":\"PENDING\"}").statusCode()).isEqualTo(200);
        var reopened = read(owner.get(query)).path("days").get(0).path("habits");
        assertThat(reopened.path("scheduled").asInt()).isEqualTo(1);
        assertThat(reopened.path("completed").asInt()).isEqualTo(1);
        assertThat(reopened.path("completedAsScheduled").asInt()).isEqualTo(1);
    }

    @Test
    void migracaoV6PreservaTarefasOcorrenciaEAnotacao() {
        String schema = "kr0164_migration_probe";
        var flyway = Flyway.configure().dataSource(database.getDataSource()).schemas(schema);
        flyway.target("6").load().migrate();
        database.update("INSERT INTO \"kr0164_migration_probe\".kairos_user (id, username, password_hash) VALUES (31, 'fixture', 'ficticio')");
        database.update("""
                INSERT INTO "kr0164_migration_probe".task (id, owner_id, title, notes, scheduled_date, scheduled_time,
                    duration_minutes, completed, version)
                VALUES (32, 31, 'Tarefa antiga', 'Notas antigas', DATE '2026-11-08', TIME '09:00:00', 30, TRUE, 7),
                       (33, 31, 'Pendente antiga', NULL, NULL, NULL, NULL, FALSE, 2)
                """);
        database.update("""
                INSERT INTO "kr0164_migration_probe".habit (id, owner_id, name, start_date, status, version)
                VALUES (34, 31, 'Hábito antigo', DATE '2026-11-01', 'ACTIVE', 0)
                """);
        database.update("""
                INSERT INTO "kr0164_migration_probe".habit_occurrence (id, habit_id, occurrence_date, completed_at)
                VALUES (35, 34, DATE '2026-11-08', TIMESTAMP WITH TIME ZONE '2026-11-08 12:00:00+00')
                """);
        database.update("""
                INSERT INTO "kr0164_migration_probe".activity_reflection (owner_id, kind, subject_id, period_start, reason, details)
                VALUES (31, 'HABIT', 34, DATE '2026-11-07', 'SAUDE', 'Anotação anterior')
                """);
        Flyway.configure().dataSource(database.getDataSource()).schemas(schema).load().migrate();
        assertThat(database.queryForList("""
                SELECT state FROM "kr0164_migration_probe".task ORDER BY id
                """, String.class)).containsExactly("DONE", "PENDING");
        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM "kr0164_migration_probe".task WHERE id = 32 AND owner_id = 31 AND version = 7
                  AND title = 'Tarefa antiga' AND notes = 'Notas antigas' AND scheduled_date = DATE '2026-11-08'
                  AND scheduled_time = TIME '09:00:00' AND duration_minutes = 30 AND completed = TRUE
                """, Integer.class)).isEqualTo(1);
        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM "kr0164_migration_probe".activity_state_change WHERE task_id IS NOT NULL
                """, Integer.class)).isZero();
        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM "kr0164_migration_probe".habit_occurrence h
                JOIN "kr0164_migration_probe".activity_state_change c ON c.occurrence_id = h.id
                WHERE h.id = 35 AND h.habit_id = 34 AND h.occurrence_date = DATE '2026-11-08' AND h.state = 'DONE'
                  AND c.new_state = 'DONE' AND c.previous_state IS NULL AND c.changed_at = h.completed_at
                  AND h.completed_at = TIMESTAMP WITH TIME ZONE '2026-11-08 12:00:00+00'
                """, Integer.class)).isEqualTo(1);
        assertThat(database.queryForObject("""
                SELECT details FROM "kr0164_migration_probe".activity_reflection WHERE subject_id = 34 AND reason = 'SAUDE'
                """, String.class)).isEqualTo("Anotação anterior");
    }

    @Test
    void excecaoPreservaIdentidadeEstadoEHistoricoERecusaColisoes() throws Exception {
        Browser owner = signedIn("agenda.excecao");
        Token token = owner.token();
        Browser other = signedIn("agenda.outra");
        long id = createHabit(owner, token, """
                {"name":"Alongar","startDate":"2026-12-14","frequency":"WEEKLY","weekdays":[1,3],
                 "scheduledTime":"08:00","durationMinutes":20}
                """);
        String origin = "/api/habits/" + id + "/occurrences/2026-12-16";
        assertThat(change(owner, token, origin, """
                {"state":"MISSED","reason":"CANSACO","details":"Observação fictícia"}
                """).statusCode()).isEqualTo(200);
        long occurrenceId = database.queryForObject("SELECT id FROM habit_occurrence WHERE habit_id = ?",
                Long.class, id);
        JsonNode before = read(owner.get(origin + "/history"));
        String sameDay = """
                {"scope":"ONLY_THIS","selectedDate":"2026-12-16","effectiveDate":"2026-12-16",
                 "scheduledTime":"08:00","durationMinutes":20}
                """;
        assertThat(schedule(owner, token, origin, sameDay)).isEqualTo(204);
        assertThat(database.queryForObject("SELECT schedule_exception FROM habit_occurrence WHERE id = ?",
                Boolean.class, occurrenceId)).isFalse();
        String sameDayChange = sameDay.replace("08:00", "08:45").replace("20}", "25}");
        assertThat(schedule(owner, token, origin, sameDayChange)).isEqualTo(204);
        assertThat(schedule(owner, token, origin, sameDayChange)).isEqualTo(204);
        JsonNode revised = read(owner.get("/api/routine?date=2026-12-16")).path("items").valueStream()
                .filter(i -> i.path("habitId").asLong() == id).findFirst().orElseThrow();
        assertThat(revised.path("scheduledTime").asString()).startsWith("08:45");
        assertThat(revised.path("durationMinutes").asInt()).isEqualTo(25);
        String move = """
                {"scope":"ONLY_THIS","selectedDate":"2026-12-16","effectiveDate":"2026-12-17",
                 "scheduledTime":"10:30","durationMinutes":35}
                """;
        assertThat(schedule(other, other.token(), origin, move)).isEqualTo(404);
        assertThat(schedule(owner, token, origin, move.replace("2026-12-17", "2026-12-21"))).isEqualTo(409);
        assertThat(schedule(owner, token, origin, move)).isEqualTo(204);
        assertThat(schedule(owner, token, origin, move)).isEqualTo(409);
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-16")), id)).isFalse();
        JsonNode target = read(owner.get("/api/routine?date=2026-12-17"));
        assertThat(itemState(target, id)).isEqualTo("MISSED");
        assertThat(itemScheduled(target, id)).isTrue();
        assertThat(target.path("items").valueStream().filter(i -> i.path("habitId").asLong() == id).findFirst()
                .orElseThrow().path("occurrenceDate").asString()).isEqualTo("2026-12-16");
        assertThat(read(owner.get(origin + "/history"))).isEqualTo(before);
        assertThat(database.queryForObject("SELECT id FROM habit_occurrence WHERE habit_id = ?", Long.class, id))
                .isEqualTo(occurrenceId);

        assertThat(schedule(owner, token, origin, move.replace("2026-12-16", "2026-12-17")
                .replace("\"10:30\"", "null"))).isEqualTo(204);
        assertThat(read(owner.get(origin + "/history"))).isEqualTo(before);
        assertThat(change(owner, token, origin, "{\"state\":\"PENDING\"}").statusCode()).isEqualTo(200);
        assertThat(change(owner, token, origin, "{\"state\":\"DONE\"}").statusCode()).isEqualTo(200);
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-17")), id)).isEqualTo("DONE");
        JsonNode correctedHistory = read(owner.get(origin + "/history"));
        assertThat(schedule(owner, token, origin, sameDayChange.replace(
                "\"selectedDate\":\"2026-12-16\"", "\"selectedDate\":\"2026-12-17\""))).isEqualTo(204);
        assertThat(hasItem(read(owner.get("/api/routine?date=2026-12-17")), id)).isFalse();
        assertThat(itemState(read(owner.get("/api/routine?date=2026-12-16")), id)).isEqualTo("DONE");
        assertThat(read(owner.get(origin + "/history"))).isEqualTo(correctedHistory);

    }

    @Test
    void serieVersionadaUsaVigenciaConfirmacaoEProtegeExcecoes() throws Exception {
        Browser owner = signedIn("agenda.serie");
        Token token = owner.token();
        long id = createHabit(owner, token, """
                {"name":"Praticar desenho","startDate":"2026-12-14","frequency":"WEEKLY","weekdays":[1,3],
                 "scheduledTime":"08:00","durationMinutes":20}
                """);
        String series = "/api/habits/" + id;
        String today = series + "/occurrences/2026-12-21";
        String future = series + "/occurrences/2026-12-23";
        assertThat(schedule(owner, token, today, """
                {"scope":"ONLY_THIS","selectedDate":"2026-12-21","effectiveDate":"2026-12-22",
                 "scheduledTime":"09:00","durationMinutes":10}
                """)).isEqualTo(204);
        assertThat(schedule(owner, token, future, """
                {"scope":"THIS_AND_FOLLOWING","selectedDate":"2026-12-23","frequency":"WEEKLY","weekdays":[3,5],
                 "scheduledTime":"14:00","durationMinutes":45}
                """)).isEqualTo(204);
        assertThat(read(owner.get(series + "/scheduling?date=2026-12-22")).path("scheduledTime").asString())
                .startsWith("08:00");
        assertThat(read(owner.get(series + "/scheduling?date=2026-12-23")).path("scheduledTime").asString())
                .startsWith("14:00");
        String all = """
                {"scope":"ALL","selectedDate":"2026-12-23","frequency":"WEEKLY","weekdays":[3],
                 "scheduledTime":"16:00","durationMinutes":25,"confirmed":true}
                """;
        assertThat(schedule(owner, token, future, all.replace("true", "false"))).isEqualTo(400);
        assertThat(schedule(owner, token, future, all.replace("[3]", "[2,3]"))).isEqualTo(409);
        assertThat(read(owner.get(series + "/scheduling?date=2026-12-23")).path("scheduledTime").asString())
                .startsWith("14:00");
        assertThat(schedule(owner, token, future, all)).isEqualTo(204);
        assertThat(read(owner.get(series + "/scheduling?date=2026-12-20")).path("scheduledTime").asString())
                .startsWith("08:00");
        assertThat(read(owner.get(series + "/scheduling?date=2026-12-21")).path("scheduledTime").asString())
                .startsWith("16:00");
        JsonNode exception = read(owner.get("/api/routine?date=2026-12-22")).path("items").valueStream()
                .filter(i -> i.path("habitId").asLong() == id).findFirst().orElseThrow();
        assertThat(exception.path("scheduledTime").asString()).startsWith("09:00");
        assertThat(exception.path("durationMinutes").asInt()).isEqualTo(10);
    }

    @Test
    void alteracoesConcorrentesNaoOcupamOMesmoDia() throws Exception {
        Browser owner = signedIn("agenda.concorrente");
        Browser sameOwner = signedIn("agenda.concorrente");
        Token token = owner.token();
        Token secondToken = sameOwner.token();
        long id = createHabit(owner, token, """
                {"name":"Ensaio concorrente","startDate":"2026-12-21","frequency":"WEEKLY","weekdays":[1,3]}
                """);
        String path = "/api/habits/" + id + "/occurrences/";
        String payload = """
                {"scope":"ONLY_THIS","selectedDate":"%s","effectiveDate":"2026-12-24","scheduledTime":"09:00"}
                """;
        var ready = new CountDownLatch(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                ready.countDown();
                assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
                return schedule(owner, token, path + "2026-12-21", payload.formatted("2026-12-21"));
            });
            var second = pool.submit(() -> {
                ready.countDown();
                assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
                return schedule(sameOwner, secondToken, path + "2026-12-23", payload.formatted("2026-12-23"));
            });
            assertThat(java.util.List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(204, 409);
        }
        assertThat(database.queryForObject("SELECT COUNT(*) FROM habit_occurrence WHERE habit_id = ?",
                Integer.class, id)).isEqualTo(1);
        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM activity_schedule_change c
                JOIN habit_occurrence o ON o.id = c.occurrence_id WHERE o.habit_id = ?
                """, Integer.class, id)).isEqualTo(1);
    }

    @Test
    void migracaoV7PreservaIdentidadeHistoricoETemposDaRecorrencia() {
        String schema = "kr0165_migration_probe";
        Flyway.configure().dataSource(database.getDataSource()).schemas(schema).target("7").load().migrate();
        database.update("""
                INSERT INTO "kr0165_migration_probe".kairos_user (id, username, password_hash) VALUES (81, 'fixture', 'ficticio')
                """);
        database.update("""
                INSERT INTO "kr0165_migration_probe".habit
                  (id, owner_id, name, scheduled_time, duration_minutes, start_date, status, version)
                VALUES (82, 81, 'Hábito V7', TIME '07:45:00', 20, DATE '2026-12-01', 'ACTIVE', 1)
                """);
        database.update("""
                INSERT INTO "kr0165_migration_probe".habit_schedule (habit_id, effective_from, weekdays_mask, active)
                VALUES (82, DATE '2026-12-01', 127, TRUE)
                """);
        database.update("""
                INSERT INTO "kr0165_migration_probe".habit_occurrence (id, habit_id, occurrence_date, state)
                VALUES (83, 82, DATE '2026-12-15', 'MISSED')
                """);
        database.update("""
                INSERT INTO "kr0165_migration_probe".activity_state_change
                  (occurrence_id, changed_at, previous_state, new_state, reason, details)
                VALUES (83, TIMESTAMP WITH TIME ZONE '2026-12-15 12:00:00+00', 'PENDING', 'MISSED', 'CANSACO', 'Registro V7')
                """);
        Flyway.configure().dataSource(database.getDataSource()).schemas(schema).target("8").load().migrate();
        Flyway.configure().dataSource(database.getDataSource()).schemas(schema).load().migrate();
        assertThat(database.queryForObject(
                "SELECT COUNT(*) FROM \"kr0165_migration_probe\".activity_schedule_change", Integer.class)).isZero();
        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM "kr0165_migration_probe".habit_occurrence o
                JOIN "kr0165_migration_probe".activity_state_change c ON c.occurrence_id = o.id
                JOIN "kr0165_migration_probe".habit_schedule s ON s.habit_id = o.habit_id
                WHERE o.id = 83 AND o.occurrence_date = o.effective_date AND o.schedule_exception = FALSE
                  AND o.state = 'MISSED' AND c.reason = 'CANSACO' AND c.details = 'Registro V7'
                  AND s.scheduled_time = TIME '07:45:00' AND s.duration_minutes = 20
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void historicoDeProgramacaoSeparaTarefaOcorrenciaESerie() throws Exception {
        Browser owner = signedIn("agenda.historico");
        Browser other = signedIn("agenda.outra");
        Token token = owner.token();
        var task = owner.send("POST", "/api/tasks", """
                {"title":"Revisar agenda", "scheduledDate":"2026-12-21","scheduledTime":"08:00","durationMinutes":30}
                """, token, Browser.JSON);
        assertThat(task.statusCode()).isEqualTo(201);
        String taskPath = "/api/tasks/" + read(task).path("id").asLong();
        String taskEdit = """
                {"title":"Revisar agenda","scheduledDate":"2026-12-22","scheduledTime":"10:00","durationMinutes":30,
                 "expectedSchedule":{"date":"2026-12-21","time":"08:00","duration":30},"observation":"  Ajuste de rotina  "}
                """;
        assertThat(owner.send("PUT", taskPath, taskEdit, token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PUT", taskPath, taskEdit, token, Browser.JSON).statusCode()).isEqualTo(409);
        JsonNode taskEvents = read(owner.get(taskPath + "/scheduling/history"));
        assertThat(taskEvents).hasSize(1);
        JsonNode taskChange = taskEvents.get(0);
        assertThat(taskChange.path("scope").asString()).isEqualTo("INDIVIDUAL");
        assertThat(taskChange.path("changedAt").asString()).isEqualTo("2026-12-21T15:00:00Z");
        assertThat(taskChange.path("previous").path("date").asString()).isEqualTo("2026-12-21");
        assertThat(taskChange.path("next").path("time").asString()).startsWith("10:00");
        assertThat(taskChange.path("observation").asString()).isEqualTo("Ajuste de rotina");
        assertThat(other.get(taskPath + "/scheduling/history").statusCode()).isEqualTo(404);
        assertThat(read(owner.get(taskPath + "/history"))).isEmpty();

        long id = createHabit(owner, token, """
                {"name":"Planejar","startDate":"2026-12-21","frequency":"WEEKLY","weekdays":[1,3],
                 "scheduledTime":"08:00","durationMinutes":30}
                """);
        String habitPath = "/api/habits/" + id;
        String occurrence = habitPath + "/occurrences/2026-12-21";
        String single = """
                {"scope":"ONLY_THIS","selectedDate":"2026-12-21","effectiveDate":"2026-12-22",
                 "scheduledTime":"09:00","durationMinutes":30}
                """;
        assertThat(schedule(owner, token, occurrence, single.replace("2026-12-22", "2026-12-23"))).isEqualTo(409);
        assertThat(read(owner.get(occurrence + "/scheduling/history"))).isEmpty();
        assertThat(schedule(owner, token, occurrence, single.replace("\"scope\"", "\"observation\":\"" + "a".repeat(501) + "\",\"scope\"")))
                .isEqualTo(400);
        assertThat(schedule(owner, token, occurrence, single)).isEqualTo(204);
        assertThat(schedule(owner, token, occurrence, single.replace("\"selectedDate\":\"2026-12-21\"", "\"selectedDate\":\"2026-12-22\"")))
                .isEqualTo(204);
        JsonNode history = read(owner.get(occurrence + "/scheduling/history"));
        assertThat(history).hasSize(1);
        assertThat(history.get(0).path("observation").isNull()).isTrue();
        assertThat(history.get(0).path("next").path("date").asString()).isEqualTo("2026-12-22");
        String series = """
                {"scope":"ALL","selectedDate":"2026-12-22","frequency":"WEEKLY","weekdays":[3,5],
                 "scheduledTime":"11:00","durationMinutes":20,"confirmed":true,"observation":"Alteração da série"}
                """;
        assertThat(schedule(owner, token, occurrence, series)).isEqualTo(204);
        assertThat(schedule(owner, token, occurrence, series)).isEqualTo(204);
        assertThat(read(owner.get(occurrence + "/scheduling/history"))).isEqualTo(history);
        JsonNode recurring = read(owner.get(habitPath + "/scheduling/history"));
        assertThat(recurring).hasSize(1);
        assertThat(recurring.get(0).path("scope").asString()).isEqualTo("ALL");
        assertThat(recurring.get(0).path("observation").asString()).isEqualTo("Alteração da série");
        assertThat(other.get(occurrence + "/scheduling/history").statusCode()).isEqualTo(404);
        assertThat(other.get(habitPath + "/scheduling/history").statusCode()).isEqualTo(404);
    }

    private int schedule(Browser browser, Token token, String path, String payload) throws Exception {
        return browser.send("PATCH", path + "/scheduling", payload, token, Browser.JSON).statusCode();
    }

    private HttpResponse<String> change(Browser browser, Token token, String path, String body) throws Exception {
        return browser.send("PATCH", path + "/state", body, token, Browser.JSON);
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
