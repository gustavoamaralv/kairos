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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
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
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${KAIROS_TEST_DB_URL:jdbc:h2:mem:kairos;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${KAIROS_TEST_DB_USER:sa}",
        "spring.datasource.password=${KAIROS_TEST_DB_PASSWORD:}"
})
@Import(TrackingHttpTest.ClockConfig.class)
class TrackingHttpTest {
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final String PASSWORD = "Senha fictícia tracking 2026!";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate database;

    @Autowired
    PlatformTransactionManager transactions;

    @Autowired
    ObjectMapper json;

    @Autowired
    MutableClock clock;

    @BeforeAll
    static void contasFicticias(@Autowired AccountService accounts) {
        accounts.provision("track.alfa", PASSWORD);
        accounts.provision("track.beta", PASSWORD);
        accounts.provision("progress.owner", PASSWORD);
        accounts.provision("progress.empty", PASSWORD);
        accounts.provision("reflection.owner", PASSWORD);
        accounts.provision("quality.owner", PASSWORD);
        accounts.provision("insights.owner", PASSWORD);
        accounts.provision("insights.empty", PASSWORD);
        accounts.provision("insights.analysis", PASSWORD);
        accounts.provision("insights.analysis.empty", PASSWORD);
        accounts.provision("insights.suggest", PASSWORD);
        accounts.provision("insights.suggest.few", PASSWORD);
        accounts.provision("journal.owner", PASSWORD);
        accounts.provision("journal.other", PASSWORD);
    }

    @BeforeEach
    void resetClock() {
        // 2026-12-21 12:00 em America/Sao_Paulo (segunda-feira)
        clock.set(Instant.parse("2026-12-21T15:00:00Z"));
    }

    @Test
    void historicoRespeitaDatasEBordaDe366Dias() throws Exception {
        Browser owner = signedIn("quality.owner");
        Token token = owner.token();
        long daily = createGoal(owner, token, """
                {"name":"Leitura diária","targetAmount":1,"unit":"páginas","frequency":"DAILY","startDate":"2025-12-21"}
                """);
        var full = read(owner.get("/api/goals/" + daily + "/history?from=2025-12-21&to=2026-12-21"));
        assertThat(full.path("periods").size()).isEqualTo(366);
        assertThat(full.path("periods").get(365).path("periodStart").asString()).isEqualTo("2025-12-21");
        assertThat(owner.get("/api/goals/" + daily + "/history?from=2025-12-20&to=2026-12-21").statusCode())
                .isEqualTo(400);
        assertThat(owner.get("/api/goals/" + daily + "/history?periods=61").statusCode()).isEqualTo(400);

        long weekly = createGoal(owner, token, """
                {"name":"Leitura semanal","targetAmount":3,"unit":"páginas","frequency":"WEEKLY","startDate":"2026-12-14"}
                """);
        for (String date : new String[]{"2026-12-14", "2026-12-16", "2026-12-20"}) {
            assertThat(owner.send("POST", "/api/goals/" + weekly + "/entries",
                    """
                    {"entryDate":"%s","amount":1}
                    """.formatted(date), token, Browser.JSON).statusCode()).isEqualTo(201);
        }
        var partial = read(owner.get("/api/goals/" + weekly + "/history?from=2026-12-16&to=2026-12-19"));
        assertThat(partial.path("entries").size()).isEqualTo(1);
        assertThat(partial.path("periods").size()).isEqualTo(1);
        assertThat(partial.path("periods").get(0).path("periodStart").asString()).isEqualTo("2026-12-14");
        assertThat(partial.path("periods").get(0).path("achievedAmount").asInt()).isEqualTo(1);
    }

    @Test
    void horasComparamMinutosExatosMesmoQuandoExibicaoArredonda() throws Exception {
        Browser owner = signedIn("quality.owner");
        Token token = owner.token();
        long exact = createGoal(owner, token, """
                {"name":"Uma hora","targetAmount":1,"unit":"horas","frequency":"DAILY","startDate":"2026-12-21"}
                """);
        long above = createGoal(owner, token, """
                {"name":"Mais que uma hora","targetAmount":1.67,"unit":"horas","frequency":"DAILY","startDate":"2026-12-21"}
                """);
        for (int duration : new int[]{20, 20, 20, 40}) {
            String links = duration == 20 ? exact + "," + above : Long.toString(above);
            assertThat(owner.send("POST", "/api/exercises", """
                    {"exerciseType":"Treino fictício","exerciseDate":"2026-12-21","durationMinutes":%d,"linkedGoalIds":[%s]}
                    """.formatted(duration, links), token, Browser.JSON).statusCode()).isEqualTo(201);
        }
        assertThat(read(owner.get("/api/goals/" + exact)).path("currentPeriod").path("completed").asBoolean()).isTrue();
        var period = read(owner.get("/api/goals/" + above)).path("currentPeriod");
        assertThat(period.path("achievedAmount").asDouble()).isEqualTo(1.67);
        assertThat(period.path("completed").asBoolean()).isFalse();
        assertThatThrownBy(() -> database.update("""
                INSERT INTO goal_entry (goal_id, entry_date, amount, source, recorded_at, version)
                VALUES (?, ?, 1, 'EXERCISE', CURRENT_TIMESTAMP, 0)
                """, above, LocalDate.of(2026, 12, 21))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void vinculoAguardaEdicaoEmTransacaoPostgres() throws Exception {
        assumeTrue(database.execute((org.springframework.jdbc.core.ConnectionCallback<Boolean>)
                connection -> connection.getMetaData().getDatabaseProductName().equals("PostgreSQL")));
        Browser owner = signedIn("quality.owner");
        Token token = owner.token();
        long goal = createGoal(owner, token, """
                {"name":"Concorrência fictícia","targetAmount":1,"unit":"minutos","frequency":"DAILY","startDate":"2026-12-21"}
                """);
        try (var executor = Executors.newSingleThreadExecutor()) {
            var pending = new TransactionTemplate(transactions).execute(status -> {
                database.queryForObject("SELECT id FROM goal WHERE id = ? FOR UPDATE", Long.class, goal);
                var exercise = executor.submit(() -> owner.send("POST", "/api/exercises", """
                        {"exerciseType":"Vínculo concorrente fictício","exerciseDate":"2026-12-21",
                         "durationMinutes":10,"linkedGoalIds":[%d]}
                        """.formatted(goal), token, Browser.JSON));
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                boolean waiting = false;
                while (!exercise.isDone() && System.nanoTime() < deadline && !waiting) {
                    waiting = Boolean.TRUE.equals(database.queryForObject("""
                            SELECT EXISTS (SELECT 1 FROM pg_locks
                            WHERE NOT granted AND pg_backend_pid() = ANY(pg_blocking_pids(pid)))
                            """, Boolean.class));
                    if (!waiting) java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(25));
                }
                assertThat(waiting).isTrue();
                database.update("UPDATE goal SET unit = 'páginas' WHERE id = ?", goal);
                return exercise;
            });
            assertThat(pending.get(10, TimeUnit.SECONDS).statusCode()).isEqualTo(400);
        }
        assertThat(database.queryForObject("SELECT count(*) FROM goal_entry WHERE goal_id = ?", Long.class, goal))
                .isZero();
        assertThat(database.queryForObject("SELECT count(*) FROM exercise_entry WHERE exercise_type = ?",
                Long.class, "Vínculo concorrente fictício")).isZero();
    }

    @Test
    void crudDeMetasRegistrosManuaisUnidadeIncompativelEArquivamento() throws Exception {
        Browser owner = signedIn("track.alfa");
        var token = owner.token();

        var created = owner.send("POST", "/api/goals", """
                {
                  "name": "  Ler livros técnicos  ",
                  "description": "Leitura diária",
                  "category": "Estudos",
                  "targetAmount": 20,
                  "unit": "páginas",
                  "frequency": "DAILY",
                  "startDate": "2026-12-21"
                }
                """, token, Browser.JSON);
        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode goalNode = read(created);
        long goalId = goalNode.path("id").asLong();
        assertThat(goalNode.path("name").asString()).isEqualTo("Ler livros técnicos");
        assertThat(goalNode.path("currentPeriod").path("targetAmount").asDouble()).isEqualTo(20.0);
        assertThat(goalNode.path("currentPeriod").path("achievedAmount").asDouble()).isEqualTo(0.0);

        // Sem registros, permite trocar unidade livremente.
        var unitChanged = owner.send("PUT", "/api/goals/" + goalId, """
                {
                  "name": "Ler livros técnicos",
                  "description": "Leitura diária",
                  "category": "Estudos",
                  "targetAmount": 20,
                  "unit": "páginas",
                  "frequency": "DAILY",
                  "startDate": "2026-12-21"
                }
                """, token, Browser.JSON);
        assertThat(unitChanged.statusCode()).isEqualTo(200);

        // Registra progresso manual acima de 100% (12.5 + 12.5 = 25 / 20 = 125%).
        var entry1 = owner.send("POST", "/api/goals/" + goalId + "/entries", """
                {"entryDate":"2026-12-21","amount":12.5,"notes":"Manhã"}
                """, token, Browser.JSON);
        assertThat(entry1.statusCode()).isEqualTo(201);
        long entry1Id = read(entry1).path("id").asLong();

        var entry2 = owner.send("POST", "/api/goals/" + goalId + "/entries", """
                {"entryDate":"2026-12-21","amount":12.5,"notes":"Noite"}
                """, token, Browser.JSON);
        assertThat(entry2.statusCode()).isEqualTo(201);
        long entry2Id = read(entry2).path("id").asLong();

        JsonNode afterEntries = read(owner.get("/api/goals/" + goalId));
        assertThat(afterEntries.path("currentPeriod").path("achievedAmount").asDouble()).isEqualTo(25.0);
        assertThat(afterEntries.path("currentPeriod").path("percentage").asDouble()).isEqualTo(125.0);
        assertThat(afterEntries.path("currentPeriod").path("completed").asBoolean()).isTrue();

        // Com registros existentes, bloqueia mudança de unidade incompatível (páginas -> horas),
        // mas aceita variante equivalente (páginas -> página).
        assertThat(owner.send("PUT", "/api/goals/" + goalId, """
                {
                  "name": "Ler livros técnicos",
                  "targetAmount": 20,
                  "unit": "horas",
                  "frequency": "DAILY",
                  "startDate": "2026-12-21"
                }
                """, token, Browser.JSON).statusCode()).isEqualTo(409);

        assertThat(owner.send("PUT", "/api/goals/" + goalId, """
                {
                  "name": "Ler livros técnicos",
                  "targetAmount": 20,
                  "unit": "página",
                  "frequency": "DAILY",
                  "startDate": "2026-12-21"
                }
                """, token, Browser.JSON).statusCode()).isEqualTo(200);

        // Bloqueia mudança de frequência quando já há registros.
        assertThat(owner.send("PUT", "/api/goals/" + goalId, """
                {
                  "name": "Ler livros técnicos",
                  "targetAmount": 20,
                  "unit": "página",
                  "frequency": "WEEKLY",
                  "startDate": "2026-12-21"
                }
                """, token, Browser.JSON).statusCode()).isEqualTo(409);

        // Correção e exclusão de registro manual.
        var fixed = owner.send("PUT", "/api/goals/" + goalId + "/entries/" + entry1Id, """
                {"entryDate":"2026-12-21","amount":15,"notes":"Revisado"}
                """, token, Browser.JSON);
        assertThat(fixed.statusCode()).isEqualTo(200);
        assertThat(owner.send("DELETE", "/api/goals/" + goalId + "/entries/" + entry2Id, "", token, Browser.JSON)
                .statusCode()).isEqualTo(204);

        JsonNode afterFix = read(owner.get("/api/goals/" + goalId));
        assertThat(afterFix.path("currentPeriod").path("achievedAmount").asDouble()).isEqualTo(15.0);
        assertThat(afterFix.path("currentPeriod").path("percentage").asDouble()).isEqualTo(75.0);

        // Arquivamento preserva registros, bloqueia edição/novos lançamentos, mas permite corrigir registro anterior válido.
        var archived = owner.send("POST", "/api/goals/" + goalId + "/archive", "", token, Browser.JSON);
        assertThat(archived.statusCode()).isEqualTo(200);
        assertThat(read(archived).path("status").asString()).isEqualTo("ARCHIVED");
        assertThat(owner.send("POST", "/api/goals/" + goalId + "/entries", """
                {"entryDate":"2026-12-21","amount":5}
                """, token, Browser.JSON).statusCode()).isEqualTo(409);
        assertThat(owner.send("PUT", "/api/goals/" + goalId, """
                {"name":"Alterada","targetAmount":20,"unit":"página","frequency":"DAILY","startDate":"2026-12-21"}
                """, token, Browser.JSON).statusCode()).isEqualTo(409);
        assertThat(owner.send("PUT", "/api/goals/" + goalId + "/entries/" + entry1Id, """
                {"entryDate":"2026-12-21","amount":18,"notes":"Correção pós-arquivamento"}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);

        JsonNode history = read(owner.get("/api/goals/" + goalId + "/history"));
        assertThat(history.path("periods")).hasSize(1);
        assertThat(history.path("periods").get(0).path("achievedAmount").asDouble()).isEqualTo(18.0);
        assertThat(history.path("entries")).hasSize(1);
    }

    @Test
    void mudancaDeQuantidadeAlvoValeNoProximoPeriodoEPreservaHistoricoDiarioSemanalEMensal() throws Exception {
        Browser owner = signedIn("track.alfa");
        var token = owner.token();

        // Segunda-feira 2026-12-21 (fuso America/Sao_Paulo).
        long weeklyId = createGoal(owner, token, """
                {
                  "name": "Estudar Java",
                  "targetAmount": 10,
                  "unit": "horas",
                  "frequency": "WEEKLY",
                  "startDate": "2026-12-21"
                }
                """);
        long monthlyId = createGoal(owner, token, """
                {
                  "name": "Candidaturas",
                  "targetAmount": 30,
                  "unit": "candidaturas",
                  "frequency": "MONTHLY",
                  "startDate": "2026-12-10"
                }
                """);

        // Primeira configuração vale imediatamente no período inicial.
        assertThat(owner.send("POST", "/api/goals/" + weeklyId + "/entries", """
                {"entryDate":"2026-12-21","amount":5}
                """, token, Browser.JSON).statusCode()).isEqualTo(201);
        assertThat(owner.send("POST", "/api/goals/" + monthlyId + "/entries", """
                {"entryDate":"2026-12-21","amount":15}
                """, token, Browser.JSON).statusCode()).isEqualTo(201);

        // Altera alvo da meta semanal para 15h e da mensal para 40 candidaturas ainda em 21/12.
        var editedWeekly = owner.send("PUT", "/api/goals/" + weeklyId, """
                {
                  "name": "Estudar Java",
                  "targetAmount": 15,
                  "unit": "horas",
                  "frequency": "WEEKLY",
                  "startDate": "2026-12-21"
                }
                """, token, Browser.JSON);
        assertThat(editedWeekly.statusCode()).isEqualTo(200);
        JsonNode weeklyNow = read(editedWeekly);
        // Semana atual (21/12..27/12) continua com alvo 10h (50%), próxima semana (28/12) agendada para 15h.
        assertThat(weeklyNow.path("currentPeriod").path("periodStart").asString()).isEqualTo("2026-12-21");
        assertThat(weeklyNow.path("currentPeriod").path("periodEnd").asString()).isEqualTo("2026-12-27");
        assertThat(weeklyNow.path("currentPeriod").path("targetAmount").asDouble()).isEqualTo(10.0);
        assertThat(weeklyNow.path("currentPeriod").path("percentage").asDouble()).isEqualTo(50.0);
        assertThat(weeklyNow.path("nextTargetAmount").asDouble()).isEqualTo(15.0);
        assertThat(weeklyNow.path("nextTargetEffectiveFrom").asString()).isEqualTo("2026-12-28");

        var editedMonthly = owner.send("PUT", "/api/goals/" + monthlyId, """
                {
                  "name": "Candidaturas",
                  "targetAmount": 40,
                  "unit": "candidaturas",
                  "frequency": "MONTHLY",
                  "startDate": "2026-12-10"
                }
                """, token, Browser.JSON);
        assertThat(editedMonthly.statusCode()).isEqualTo(200);
        JsonNode monthlyNow = read(editedMonthly);
        assertThat(monthlyNow.path("currentPeriod").path("targetAmount").asDouble()).isEqualTo(30.0);
        assertThat(monthlyNow.path("nextTargetAmount").asDouble()).isEqualTo(40.0);
        assertThat(monthlyNow.path("nextTargetEffectiveFrom").asString()).isEqualTo("2027-01-01");

        // Avança para segunda-feira 2026-12-28 (semana seguinte, mas ainda dezembro).
        clock.set(Instant.parse("2026-12-28T15:00:00Z"));
        assertThat(owner.send("POST", "/api/goals/" + weeklyId + "/entries", """
                {"entryDate":"2026-12-28","amount":7.5}
                """, token, Browser.JSON).statusCode()).isEqualTo(201);

        JsonNode weeklyHistory = read(owner.get("/api/goals/" + weeklyId + "/history"));
        assertThat(weeklyHistory.path("periods")).hasSize(2);
        // Período mais recente (28/12..03/01): alvo 15h, realizado 7.5h = 50%
        assertThat(weeklyHistory.path("periods").get(0).path("periodStart").asString()).isEqualTo("2026-12-28");
        assertThat(weeklyHistory.path("periods").get(0).path("targetAmount").asDouble()).isEqualTo(15.0);
        assertThat(weeklyHistory.path("periods").get(0).path("percentage").asDouble()).isEqualTo(50.0);
        // Período anterior (21/12..27/12): preservado com alvo 10h, realizado 5h = 50%
        assertThat(weeklyHistory.path("periods").get(1).path("periodStart").asString()).isEqualTo("2026-12-21");
        assertThat(weeklyHistory.path("periods").get(1).path("targetAmount").asDouble()).isEqualTo(10.0);
        assertThat(weeklyHistory.path("periods").get(1).path("percentage").asDouble()).isEqualTo(50.0);

        // Avança para 2027-01-02 (janeiro): meta mensal passa a 40 mantendo dezembro em 30.
        clock.set(Instant.parse("2027-01-02T15:00:00Z"));
        JsonNode monthlyHistory = read(owner.get("/api/goals/" + monthlyId + "/history"));
        assertThat(monthlyHistory.path("periods")).hasSize(2);
        assertThat(monthlyHistory.path("periods").get(0).path("periodStart").asString()).isEqualTo("2027-01-01");
        assertThat(monthlyHistory.path("periods").get(0).path("targetAmount").asDouble()).isEqualTo(40.0);
        assertThat(monthlyHistory.path("periods").get(1).path("periodStart").asString()).isEqualTo("2026-12-01");
        assertThat(monthlyHistory.path("periods").get(1).path("targetAmount").asDouble()).isEqualTo(30.0);
        assertThat(monthlyHistory.path("periods").get(1).path("achievedAmount").asDouble()).isEqualTo(15.0);
    }

    @Test
    void hidratacaoSemMetaAutomaticaVigenciaNoProximoDiaContagemIndependenteECorrecao() throws Exception {
        Browser owner = signedIn("track.beta");
        var token = owner.token();

        // Inicialmente não há meta automática definida.
        JsonNode initial = read(owner.get("/api/hydration"));
        assertThat(initial.path("targetMl").isNull()).isTrue();
        assertThat(initial.path("percentage").isNull()).isTrue();
        assertThat(initial.path("consumedMl").asInt()).isEqualTo(0);

        // Primeira configuração (2000 ml) vale imediatamente em 21/12.
        var firstGoal = owner.send("PUT", "/api/hydration/goal", "{\"targetMl\":2000}", token, Browser.JSON);
        assertThat(firstGoal.statusCode()).isEqualTo(200);
        assertThat(read(firstGoal).path("targetMl").asInt()).isEqualTo(2000);
        assertThat(read(firstGoal).path("scheduledTargetMl").isNull()).isTrue();

        // Registra consumos (100, 200, 250, 500 e personalizado 1200 -> 2250 ml = 112.5%).
        for (int ml : new int[]{100, 200, 250, 500}) {
            assertThat(owner.send("POST", "/api/hydration/entries",
                    "{\"date\":\"2026-12-21\",\"amountMl\":" + ml + "}", token, Browser.JSON).statusCode())
                    .isEqualTo(201);
        }
        var custom = owner.send("POST", "/api/hydration/entries",
                "{\"date\":\"2026-12-21\",\"amountMl\":1200}", token, Browser.JSON);
        assertThat(custom.statusCode()).isEqualTo(201);
        long customId = read(custom).path("id").asLong();

        JsonNode day21 = read(owner.get("/api/hydration?date=2026-12-21"));
        assertThat(day21.path("consumedMl").asInt()).isEqualTo(2250);
        assertThat(day21.path("percentage").asDouble()).isEqualTo(112.5);

        // Alteração da meta para 2500 ml em 21/12 vale somente a partir de 22/12.
        var changedGoal = owner.send("PUT", "/api/hydration/goal", "{\"targetMl\":2500}", token, Browser.JSON);
        assertThat(changedGoal.statusCode()).isEqualTo(200);
        JsonNode changedBody = read(changedGoal);
        assertThat(changedBody.path("targetMl").asInt()).isEqualTo(2000);
        assertThat(changedBody.path("scheduledTargetMl").asInt()).isEqualTo(2500);
        assertThat(changedBody.path("scheduledEffectiveFrom").asString()).isEqualTo("2026-12-22");

        // Edição e exclusão de registro.
        assertThat(owner.send("PUT", "/api/hydration/entries/" + customId,
                "{\"date\":\"2026-12-21\",\"amountMl\":950}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(read(owner.get("/api/hydration?date=2026-12-21")).path("consumedMl").asInt()).isEqualTo(2000);
        assertThat(owner.send("DELETE", "/api/hydration/entries/" + customId, "", token, Browser.JSON).statusCode())
                .isEqualTo(204);
        assertThat(read(owner.get("/api/hydration?date=2026-12-21")).path("consumedMl").asInt()).isEqualTo(1050);

        // Avança para terça 2026-12-22 (fuso America/Sao_Paulo): contagem independente (0 ml) e nova meta (2500 ml).
        clock.set(Instant.parse("2026-12-22T03:10:00Z"));
        JsonNode day22 = read(owner.get("/api/hydration"));
        assertThat(day22.path("date").asString()).isEqualTo("2026-12-22");
        assertThat(day22.path("consumedMl").asInt()).isEqualTo(0);
        assertThat(day22.path("targetMl").asInt()).isEqualTo(2500);

        assertThat(owner.send("POST", "/api/hydration/entries",
                "{\"date\":\"2026-12-22\",\"amountMl\":500}", token, Browser.JSON).statusCode()).isEqualTo(201);

        // Histórico independente: 22/12 tem meta 2500 (500 ml = 20%); 21/12 preserva meta 2000 (1050 ml = 52.5%).
        JsonNode history = read(owner.get("/api/hydration/history?from=2026-12-21&to=2026-12-22"));
        assertThat(history).hasSize(2);
        assertThat(history.get(0).path("date").asString()).isEqualTo("2026-12-22");
        assertThat(history.get(0).path("targetMl").asInt()).isEqualTo(2500);
        assertThat(history.get(0).path("consumedMl").asInt()).isEqualTo(500);
        assertThat(history.get(0).path("percentage").asDouble()).isEqualTo(20.0);

        assertThat(history.get(1).path("date").asString()).isEqualTo("2026-12-21");
        assertThat(history.get(1).path("targetMl").asInt()).isEqualTo(2000);
        assertThat(history.get(1).path("consumedMl").asInt()).isEqualTo(1050);
        assertThat(history.get(1).path("percentage").asDouble()).isEqualTo(52.5);
    }

    @Test
    void exerciciosSincronizamMetasCompativeisSemDuplicidadeEAtualizamNaEdicaoEExclusao() throws Exception {
        Browser owner = signedIn("track.alfa");
        var token = owner.token();

        long minutesGoalId = createGoal(owner, token, """
                {"name":"Cardio semanal","targetAmount":150,"unit":"minutos","frequency":"WEEKLY","startDate":"2026-12-21"}
                """);
        long hoursGoalId = createGoal(owner, token, """
                {"name":"Horas ativas","targetAmount":2,"unit":"horas","frequency":"WEEKLY","startDate":"2026-12-21"}
                """);
        long sessionsGoalId = createGoal(owner, token, """
                {"name":"Treinos na semana","targetAmount":4,"unit":"sessões","frequency":"WEEKLY","startDate":"2026-12-21"}
                """);
        long pagesGoalId = createGoal(owner, token, """
                {"name":"Páginas lidas","targetAmount":100,"unit":"páginas","frequency":"WEEKLY","startDate":"2026-12-21"}
                """);

        // Rejeita vínculo com meta incompatível (páginas).
        assertThat(owner.send("POST", "/api/exercises", """
                {
                  "exerciseType": "Corrida",
                  "category": "Cardio",
                  "exerciseDate": "2026-12-21",
                  "durationMinutes": 45,
                  "linkedGoalIds": [%d]
                }
                """.formatted(pagesGoalId), token, Browser.JSON).statusCode()).isEqualTo(400);

        // Envia IDs duplicados na lista de vínculo: deve deduplicar e contabilizar uma única vez!
        var created = owner.send("POST", "/api/exercises", """
                {
                  "exerciseType": "Corrida no parque",
                  "category": "Cardio",
                  "exerciseDate": "2026-12-21",
                  "durationMinutes": 45,
                  "notes": "Ritmo leve",
                  "linkedGoalIds": [%d, %d, %d, %d]
                }
                """.formatted(minutesGoalId, minutesGoalId, hoursGoalId, sessionsGoalId), token, Browser.JSON);
        assertThat(created.statusCode()).isEqualTo(201);
        long exerciseId = read(created).path("id").asLong();
        assertThat(read(created).path("linkedGoals")).hasSize(3);

        // Verifica progresso automático nas três metas: 45 min, 0.75 h e 1 sessão.
        assertThat(read(owner.get("/api/goals/" + minutesGoalId)).path("currentPeriod").path("achievedAmount").asDouble())
                .isEqualTo(45.0);
        assertThat(read(owner.get("/api/goals/" + hoursGoalId)).path("currentPeriod").path("achievedAmount").asDouble())
                .isEqualTo(0.75);
        assertThat(read(owner.get("/api/goals/" + sessionsGoalId)).path("currentPeriod").path("achievedAmount").asDouble())
                .isEqualTo(1.0);

        // Restrição única no banco impede qualquer tentativa de inserção duplicada de (goal_id, exercise_id).
        assertThatThrownBy(() -> database.update(
                "INSERT INTO goal_entry (goal_id, entry_date, amount, source, exercise_id, recorded_at, version) "
                        + "VALUES (?, ?, 45, 'EXERCISE', ?, CURRENT_TIMESTAMP, 0)",
                minutesGoalId, LocalDate.of(2026, 12, 21), exerciseId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Registro originado por exercício não pode ser editado ou excluído diretamente pelo endpoint de metas.
        long linkedEntryId = read(owner.get("/api/goals/" + minutesGoalId + "/history"))
                .path("entries").get(0).path("id").asLong();
        assertThat(owner.send("PUT", "/api/goals/" + minutesGoalId + "/entries/" + linkedEntryId, """
                {"entryDate":"2026-12-21","amount":99}
                """, token, Browser.JSON).statusCode()).isEqualTo(409);
        assertThat(owner.send("DELETE", "/api/goals/" + minutesGoalId + "/entries/" + linkedEntryId, "", token, Browser.JSON)
                .statusCode()).isEqualTo(409);

        // Edita o exercício para 90 min e desvincula a meta de sessões: atualiza minutos (90), horas (1.5) e zera sessões!
        var updated = owner.send("PUT", "/api/exercises/" + exerciseId, """
                {
                  "exerciseType": "Corrida longa",
                  "category": "Cardio",
                  "exerciseDate": "2026-12-21",
                  "durationMinutes": 90,
                  "linkedGoalIds": [%d, %d]
                }
                """.formatted(minutesGoalId, hoursGoalId), token, Browser.JSON);
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(read(owner.get("/api/goals/" + minutesGoalId)).path("currentPeriod").path("achievedAmount").asDouble())
                .isEqualTo(90.0);
        assertThat(read(owner.get("/api/goals/" + hoursGoalId)).path("currentPeriod").path("achievedAmount").asDouble())
                .isEqualTo(1.5);
        assertThat(read(owner.get("/api/goals/" + sessionsGoalId)).path("currentPeriod").path("achievedAmount").asDouble())
                .isEqualTo(0.0);

        // Exclui o exercício: remove automaticamente o progresso vinculado das metas restantes.
        assertThat(owner.send("DELETE", "/api/exercises/" + exerciseId, "", token, Browser.JSON).statusCode())
                .isEqualTo(204);
        assertThat(read(owner.get("/api/goals/" + minutesGoalId)).path("currentPeriod").path("achievedAmount").asDouble())
                .isEqualTo(0.0);
        assertThat(read(owner.get("/api/goals/" + hoursGoalId)).path("currentPeriod").path("achievedAmount").asDouble())
                .isEqualTo(0.0);
    }

    @Test
    void rejeitaDatasFuturasEntradasInvalidasEGaranteIsolamentoEntreContas() throws Exception {
        Browser guest = new Browser();
        assertThat(guest.get("/api/goals").statusCode()).isEqualTo(401);
        assertThat(guest.get("/api/hydration").statusCode()).isEqualTo(401);
        assertThat(guest.get("/api/exercises").statusCode()).isEqualTo(401);

        Browser alfa = signedIn("track.alfa");
        Browser beta = signedIn("track.beta");
        var alfaToken = alfa.token();
        var betaToken = beta.token();

        // Sem CSRF -> 403.
        assertThat(alfa.send("POST", "/api/hydration/entries",
                "{\"date\":\"2026-12-21\",\"amountMl\":250}", null, Browser.JSON).statusCode()).isEqualTo(403);

        // Cria registros na conta alfa.
        long alfaGoalId = createGoal(alfa, alfaToken, """
                {"name":"Meta privada alfa","targetAmount":60,"unit":"minutos","frequency":"DAILY","startDate":"2026-12-21"}
                """);
        long alfaGoalEntryId = read(alfa.send("POST", "/api/goals/" + alfaGoalId + "/entries", """
                {"entryDate":"2026-12-21","amount":20}
                """, alfaToken, Browser.JSON)).path("id").asLong();
        long alfaWaterId = read(alfa.send("POST", "/api/hydration/entries", """
                {"date":"2026-12-21","amountMl":300}
                """, alfaToken, Browser.JSON)).path("id").asLong();
        long alfaExerciseId = read(alfa.send("POST", "/api/exercises", """
                {"exerciseType":"Ciclismo","exerciseDate":"2026-12-21","durationMinutes":30,"linkedGoalIds":[%d]}
                """.formatted(alfaGoalId), alfaToken, Browser.JSON)).path("id").asLong();

        // Conta beta não enxerga, edita, exclui nem vincula nada da conta alfa (404).
        assertThat(beta.get("/api/goals/" + alfaGoalId).statusCode()).isEqualTo(404);
        assertThat(beta.get("/api/goals/" + alfaGoalId + "/history").statusCode()).isEqualTo(404);
        assertThat(beta.send("POST", "/api/goals/" + alfaGoalId + "/entries",
                "{\"entryDate\":\"2026-12-21\",\"amount\":5}", betaToken, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(beta.send("PUT", "/api/goals/" + alfaGoalId + "/entries/" + alfaGoalEntryId,
                "{\"entryDate\":\"2026-12-21\",\"amount\":5}", betaToken, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(beta.send("DELETE", "/api/goals/" + alfaGoalId + "/entries/" + alfaGoalEntryId,
                "", betaToken, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(beta.send("PUT", "/api/hydration/entries/" + alfaWaterId,
                "{\"date\":\"2026-12-21\",\"amountMl\":100}", betaToken, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(beta.send("DELETE", "/api/hydration/entries/" + alfaWaterId,
                "", betaToken, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(beta.get("/api/exercises/" + alfaExerciseId).statusCode()).isEqualTo(404);
        assertThat(beta.send("DELETE", "/api/exercises/" + alfaExerciseId,
                "", betaToken, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(beta.send("POST", "/api/exercises", """
                {"exerciseType":"Invasão","exerciseDate":"2026-12-21","durationMinutes":20,"linkedGoalIds":[%d]}
                """.formatted(alfaGoalId), betaToken, Browser.JSON).statusCode()).isEqualTo(404);

        // Datas futuras rejeitadas (400) em todos os módulos.
        assertThat(alfa.send("POST", "/api/goals/" + alfaGoalId + "/entries",
                "{\"entryDate\":\"2026-12-22\",\"amount\":10}", alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("POST", "/api/hydration/entries",
                "{\"date\":\"2026-12-22\",\"amountMl\":250}", alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("POST", "/api/exercises",
                "{\"exerciseType\":\"Corrida\",\"exerciseDate\":\"2026-12-22\",\"durationMinutes\":30}",
                alfaToken, Browser.JSON).statusCode()).isEqualTo(400);

        // Valores inválidos (negativos, zero, fracionários em inteiros, NUL, campos desconhecidos) retornam 400.
        assertThat(alfa.send("POST", "/api/goals",
                "{\"name\":\"Meta\",\"targetAmount\":0,\"unit\":\"horas\",\"frequency\":\"DAILY\",\"startDate\":\"2026-12-21\"}",
                alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("POST", "/api/goals",
                "{\"name\":\"Meta\\u0000\",\"targetAmount\":5,\"unit\":\"horas\",\"frequency\":\"DAILY\",\"startDate\":\"2026-12-21\"}",
                alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("POST", "/api/goals/" + alfaGoalId + "/entries",
                "{\"entryDate\":\"2026-12-21\",\"amount\":-5}", alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("PUT", "/api/hydration/goal",
                "{\"targetMl\":0}", alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("PUT", "/api/hydration/goal",
                "{\"targetMl\":2000.5}", alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("POST", "/api/hydration/entries",
                "{\"date\":\"2026-12-21\",\"amountMl\":-100}", alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("POST", "/api/hydration/entries",
                "{\"date\":\"2026-12-21\",\"amountMl\":150.5}", alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("POST", "/api/exercises",
                "{\"exerciseType\":\"Corrida\",\"exerciseDate\":\"2026-12-21\",\"durationMinutes\":0}",
                alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("POST", "/api/exercises",
                "{\"exerciseType\":\"Corrida\",\"exerciseDate\":\"2026-12-21\",\"durationMinutes\":30.5}",
                alfaToken, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(alfa.send("POST", "/api/exercises",
                "{\"exerciseType\":\"Corrida\",\"exerciseDate\":\"2026-12-21\",\"durationMinutes\":30,\"ownerId\":99}",
                alfaToken, Browser.JSON).statusCode()).isEqualTo(400);

        clock.set(Instant.parse("2026-12-22T15:00:00Z"));
        String insight = "/api/activity-insights/GOAL/" + alfaGoalId;
        String note = insight + "/notes/2026-12-21";
        assertThat(alfa.send("PUT", note, "{\"reason\":\"SEM_TEMPO\"}", alfaToken, Browser.JSON)
                .statusCode()).isEqualTo(200);
        assertThat(guest.get(insight).statusCode()).isEqualTo(401);
        assertThat(beta.get(insight).statusCode()).isEqualTo(404);
        assertThat(beta.send("PUT", note, "{\"reason\":\"OUTRO\"}", betaToken, Browser.JSON)
                .statusCode()).isEqualTo(404);
        assertThat(beta.send("DELETE", note, "", betaToken, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(read(alfa.get(insight)).path("notes")).hasSize(1);
    }

    private long createGoal(Browser browser, Token token, String payload) throws Exception {
        var response = browser.send("POST", "/api/goals", payload, token, Browser.JSON);
        assertThat(response.statusCode()).isEqualTo(201);
        return read(response).path("id").asLong();
    }

    @Test
    void progressoConsolidaRegistrosPorContaDataEVigencia() throws Exception {
        Browser owner = signedIn("progress.owner");
        var token = owner.token();
        var habit = owner.send("POST", "/api/habits", """
                {"name":"Leitura","frequency":"WEEKLY","weekdays":[1,3],"startDate":"2026-12-21"}
                """, token, Browser.JSON);
        assertThat(habit.statusCode()).isEqualTo(201);
        long habitId = read(habit).path("id").asLong();
        String occurrence = "/api/habits/" + habitId + "/occurrences/2026-12-21";
        for (int attempt = 0; attempt < 2; attempt++) {
            assertThat(owner.send("PATCH", occurrence, "{\"completed\":true}", token, Browser.JSON)
                    .statusCode()).isEqualTo(200);
        }
        assertThat(read(owner.get("/api/routine/upcoming")).get(0).path("date").asString())
                .isEqualTo("2026-12-23");
        assertThat(owner.send("POST", "/api/habits", """
                {"name":"Pausa","frequency":"DAILY","startDate":"2026-12-21","scheduledTime":"20:00"}
                """, token, Browser.JSON).statusCode()).isEqualTo(201);
        assertThat(read(owner.get("/api/progress")).path("days").get(6).path("habits").path("scheduled").asInt())
                .isEqualTo(1); // A ocorrência das 20h ainda está no futuro em São Paulo.

        assertThat(owner.send("PUT", "/api/hydration/goal", "{\"targetMl\":1000}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        assertThat(owner.send("PUT", "/api/hydration/goal", "{\"targetMl\":2000}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        assertThat(owner.send("POST", "/api/hydration/entries", """
                {"date":"2026-12-21","amountMl":1250}
                """, token, Browser.JSON).statusCode()).isEqualTo(201);
        var goal = owner.send("POST", "/api/goals", """
                {"name":"Movimento","unit":"minutos","targetAmount":30,"frequency":"WEEKLY","startDate":"2026-12-21"}
                """, token, Browser.JSON);
        assertThat(goal.statusCode()).isEqualTo(201);
        long goalId = read(goal).path("id").asLong();
        assertThat(owner.send("POST", "/api/exercises", """
                {"exerciseType":"Caminhada","exerciseDate":"2026-12-21","durationMinutes":20,"linkedGoalIds":[%d,%d]}
                """.formatted(goalId, goalId), token, Browser.JSON).statusCode()).isEqualTo(201);

        // Em UTC já é dia 23, mas o filtro padrão termina em 22/12 em São Paulo.
        clock.set(Instant.parse("2026-12-23T01:30:00Z"));
        assertThat(owner.send("POST", "/api/exercises", """
                {"exerciseType":"Corrida","exerciseDate":"2026-12-22","durationMinutes":15,"linkedGoalIds":[%d]}
                """.formatted(goalId), token, Browser.JSON).statusCode()).isEqualTo(201);

        var response = owner.get("/api/progress?from=2026-12-20&to=2026-12-22");
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode progress = read(response);
        JsonNode days = progress.path("days");
        assertThat(days).hasSize(3);
        assertThat(days.get(0).path("habits").path("scheduled").asInt()).isZero();
        assertThat(days.get(0).path("water").path("targetMl").isNull()).isTrue();
        assertThat(days.get(1).path("habits").path("scheduled").asInt()).isEqualTo(2);
        assertThat(days.get(1).path("habits").path("completed").asInt()).isEqualTo(1);
        assertThat(days.get(1).path("habits").path("completedAsScheduled").asInt()).isEqualTo(1);
        assertThat(days.get(1).path("water").path("targetMl").asInt()).isEqualTo(1000);
        assertThat(days.get(1).path("water").path("percentage").asDouble()).isEqualTo(125.0);
        assertThat(days.get(1).path("exercise").path("sessions").asInt()).isEqualTo(1);
        assertThat(days.get(1).path("exercise").path("minutes").asInt()).isEqualTo(20);
        assertThat(days.get(2).path("habits").path("scheduled").asInt()).isEqualTo(1);
        assertThat(days.get(2).path("water").path("targetMl").asInt()).isEqualTo(2000);
        JsonNode period = progress.path("goals").get(0).path("periods").get(0);
        assertThat(period.path("entryCount").asInt()).isEqualTo(2);
        assertThat(period.path("achievedAmount").asInt()).isEqualTo(35);
        assertThat(period.path("completed").asBoolean()).isTrue();

        JsonNode throughMonday = read(owner.get("/api/progress?from=2026-12-21&to=2026-12-21"));
        assertThat(throughMonday.path("goals").get(0).path("periods").get(0).path("achievedAmount").asInt())
                .isEqualTo(20);
        assertThat(read(owner.get("/api/progress")).path("to").asString()).isEqualTo("2026-12-22");

        Browser other = signedIn("progress.empty");
        JsonNode empty = read(other.get("/api/progress?from=2026-12-20&to=2026-12-22"));
        assertThat(empty.path("goals")).isEmpty();
        for (JsonNode day : empty.path("days")) {
            assertThat(day.path("habits").path("scheduled").asInt()).isZero();
            assertThat(day.path("water").path("targetMl").isNull()).isTrue();
            assertThat(day.path("water").path("entryCount").asInt()).isZero();
            assertThat(day.path("exercise").path("sessions").asInt()).isZero();
        }
        assertThat(read(other.get("/api/routine/upcoming"))).isEmpty();
    }

    @Test
    void insightsConsolidaResultadosConhecidosESeparaContas() throws Exception {
        assertThat(new Browser().get("/api/insights").statusCode()).isEqualTo(401);
        Browser owner = signedIn("insights.owner");
        Token token = owner.token();

        var habit = owner.send("POST", "/api/habits", """
                {"name":"Leitura fictícia","frequency":"DAILY","startDate":"2026-12-19"}
                """, token, Browser.JSON);
        assertThat(habit.statusCode()).isEqualTo(201);
        String occurrences = "/api/habits/" + read(habit).path("id").asLong() + "/occurrences/";
        assertThat(owner.send("PATCH", occurrences + "2026-12-19", "{\"completed\":true}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", occurrences + "2026-12-20", "{\"completed\":true}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);

        String early = insightsTask(owner, token, "Antecipada fictícia", "2026-12-23", "15:00");
        assertThat(owner.send("PATCH", early + "/completion?confirmedScheduledDate=2026-12-23",
                "{\"completed\":true}", token, Browser.JSON).statusCode()).isEqualTo(200);
        String missed = insightsTask(owner, token, "Não realizada fictícia", "2026-12-19", "10:00");
        String future = insightsTask(owner, token, "Futura fictícia", "2026-12-22", "10:00");
        String laterToday = insightsTask(owner, token, "Mais tarde fictícia", "2026-12-21", "20:00");
        for (String task : new String[]{missed, future, laterToday}) {
            assertThat(owner.send("PATCH", task + "/state", "{\"state\":\"MISSED\"}", token, Browser.JSON)
                    .statusCode()).isEqualTo(200);
        }
        String cancelled = insightsTask(owner, token, "Cancelada fictícia", "2026-12-20", "10:00");
        assertThat(owner.send("PATCH", cancelled + "/state", "{\"state\":\"CANCELLED\"}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        String legacy = insightsTask(owner, token, "Legada fictícia", "2026-12-18", "10:00");
        assertThat(owner.send("PATCH", legacy + "/completion", "{\"completed\":true}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        database.update("update task set completed_at = null where id = ?",
                Long.parseLong(legacy.substring(legacy.lastIndexOf('/') + 1)));

        String older = insightsTask(owner, token, "Antiga fictícia", "2026-11-01", "10:00");
        assertThat(owner.send("PATCH", older + "/state", "{\"state\":\"MISSED\"}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);

        assertThat(owner.get("/api/insights?days=42").statusCode()).isEqualTo(400);
        JsonNode week = read(owner.get("/api/insights?days=7"));
        assertThat(week.path("from").asString()).isEqualTo("2026-12-15");
        assertThat(week.path("completionRate").asDouble()).isEqualTo(60.0);
        assertThat(week.path("outcomes")).hasSize(5);
        assertThat(week.path("early")).hasSize(1);
        assertThat(week.path("early").get(0).path("date").asString()).isEqualTo("2026-12-21");
        assertThat(week.path("bestStreak").path("days").asInt()).isEqualTo(3);
        assertThat(week.path("bestStreak").path("activities")).hasSize(3);
        assertThat(read(owner.get("/api/insights?days=30")).path("outcomes")).hasSize(5);
        assertThat(read(owner.get("/api/insights?days=90")).path("outcomes")).hasSize(6);

        Browser other = signedIn("insights.empty");
        JsonNode empty = read(other.get("/api/insights?days=90"));
        assertThat(empty.path("completionRate").isNull()).isTrue();
        assertThat(empty.path("outcomes")).isEmpty();
        assertThat(empty.path("early")).isEmpty();
        assertThat(empty.path("bestStreak").path("activities")).isEmpty();

        assertThat(owner.send("PATCH", early + "/completion", "{\"completed\":false}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        JsonNode reopened = read(owner.get("/api/insights"));
        assertThat(reopened.path("early")).isEmpty();
        assertThat(reopened.path("bestStreak").path("days").asInt()).isEqualTo(2);
    }

    @Test
    void insightsAnalisaMotivosDificuldadesEDiasDaSemana() throws Exception {
        Browser owner = signedIn("insights.analysis");
        Token token = owner.token();
        var habit = owner.send("POST", "/api/habits", """
                {"name":"Alongar fictício","frequency":"DAILY","startDate":"2026-12-19"}
                """, token, Browser.JSON);
        String occurrences = "/api/habits/" + read(habit).path("id").asLong() + "/occurrences/";
        assertThat(owner.send("PATCH", occurrences + "2026-12-19/state",
                "{\"state\":\"MISSED\",\"reason\":\"SEM_TEMPO\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", occurrences + "2026-12-20/state",
                "{\"state\":\"MISSED\"}", token, Browser.JSON).statusCode()).isEqualTo(200);

        String[][] tasks = {{"Tarefa A", "2026-12-19", "MISSED", "CANSACO"}, {"Tarefa B", "2026-12-20", "MISSED", "SEM_TEMPO"},
                {"Tarefa C", "2026-12-18", "DONE", null}, {"Tarefa D", "2026-12-17", "DONE", null},
                {"Futura", "2026-12-22", "MISSED", "OUTRO"}, {"Cancelada", "2026-12-20", "CANCELLED", null}};
        for (String[] task : tasks) {
            String path = insightsTask(owner, token, task[0], task[1], "10:00");
            String reason = task[3] == null ? "" : ",\"reason\":\"" + task[3] + "\"";
            assertThat(owner.send("PATCH", path + "/state", "{\"state\":\"" + task[2] + "\"" + reason + "}",
                    token, Browser.JSON).statusCode()).isEqualTo(200);
        }

        JsonNode week = read(owner.get("/api/insights?days=7"));
        assertThat(week.path("outcomes")).hasSize(6);
        JsonNode reasons = week.path("reasons");
        assertThat(reasons).hasSize(2);
        assertThat(reasons.get(0).path("reason").asString()).isEqualTo("SEM_TEMPO");
        assertThat(reasons.get(0).path("count").asInt()).isEqualTo(2);
        assertThat(reasons.get(0).path("activities")).hasSize(2);
        assertThat(reasons.get(1).path("reason").asString()).isEqualTo("CANSACO");
        assertThat(week.path("withoutReason").path("count").asInt()).isEqualTo(1);
        assertThat(week.path("withoutReason").path("activities").get(0).path("name").asString())
                .isEqualTo("Alongar fictício");

        JsonNode ranking = week.path("difficulties");
        assertThat(ranking.get(0).path("name").asString()).isEqualTo("Alongar fictício");
        assertThat(ranking.get(0).path("evaluated").asInt()).isEqualTo(2);
        assertThat(ranking.get(0).path("missed").asInt()).isEqualTo(2);
        assertThat(ranking.get(0).path("missedRate").asDouble()).isEqualTo(100.0);
        assertThat(ranking.get(0).path("smallSample").asBoolean()).isTrue();
        assertThat(ranking).hasSize(3);

        JsonNode days = week.path("weekdays");
        assertThat(days).hasSize(7);
        assertThat(days.get(0).path("day").asString()).isEqualTo("MONDAY");
        assertThat(days.get(0).path("evaluated").asInt()).isZero();
        assertThat(days.get(0).path("completionRate").isNull()).isTrue();
        assertThat(days.get(4).path("completionRate").asDouble()).isEqualTo(100.0);
        assertThat(days.get(5).path("evaluated").asInt()).isEqualTo(2);
        assertThat(days.get(5).path("completionRate").asDouble()).isZero();
        assertThat(days.get(5).path("activities")).hasSize(2);

        JsonNode empty = read(signedIn("insights.analysis.empty").get("/api/insights?days=90"));
        assertThat(empty.path("reasons")).isEmpty();
        assertThat(empty.path("withoutReason").path("count").asInt()).isZero();
        assertThat(empty.path("difficulties")).isEmpty();
        assertThat(empty.path("weekdays")).hasSize(7);
        assertThat(empty.path("weekdays").get(0).path("completionRate").isNull()).isTrue();
    }

    @Test
    void insightsGeraSugestoesLocaisSomenteComDadosSuficientes() throws Exception {
        Browser owner = signedIn("insights.suggest");
        Token token = owner.token();
        var habit = owner.send("POST", "/api/habits", """
                {"name":"Meditar fictício","frequency":"DAILY","startDate":"2026-12-15"}
                """, token, Browser.JSON);
        String occurrences = "/api/habits/" + read(habit).path("id").asLong() + "/occurrences/";
        for (String day : new String[]{"2026-12-15", "2026-12-16", "2026-12-17"}) {
            assertThat(owner.send("PATCH", occurrences + day + "/state",
                    "{\"state\":\"MISSED\",\"reason\":\"SEM_TEMPO\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        }
        assertThat(read(owner.get("/api/insights?days=7")).path("suggestions")).isEmpty();
        for (String day : new String[]{"2026-12-18", "2026-12-19", "2026-12-20"}) {
            assertThat(owner.send("PATCH", occurrences + day, "{\"completed\":true}", token, Browser.JSON)
                    .statusCode()).isEqualTo(200);
        }
        JsonNode week = read(owner.get("/api/insights?days=7"));
        assertThat(week.path("enoughDataForSuggestions").asBoolean()).isTrue();
        JsonNode suggestions = week.path("suggestions");
        assertThat(suggestions).hasSize(2);
        assertThat(suggestions.get(0).path("title").asString()).isEqualTo("Motivo mais registrado");
        assertThat(suggestions.get(0).path("reason").asString()).contains("3 de 3").contains("falta de tempo");
        assertThat(suggestions.get(1).path("title").asString()).isEqualTo("Atividade com mais dificuldade");
        assertThat(suggestions.get(1).path("reason").asString()).contains("3 de 6");
        assertThat(suggestions.get(0).path("action").asString()).isNotBlank();

        JsonNode other = read(signedIn("insights.suggest.few").get("/api/insights?days=90"));
        assertThat(other.path("enoughDataForSuggestions").asBoolean()).isFalse();
        assertThat(other.path("suggestions")).isEmpty();
    }

    @Test
    void diarioHeatmapCategoriasRecordesECorrelacoes() throws Exception {
        assertThat(new Browser().get("/api/insights/heatmap").statusCode()).isEqualTo(401);
        assertThat(new Browser().get("/api/journal/checkins").statusCode()).isEqualTo(401);
        assertThat(new Browser().get("/api/journal/reviews").statusCode()).isEqualTo(401);

        Browser owner = signedIn("journal.owner");
        Token token = owner.token();

        // Hábito marcado como não realizado HOJE antes do horário programado (20:00 às 12:00) deve aparecer em Insights.
        var habit = owner.send("POST", "/api/habits", """
                {"name":"Estudo noturno","category":"Estudos","frequency":"DAILY","startDate":"2026-12-20","scheduledTime":"20:00"}
                """, token, Browser.JSON);
        assertThat(habit.statusCode()).isEqualTo(201);
        String occ = "/api/habits/" + read(habit).path("id").asLong() + "/occurrences/";
        assertThat(owner.send("PATCH", occ + "2026-12-20", "{\"completed\":true}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", occ + "2026-12-21/state",
                "{\"state\":\"MISSED\",\"reason\":\"CANSACO\"}", token, Browser.JSON).statusCode()).isEqualTo(200);

        // Tarefa sem data agendada marcada como não realizada também deve constar em Insights.
        var unscheduled = owner.send("POST", "/api/tasks", """
                {"title":"Organizar mesa","category":"Casa"}
                """, token, Browser.JSON);
        assertThat(unscheduled.statusCode()).isEqualTo(201);
        long unscheduledId = read(unscheduled).path("id").asLong();
        assertThat(owner.send("PATCH", "/api/tasks/" + unscheduledId + "/state",
                "{\"state\":\"MISSED\",\"reason\":\"SEM_TEMPO\"}", token, Browser.JSON).statusCode()).isEqualTo(200);

        // Diário rápido (check-in de humor e energia) + validações.
        assertThat(owner.send("PUT", "/api/journal/checkins/2026-12-22",
                "{\"mood\":4,\"energy\":4}", token, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(owner.send("PUT", "/api/journal/checkins/2026-12-21",
                "{\"mood\":6,\"energy\":3}", token, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(owner.send("PUT", "/api/journal/checkins/2026-12-20",
                "{\"mood\":5,\"energy\":4,\"note\":\"Dia produtivo\",\"highlights\":\"Foco total\"}",
                token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PUT", "/api/journal/checkins/2026-12-21",
                "{\"mood\":2,\"energy\":2,\"note\":\"Cansado\",\"adjustments\":\"Dormir cedo\"}",
                token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(read(owner.get("/api/journal/checkins"))).hasSize(2);

        // Revisão semanal.
        var review = owner.send("PUT", "/api/journal/reviews/2026-12-21",
                "{\"wins\":\"Mantive estudos\",\"obstacles\":\"Sono curto\",\"goalAdjustments\":\"Reduzir tarefas noturnas\"}",
                token, Browser.JSON);
        assertThat(review.statusCode()).isEqualTo(200);
        assertThat(read(review).path("weekStart").asString()).isEqualTo("2026-12-21");
        assertThat(read(owner.get("/api/journal/reviews"))).hasSize(1);

        // Insights reflete não realizações imediatas (incluindo horário futuro de hoje e sem data), categorias, recordes e correlações.
        JsonNode insights = read(owner.get("/api/insights?days=7"));
        assertThat(insights.path("outcomes")).hasSize(3);
        assertThat(insights.path("reasons")).hasSize(2);
        assertThat(insights.path("categories")).hasSize(2);
        assertThat(insights.path("records").path("topCategory").asString()).isEqualTo("Estudos");
        assertThat(insights.path("records").path("activeDays").asInt()).isEqualTo(1);
        JsonNode corr = insights.path("correlations");
        assertThat(corr.path("checkinDays").asInt()).isEqualTo(2);
        assertThat(corr.path("highMoodDays").asInt()).isEqualTo(1);
        assertThat(corr.path("highMoodCompletionRate").asDouble()).isEqualTo(100.0);
        assertThat(corr.path("lowMoodDays").asInt()).isEqualTo(1);
        assertThat(corr.path("lowMoodCompletionRate").asDouble()).isEqualTo(0.0);

        // Heatmaps mensal e anual.
        JsonNode monthMap = read(owner.get("/api/insights/heatmap?mode=month&year=2026&month=12"));
        assertThat(monthMap.path("days")).hasSize(31);
        assertThat(monthMap.path("activeDays").asInt()).isEqualTo(1);
        assertThat(monthMap.path("completedCount").asInt()).isEqualTo(1);
        assertThat(monthMap.path("missedCount").asInt()).isEqualTo(2);

        JsonNode yearMap = read(owner.get("/api/insights/heatmap?mode=year&year=2026"));
        assertThat(yearMap.path("days")).hasSize(365);
        assertThat(yearMap.path("completedCount").asInt()).isEqualTo(1);

        // Isolamento de conta.
        Browser otherUser = signedIn("journal.other");
        assertThat(read(otherUser.get("/api/journal/checkins"))).isEmpty();
        assertThat(read(otherUser.get("/api/journal/reviews"))).isEmpty();
        assertThat(read(otherUser.get("/api/insights/heatmap?mode=month&year=2026&month=12")).path("completedCount").asInt())
                .isZero();
    }

    @Test
    void conclusaoAntecipadaDeHabitoETreinosIntegradosARotina() throws Exception {
        assertThat(new Browser().get("/api/workouts").statusCode()).isEqualTo(401);
        Browser owner = signedIn("journal.owner");
        Token token = owner.token();

        // Hábito concluído antecipadamente em data futura (2026-12-23) exige confirmação e permanece marcado na data futura.
        var habit = owner.send("POST", "/api/habits", """
                {"name":"Leitura antecipada","category":"Estudos","frequency":"DAILY","startDate":"2026-12-21","scheduledTime":"21:00"}
                """, token, Browser.JSON);
        assertThat(habit.statusCode()).isEqualTo(201);
        long habitId = read(habit).path("id").asLong();
        assertThat(owner.send("PATCH", "/api/habits/" + habitId + "/occurrences/2026-12-23/state",
                "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(400);
        var doneEarly = owner.send("PATCH",
                "/api/habits/" + habitId + "/occurrences/2026-12-23/state?confirmedScheduledDate=2026-12-23",
                "{\"state\":\"DONE\"}", token, Browser.JSON);
        assertThat(doneEarly.statusCode()).isEqualTo(200);
        assertThat(read(doneEarly).path("completedEarly").asBoolean()).isTrue();

        JsonNode futureDay = read(owner.get("/api/routine?date=2026-12-23"));
        boolean foundEarly = false;
        for (JsonNode item : futureDay.path("items")) {
            if (item.path("habitId").asLong() == habitId) {
                assertThat(item.path("state").asString()).isEqualTo("DONE");
                assertThat(item.path("completedEarly").asBoolean()).isTrue();
                foundEarly = true;
            }
        }
        assertThat(foundEarly).isTrue();

        // Treino programado integrado à Minha Rotina e a uma meta.
        long goalId = createGoal(owner, token, """
                {"name":"Treinos semanais","targetAmount":3,"unit":"sessões","frequency":"WEEKLY","startDate":"2026-12-21"}
                """);
        var workout = owner.send("POST", "/api/workouts", """
                {"exerciseType":"Musculação","category":"Força","durationMinutes":60,"scheduledTime":"07:00",
                 "frequency":"WEEKLY","weekdays":[1,3,5],"startDate":"2026-12-21","showInRoutine":true,
                 "linkedGoalIds":[%d]}
                """.formatted(goalId), token, Browser.JSON);
        assertThat(workout.statusCode()).isEqualTo(201);
        long planId = read(workout).path("id").asLong();
        assertThat(read(workout).path("habitId").isNumber()).isTrue();

        // Aparece na rotina da segunda-feira (2026-12-21).
        JsonNode todayRoutine = read(owner.get("/api/routine?date=2026-12-21"));
        boolean workoutInRoutine = false;
        for (JsonNode item : todayRoutine.path("items")) {
            if ("Musculação".equals(item.path("name").asString())) {
                workoutInRoutine = true;
            }
        }
        assertThat(workoutInRoutine).isTrue();

        // Registrar hoje marca exercício, atualiza meta vinculada e conclui na rotina.
        assertThat(owner.send("POST", "/api/workouts/" + planId + "/complete", "", token, Browser.JSON).statusCode())
                .isEqualTo(200);
        JsonNode dash = read(owner.get("/api/workouts"));
        assertThat(dash.path("weekSessions").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(dash.path("weekMinutes").asLong()).isGreaterThanOrEqualTo(60L);
        assertThat(read(owner.get("/api/goals/" + goalId)).path("currentPeriod").path("achievedAmount").asDouble())
                .isEqualTo(1.0);

        // Validação de código inválido em reset-password retorna 400.
        Browser guest = new Browser();
        Token guestToken = guest.token();
        assertThat(guest.send("POST", "/api/auth/reset-password",
                "{\"email\":\"inexistente@kairos.local\",\"code\":\"123456\",\"newPassword\":\"NovaSenha!2026\"}",
                guestToken, Browser.JSON).statusCode()).isEqualTo(400);
    }

    @Test
    void lembretesConfiguraveisEDisparoAntesDoHorario() throws Exception {
        assertThat(new Browser().get("/api/reminders").statusCode()).isEqualTo(401);
        assertThat(new Browser().get("/api/reminders/due").statusCode()).isEqualTo(401);

        Browser owner = signedIn("journal.owner");
        Token token = owner.token();

        // Relógio está em 2026-12-21 12:00 (America/Sao_Paulo).
        // Cria tarefa para 12:08 (dentro da janela de 10 min antes!) e hábito para 12:55 (dentro da janela de 60 min antes!).
        var taskResp = owner.send("POST", "/api/tasks", """
                {"title":"Reunião rápida","scheduledDate":"2026-12-21","scheduledTime":"12:08","durationMinutes":15}
                """, token, Browser.JSON);
        assertThat(taskResp.statusCode()).isEqualTo(201);
        long taskId = read(taskResp).path("id").asLong();

        var habitResp = owner.send("POST", "/api/habits", """
                {"name":"Beber chá","frequency":"DAILY","startDate":"2026-12-21","scheduledTime":"12:55"}
                """, token, Browser.JSON);
        assertThat(habitResp.statusCode()).isEqualTo(201);
        long habitId = read(habitResp).path("id").asLong();

        // Antecedência inválida (ex.: 15 min) retorna 400.
        assertThat(owner.send("PUT", "/api/reminders", """
                {"kind":"TASK","targetId":%d,"minutesBefore":15,"enabled":true}
                """.formatted(taskId), token, Browser.JSON).statusCode()).isEqualTo(400);

        // Configura 10 min antes para tarefa e 60 min antes para hábito.
        var remTask = owner.send("PUT", "/api/reminders", """
                {"kind":"TASK","targetId":%d,"minutesBefore":10,"enabled":true}
                """.formatted(taskId), token, Browser.JSON);
        assertThat(remTask.statusCode()).isEqualTo(200);
        long remTaskId = read(remTask).path("id").asLong();

        var remHabit = owner.send("PUT", "/api/reminders", """
                {"kind":"HABIT","targetId":%d,"minutesBefore":60,"enabled":true}
                """.formatted(habitId), token, Browser.JSON);
        assertThat(remHabit.statusCode()).isEqualTo(200);

        // Ambos devem aparecer em /api/reminders/due às 12:00.
        JsonNode due = read(owner.get("/api/reminders/due"));
        assertThat(due).hasSize(2);
        assertThat(due.get(0).path("title").asString()).isEqualTo("Reunião rápida");
        assertThat(due.get(1).path("title").asString()).isEqualTo("Beber chá");

        // Se mudar tarefa para 5 min antes (dispararia só às 12:03), ela sai de /due às 12:00.
        assertThat(owner.send("PUT", "/api/reminders", """
                {"kind":"TASK","targetId":%d,"minutesBefore":5,"enabled":true}
                """.formatted(taskId), token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(read(owner.get("/api/reminders/due"))).hasSize(1);

        // Preferências e isolamento de conta.
        var pref = owner.send("PUT", "/api/reminders/preferences",
                "{\"browserNotifications\":true,\"soundEnabled\":false}", token, Browser.JSON);
        assertThat(pref.statusCode()).isEqualTo(200);
        assertThat(read(pref).path("soundEnabled").asBoolean()).isFalse();

        Browser other = signedIn("journal.other");
        Token otherToken = other.token();
        assertThat(other.send("DELETE", "/api/reminders/" + remTaskId, "", otherToken, Browser.JSON).statusCode())
                .isEqualTo(404);
        assertThat(owner.send("DELETE", "/api/reminders/" + remTaskId, "", token, Browser.JSON).statusCode())
                .isEqualTo(204);
    }

    @Test
    void recorrenciaNativaEmTarefasGeraProximaOcorrenciaSemDuplicar() throws Exception {
        Browser owner = signedIn("journal.owner");
        Token token = owner.token();

        // 2026-12-21 é segunda-feira (1). Cria tarefa recorrente Seg/Qua (1,3).
        var created = owner.send("POST", "/api/tasks", """
                {"title":"Enviar relatório","category":"Trabalho","scheduledDate":"2026-12-21","scheduledTime":"09:00",
                 "durationMinutes":30,"recurrenceFrequency":"WEEKLY","recurrenceWeekdays":[1,3]}
                """, token, Browser.JSON);
        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode taskNode = read(created);
        long firstId = taskNode.path("id").asLong();
        assertThat(taskNode.path("recurrenceFrequency").asString()).isEqualTo("WEEKLY");
        assertThat(taskNode.path("recurrenceSeriesId").asLong()).isEqualTo(firstId);

        // Concluir a tarefa de segunda (21/12) gera automaticamente a próxima ocorrência na quarta (23/12).
        assertThat(owner.send("PATCH", "/api/tasks/" + firstId + "/state",
                "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(200);

        JsonNode list = read(owner.get("/api/tasks"));
        int generated = 0;
        for (JsonNode t : list) {
            if ("Enviar relatório".equals(t.path("title").asString())
                    && "2026-12-23".equals(t.path("scheduledDate").asString())
                    && "PENDING".equals(t.path("state").asString())) {
                assertThat(t.path("recurrenceSeriesId").asLong()).isEqualTo(firstId);
                generated++;
            }
        }
        assertThat(generated).isEqualTo(1);

        // Reabrir e concluir de novo NÃO duplica a ocorrência de 23/12.
        assertThat(owner.send("PATCH", "/api/tasks/" + firstId + "/state",
                "{\"state\":\"PENDING\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(owner.send("PATCH", "/api/tasks/" + firstId + "/state",
                "{\"state\":\"DONE\"}", token, Browser.JSON).statusCode()).isEqualTo(200);

        int afterRetry = 0;
        for (JsonNode t : read(owner.get("/api/tasks"))) {
            if ("Enviar relatório".equals(t.path("title").asString())
                    && "2026-12-23".equals(t.path("scheduledDate").asString())) {
                afterRetry++;
            }
        }
        assertThat(afterRetry).isEqualTo(1);
    }

    private String insightsTask(Browser owner, Token token, String title, String date, String time) throws Exception {
        var response = owner.send("POST", "/api/tasks", """
                {"title":"%s","scheduledDate":"%s","scheduledTime":"%s","durationMinutes":30}
                """.formatted(title, date, time), token, Browser.JSON);
        assertThat(response.statusCode()).isEqualTo(201);
        return "/api/tasks/" + read(response).path("id").asLong();
    }

    @Test
    void progressoValidaIntervalosERequerSessao() throws Exception {
        assertThat(new Browser().get("/api/progress").statusCode()).isEqualTo(401);
        Browser owner = signedIn("progress.empty");
        assertThat(read(owner.get("/api/progress")).path("days")).hasSize(7);
        assertThat(read(owner.get("/api/progress?days=30")).path("days")).hasSize(30);
        assertThat(read(owner.get("/api/progress?from=2024-12-21&to=2025-12-21")).path("days")).hasSize(366);
        for (String query : new String[]{
                "days=60", "from=2026-12-20", "to=2026-12-20", "from=2026-12-22&to=2026-12-22",
                "from=2026-12-21&to=2026-12-20", "from=2024-12-21&to=2025-12-22",
                "from=2024-12-20&to=2024-12-20", "from=invalida&to=2026-12-21"
        }) {
            assertThat(owner.get("/api/progress?" + query).statusCode()).as(query).isEqualTo(400);
        }
    }

    @Test
    void sequenciasEAnotacoesRespeitamPeriodosECorrecoes() throws Exception {
        Browser owner = signedIn("reflection.owner");
        Token token = owner.token();
        checkHabitReflections(owner, token);
        resetClock();
        checkGoalReflections(owner, token);
        resetClock();
        checkHydrationReflections(owner, token);
    }

    private void checkHabitReflections(Browser owner, Token token) throws Exception {
        var daily = owner.send("POST", "/api/habits", """
                {"name":"Diário","frequency":"DAILY","startDate":"2026-12-21"}
                """, token, Browser.JSON);
        assertThat(daily.statusCode()).isEqualTo(201);
        long dailyId = read(daily).path("id").asLong();
        String habitPath = "/api/habits/" + dailyId;
        String insight = "/api/activity-insights/HABIT/" + dailyId;
        completeHabit(owner, token, habitPath, "2026-12-21");
        assertThat(owner.send("POST", habitPath + "/pause", "", token, Browser.JSON).statusCode()).isEqualTo(200);

        var weekly = owner.send("POST", "/api/habits", """
                {"name":"Segunda e sexta","frequency":"WEEKLY","weekdays":[1,5],"startDate":"2026-12-18"}
                """, token, Browser.JSON);
        assertThat(weekly.statusCode()).isEqualTo(201);
        long weeklyId = read(weekly).path("id").asLong();
        completeHabit(owner, token, "/api/habits/" + weeklyId, "2026-12-18");
        completeHabit(owner, token, "/api/habits/" + weeklyId, "2026-12-21");
        assertStreaks(owner, "/api/activity-insights/HABIT/" + weeklyId, 2, 2);

        clock.set(Instant.parse("2026-12-23T15:00:00Z"));
        assertThat(owner.send("PUT", insight + "/notes/2026-12-22", "{\"reason\":\"OUTRO\"}", token, Browser.JSON)
                .statusCode()).isEqualTo(409);
        assertThat(owner.send("POST", habitPath + "/resume", "", token, Browser.JSON).statusCode()).isEqualTo(200);
        completeHabit(owner, token, habitPath, "2026-12-23");
        assertStreaks(owner, insight, 2, 2);

        clock.set(Instant.parse("2026-12-25T15:00:00Z"));
        assertStreaks(owner, insight, 0, 2);
        String note = insight + "/notes/2026-12-24";
        assertThat(owner.send("PUT", note, "{\"reason\":\"ESQUECIMENTO\",\"details\":\"  Rotina diferente  \"}",
                token, Browser.JSON).statusCode()).isEqualTo(200);
        assertThat(read(owner.get(insight)).path("notes").get(0).path("details").asString()).isEqualTo("Rotina diferente");
        assertThat(owner.send("PUT", insight + "/notes/2026-12-25", "{\"reason\":\"OUTRO\"}", token, Browser.JSON)
                .statusCode()).isEqualTo(409);
        assertThat(owner.send("PUT", note, "{\"reason\":\"INVALIDO\"}", token, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(owner.send("PUT", note, "{\"reason\":\"OUTRO\",\"details\":\"" + "x".repeat(501) + "\"}",
                token, Browser.JSON).statusCode()).isEqualTo(400);

        completeHabit(owner, token, habitPath, "2026-12-24");
        assertStreaks(owner, insight, 3, 3);
        assertThat(owner.send("PUT", note, "{\"reason\":\"IMPREVISTO\"}", token, Browser.JSON).statusCode()).isEqualTo(200);
        JsonNode notes = read(owner.get(insight)).path("notes");
        assertThat(notes).hasSize(1);
        assertThat(notes.get(0).path("reason").asString()).isEqualTo("IMPREVISTO");
        assertThat(owner.send("DELETE", note, "", token, Browser.JSON).statusCode()).isEqualTo(204);
        assertThat(read(owner.get(insight)).path("notes")).isEmpty();
        assertThat(owner.send("PUT", note, "{\"reason\":\"OUTRO\"}", token, Browser.JSON).statusCode()).isEqualTo(409);
    }

    private void checkGoalReflections(Browser owner, Token token) throws Exception {
        long weekly = createGoal(owner, token, """
                {"name":"Treino semanal","targetAmount":30,"unit":"minutos","frequency":"WEEKLY","startDate":"2026-12-07"}
                """);
        String weeklyPath = "/api/goals/" + weekly;
        String insight = "/api/activity-insights/GOAL/" + weekly;
        assertThat(owner.send("PUT", insight + "/notes/2026-12-07", "{\"reason\":\"CANSACO\"}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        assertThat(owner.send("PUT", weeklyPath, """
                {"name":"Treino semanal","targetAmount":30,"unit":"minutos","frequency":"MONTHLY","startDate":"2026-12-07"}
                """, token, Browser.JSON).statusCode()).isEqualTo(409);
        assertThat(owner.send("PUT", insight + "/notes/2026-12-08", "{\"reason\":\"OUTRO\"}", token, Browser.JSON)
                .statusCode()).isEqualTo(409);
        assertThat(owner.send("PUT", insight + "/notes/2026-12-21", "{\"reason\":\"OUTRO\"}", token, Browser.JSON)
                .statusCode()).isEqualTo(409);

        addGoalAmount(owner, token, weeklyPath, "2026-12-14", 30);
        addGoalAmount(owner, token, weeklyPath, "2026-12-21", 30);
        assertStreaks(owner, insight, 2, 2);
        assertThat(owner.send("PUT", weeklyPath, """
                {"name":"Treino semanal","targetAmount":60,"unit":"minutos","frequency":"WEEKLY","startDate":"2026-12-07"}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);
        long monthly = createGoal(owner, token, """
                {"name":"Leitura mensal","targetAmount":20,"unit":"páginas","frequency":"MONTHLY","startDate":"2026-11-01"}
                """);
        addGoalAmount(owner, token, "/api/goals/" + monthly, "2026-11-20", 20);
        assertStreaks(owner, "/api/activity-insights/GOAL/" + monthly, 1, 1);

        clock.set(Instant.parse("2026-12-28T15:00:00Z"));
        addGoalAmount(owner, token, weeklyPath, "2026-12-28", 35);
        assertStreaks(owner, insight, 2, 2);
        clock.set(Instant.parse("2027-01-04T15:00:00Z"));
        assertStreaks(owner, insight, 0, 2);
        assertStreaks(owner, "/api/activity-insights/GOAL/" + monthly, 0, 1);
        addGoalAmount(owner, token, weeklyPath, "2026-12-28", 25);
        assertStreaks(owner, insight, 3, 3);
    }

    private void checkHydrationReflections(Browser owner, Token token) throws Exception {
        String insight = "/api/activity-insights/HYDRATION/0";
        assertStreaks(owner, insight, 0, 0);
        assertThat(owner.send("PUT", insight + "/notes/2026-12-20", "{\"reason\":\"OUTRO\"}", token, Browser.JSON)
                .statusCode()).isEqualTo(409);
        assertThat(owner.send("PUT", "/api/hydration/goal", "{\"targetMl\":1000}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        assertThat(owner.send("POST", "/api/hydration/entries", """
                {"date":"2026-12-21","amountMl":1000}
                """, token, Browser.JSON).statusCode()).isEqualTo(201);
        assertThat(owner.send("PUT", "/api/hydration/goal", "{\"targetMl\":2000}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        assertStreaks(owner, insight, 1, 1);

        clock.set(Instant.parse("2026-12-22T15:00:00Z"));
        var entry = owner.send("POST", "/api/hydration/entries", """
                {"date":"2026-12-22","amountMl":1500}
                """, token, Browser.JSON);
        assertThat(entry.statusCode()).isEqualTo(201);
        assertStreaks(owner, insight, 1, 1);
        clock.set(Instant.parse("2026-12-23T15:00:00Z"));
        assertStreaks(owner, insight, 0, 1);
        assertThat(owner.send("PUT", insight + "/notes/2026-12-22", "{\"reason\":\"SEM_TEMPO\"}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
        assertThat(owner.send("PUT", "/api/hydration/entries/" + read(entry).path("id").asLong(), """
                {"date":"2026-12-22","amountMl":2000}
                """, token, Browser.JSON).statusCode()).isEqualTo(200);
        assertStreaks(owner, insight, 2, 2);
        assertThat(read(owner.get(insight)).path("notes")).hasSize(1);
    }

    private void completeHabit(Browser owner, Token token, String habit, String date) throws Exception {
        assertThat(owner.send("PATCH", habit + "/occurrences/" + date, "{\"completed\":true}", token, Browser.JSON)
                .statusCode()).isEqualTo(200);
    }

    private void addGoalAmount(Browser owner, Token token, String goal, String date, int amount) throws Exception {
        assertThat(owner.send("POST", goal + "/entries", """
                {"entryDate":"%s","amount":%d}
                """.formatted(date, amount), token, Browser.JSON).statusCode()).isEqualTo(201);
    }

    private void assertStreaks(Browser owner, String path, int current, int longest) throws Exception {
        var response = owner.get(path);
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode streaks = read(response).path("streaks");
        assertThat(streaks.path("current").asInt()).as(path + " current").isEqualTo(current);
        assertThat(streaks.path("longest").asInt()).as(path + " longest").isEqualTo(longest);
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
