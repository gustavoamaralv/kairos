package br.com.kairos.goal;

import br.com.kairos.progress.ReflectionKind;
import br.com.kairos.progress.ReflectionRepository;
import br.com.kairos.progress.Streaks;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Cadastro, evolução de quantidade-alvo por período e registro manual de progresso de metas personalizadas.
 */
@Service
public class GoalService {
    private static final int START_DATE_WINDOW_DAYS = 730;
    private static final int QUERY_PAST_WINDOW_DAYS = 730;
    private static final int QUERY_FUTURE_WINDOW_DAYS = 366;
    private static final int HISTORY_MAX_DAYS = 366;
    private static final int HISTORY_MAX_PERIODS = 60;

    private final GoalRepository goals;
    private final GoalTargetRepository targets;
    private final GoalEntryRepository entries;
    private final ReflectionRepository reflections;
    private final Clock clock;

    GoalService(GoalRepository goals, GoalTargetRepository targets, GoalEntryRepository entries,
                ReflectionRepository reflections, Clock clock) {
        this.goals = goals;
        this.targets = targets;
        this.entries = entries;
        this.reflections = reflections;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<GoalView> list(long ownerId, LocalDate requestedDate) {
        LocalDate today = LocalDate.now(clock);
        LocalDate referenceDate = resolveReferenceDate(requestedDate, today);
        List<Goal> owned = goals.findAllByOwnerIdOrderByIdAsc(ownerId);
        if (owned.isEmpty()) {
            return List.of();
        }
        List<Long> ids = owned.stream().map(Goal::id).toList();
        Map<Long, List<GoalTarget>> targetsByGoal = targets.findAllByGoalIdIn(ids).stream()
                .collect(Collectors.groupingBy(GoalTarget::goalId));

        LocalDate minStart = owned.stream()
                .map(goal -> GoalPeriod.startOf(referenceDate, goal.frequency()))
                .min(LocalDate::compareTo)
                .orElse(referenceDate);
        LocalDate maxEnd = owned.stream()
                .map(goal -> GoalPeriod.endOf(GoalPeriod.startOf(referenceDate, goal.frequency()), goal.frequency()))
                .max(LocalDate::compareTo)
                .orElse(referenceDate);

        Map<Long, List<GoalEntry>> entriesByGoal = entries
                .findAllByGoalIdInAndEntryDateBetween(ids, minStart, maxEnd).stream()
                .collect(Collectors.groupingBy(GoalEntry::goalId));

        return owned.stream()
                .map(goal -> buildView(
                        goal,
                        targetsByGoal.getOrDefault(goal.id(), List.of()),
                        entriesByGoal.getOrDefault(goal.id(), List.of()),
                        referenceDate,
                        today))
                .toList();
    }

    @Transactional(readOnly = true)
    GoalView find(long ownerId, long id, LocalDate requestedDate) {
        LocalDate today = LocalDate.now(clock);
        LocalDate referenceDate = resolveReferenceDate(requestedDate, today);
        Goal goal = ownedGoal(ownerId, id);
        return loadView(goal, referenceDate, today);
    }

    @Transactional
    GoalView create(long ownerId, GoalInput input) {
        LocalDate today = LocalDate.now(clock);
        validateStartDate(input.startDate(), today);
        Goal goal = goals.save(new Goal(ownerId, input));
        LocalDate initialPeriodStart = GoalPeriod.startOf(goal.startDate(), goal.frequency());
        GoalTarget initial = targets.save(new GoalTarget(goal.id(), initialPeriodStart, input.targetAmount()));
        return buildView(goal, List.of(initial), List.of(), today, today);
    }

    @Transactional
    GoalView update(long ownerId, long id, GoalInput input) {
        Goal goal = ownedGoalForUpdate(ownerId, id);
        requireActive(goal);
        LocalDate today = LocalDate.now(clock);
        boolean hasEntries = entries.existsByGoalId(id);

        if (hasEntries && !ExerciseGoalMetric.areCompatible(goal.unit(), input.unit())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Não é possível alterar a unidade para um tipo incompatível com os registros de progresso existentes.");
        }

        boolean frequencyChanged = goal.frequency() != input.frequency();
        if (frequencyChanged && hasEntries) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Não é possível alterar a frequência de uma meta que já possui registros de progresso.");
        }

        if (frequencyChanged && reflections.existsByOwnerIdAndKindAndSubjectId(ownerId, ReflectionKind.GOAL, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A frequência não pode mudar enquanto a meta tiver anotações de períodos anteriores.");
        }

        LocalDate previousStart = goal.startDate();
        boolean startChanged = !input.startDate().equals(previousStart);
        if (startChanged) {
            validateStartDate(input.startDate(), today);
            LocalDate nextPeriod = GoalPeriod.startOf(input.startDate(), goal.frequency());
            if (input.startDate().isAfter(previousStart) && reflections
                    .existsByOwnerIdAndKindAndSubjectIdAndPeriodStartLessThan(ownerId, ReflectionKind.GOAL, id, nextPeriod)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Há anotações anteriores ao novo período de início da meta.");
            }
            if (hasEntries) {
                GoalEntry earliest = entries.findFirstByGoalIdOrderByEntryDateAsc(id).orElse(null);
                if (earliest != null && input.startDate().isAfter(earliest.entryDate())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Há registros de progresso anteriores à nova data de início.");
                }
            }
        }

        List<GoalTarget> timeline = targets.findAllByGoalIdOrderByEffectiveFromAsc(id);
        goal.updateDetails(input);

        if (frequencyChanged) {
            goal.frequency(input.frequency());
            goal.startDate(input.startDate());
            targets.deleteAll(timeline);
            targets.flush();
            LocalDate initialStart = GoalPeriod.startOf(goal.startDate(), goal.frequency());
            GoalTarget reset = targets.save(new GoalTarget(goal.id(), initialStart, input.targetAmount()));
            return buildView(goal, List.of(reset), List.of(), today, today);
        }

        LocalDate currentPeriodStart = GoalPeriod.startOf(today, goal.frequency());
        LocalDate previousInitialPeriod = GoalPeriod.startOf(previousStart, goal.frequency());
        LocalDate nextInitialPeriod = GoalPeriod.startOf(input.startDate(), goal.frequency());

        if (startChanged) {
            goal.startDate(input.startDate());
            if (!hasEntries && (previousInitialPeriod.isAfter(currentPeriodStart)
                    || nextInitialPeriod.isAfter(currentPeriodStart))) {
                targets.deleteAll(timeline);
                targets.flush();
                GoalTarget reset = targets.save(new GoalTarget(goal.id(), nextInitialPeriod, input.targetAmount()));
                return buildView(goal, List.of(reset), List.of(), today, today);
            }
            GoalTarget earliestTarget = GoalPeriod.earliestTarget(timeline);
            if (nextInitialPeriod.isBefore(earliestTarget.effectiveFrom())) {
                earliestTarget.effectiveFrom(nextInitialPeriod);
            }
        }

        BigDecimal latestAmount = GoalPeriod.latestTarget(timeline).targetAmount();
        if (input.targetAmount().compareTo(latestAmount) != 0) {
            LocalDate initialPeriod = GoalPeriod.startOf(goal.startDate(), goal.frequency());
            LocalDate effectiveFrom = initialPeriod.isAfter(currentPeriodStart)
                    ? initialPeriod
                    : GoalPeriod.nextStart(today, goal.frequency());
            timeline = withTargetChange(goal.id(), timeline, effectiveFrom, input.targetAmount());
        }

        LocalDate periodStart = GoalPeriod.startOf(today, goal.frequency());
        LocalDate periodEnd = GoalPeriod.endOf(periodStart, goal.frequency());
        List<GoalEntry> periodEntries = entries.findAllByGoalIdAndEntryDateBetweenOrderByEntryDateDescIdDesc(
                id, periodStart, periodEnd);
        return buildView(goal, timeline, periodEntries, today, today);
    }

    @Transactional
    GoalView archive(long ownerId, long id) {
        Goal goal = ownedGoalForUpdate(ownerId, id);
        requireActive(goal);
        LocalDate today = LocalDate.now(clock);
        goal.archive(today);
        return loadView(goal, today, today);
    }

    @Transactional
    GoalEntryView addManualEntry(long ownerId, long goalId, GoalEntryInput input) {
        Goal goal = ownedGoalForUpdate(ownerId, goalId);
        requireActive(goal);
        LocalDate today = LocalDate.now(clock);
        validateEntryDate(goal, input.entryDate(), today);
        GoalEntry saved = entries.save(
                GoalEntry.manual(goal.id(), input.entryDate(), input.amount(), input.notes(), clock.instant()));
        return GoalEntryView.from(saved);
    }

    @Transactional
    GoalEntryView updateManualEntry(long ownerId, long goalId, long entryId, GoalEntryInput input) {
        Goal goal = ownedGoalForUpdate(ownerId, goalId);
        GoalEntry entry = entries.findByIdAndGoalId(entryId, goal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro de progresso não encontrado."));
        if (entry.source() == GoalEntrySource.EXERCISE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Este registro pertence a um exercício físico. Edite o exercício correspondente.");
        }
        LocalDate today = LocalDate.now(clock);
        validateEntryDate(goal, input.entryDate(), today);
        if (goal.status() == GoalStatus.ARCHIVED
                && goal.archivedAt() != null
                && input.entryDate().isAfter(goal.archivedAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Em metas arquivadas, somente registros até a data de arquivamento podem ser corrigidos.");
        }
        entry.updateManual(input.entryDate(), input.amount(), input.notes());
        return GoalEntryView.from(entry);
    }

    @Transactional
    void deleteManualEntry(long ownerId, long goalId, long entryId) {
        Goal goal = ownedGoalForUpdate(ownerId, goalId);
        GoalEntry entry = entries.findByIdAndGoalId(entryId, goal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro de progresso não encontrado."));
        if (entry.source() == GoalEntrySource.EXERCISE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Este registro pertence a um exercício físico. Exclua ou desvincule o exercício correspondente.");
        }
        entries.delete(entry);
    }

    @Transactional(readOnly = true)
    GoalHistoryView history(long ownerId, long goalId, Integer requestedPeriods,
                            LocalDate requestedFrom, LocalDate requestedTo) {
        Goal goal = ownedGoal(ownerId, goalId);
        LocalDate today = LocalDate.now(clock);
        List<GoalTarget> timeline = targets.findAllByGoalIdOrderByEffectiveFromAsc(goalId);
        LocalDate initialPeriodStart = GoalPeriod.startOf(goal.startDate(), goal.frequency());
        LocalDate currentPeriodStart = GoalPeriod.startOf(today, goal.frequency());

        LocalDate fromPeriodStart;
        LocalDate toPeriodStart;
        LocalDate rangeFrom = goal.startDate();
        LocalDate rangeTo = today;
        if (requestedFrom != null || requestedTo != null) {
            LocalDate to = requestedTo == null ? today : requestedTo;
            LocalDate from = requestedFrom == null ? to.minusDays(29) : requestedFrom;
            if (to.isAfter(today) || from.isAfter(to) || ChronoUnit.DAYS.between(from, to) >= HISTORY_MAX_DAYS) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Informe um período até hoje, com no máximo 366 dias.");
            }
            rangeFrom = from.isAfter(rangeFrom) ? from : rangeFrom;
            rangeTo = to;
            fromPeriodStart = GoalPeriod.startOf(from, goal.frequency());
            toPeriodStart = GoalPeriod.startOf(to, goal.frequency());
        } else {
            int count = requestedPeriods == null
                    ? (goal.frequency() == GoalFrequency.DAILY ? 14 : 12)
                    : requestedPeriods;
            if (count < 1 || count > HISTORY_MAX_PERIODS) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A quantidade de períodos deve estar entre 1 e 60.");
            }
            toPeriodStart = currentPeriodStart;
            fromPeriodStart = toPeriodStart;
            for (int i = 1; i < count; i++) {
                fromPeriodStart = GoalPeriod.previousStart(fromPeriodStart, goal.frequency());
            }
        }

        if (fromPeriodStart.isBefore(initialPeriodStart)) {
            fromPeriodStart = initialPeriodStart;
        }
        if (toPeriodStart.isAfter(currentPeriodStart)) {
            toPeriodStart = currentPeriodStart;
        }

        if (rangeFrom.isAfter(rangeTo) || fromPeriodStart.isAfter(toPeriodStart)) {
            return new GoalHistoryView(goal.id(), goal.name(), goal.unit(), goal.frequency(), goal.status(),
                    goal.startDate(), goal.archivedAt(), today, List.of(), List.of());
        }

        LocalDate queryFrom = fromPeriodStart.isAfter(rangeFrom) ? fromPeriodStart : rangeFrom;
        List<GoalEntry> rangeEntries = entries.findAllByGoalIdAndEntryDateBetweenOrderByEntryDateDescIdDesc(
                goalId, queryFrom, rangeTo);
        Map<LocalDate, List<GoalEntry>> byPeriod = rangeEntries.stream()
                .collect(Collectors.groupingBy(entry -> GoalPeriod.startOf(entry.entryDate(), goal.frequency())));

        List<GoalPeriodSummary> periods = new ArrayList<>();
        LocalDate cursor = toPeriodStart;
        while (!cursor.isBefore(fromPeriodStart)) {
            LocalDate pStart = cursor;
            LocalDate pEnd = GoalPeriod.endOf(pStart, goal.frequency());
            periods.add(summarizePeriod(goal, pStart, pEnd, timeline, byPeriod.getOrDefault(pStart, List.of())));
            cursor = GoalPeriod.previousStart(cursor, goal.frequency());
        }

        List<GoalEntryView> entryViews = rangeEntries.stream().map(GoalEntryView::from).toList();
        return new GoalHistoryView(goal.id(), goal.name(), goal.unit(), goal.frequency(), goal.status(),
                goal.startDate(), goal.archivedAt(), today, periods, entryViews);
    }

    @Transactional(readOnly = true)
    public Streaks.Summary streaks(long ownerId, long goalId) {
        Goal goal = ownedGoal(ownerId, goalId);
        LocalDate today = LocalDate.now(clock);
        LocalDate last = goal.archivedAt() == null ? today : goal.archivedAt();
        Streaks streaks = new Streaks();
        if (goal.startDate().isAfter(last)) {
            return streaks.summary();
        }

        GoalFrequency frequency = goal.frequency();
        LocalDate initial = GoalPeriod.startOf(goal.startDate(), frequency);
        List<GoalTarget> timeline = targets.findAllByGoalIdOrderByEffectiveFromAsc(goalId);
        Map<LocalDate, List<GoalEntry>> periods = entries
                .findAllByGoalIdAndEntryDateBetweenOrderByEntryDateDescIdDesc(goalId, initial, last)
                .stream().collect(Collectors.groupingBy(entry -> GoalPeriod.startOf(entry.entryDate(), frequency)));
        for (LocalDate date = initial; !date.isAfter(last); date = GoalPeriod.nextStart(date, frequency)) {
            LocalDate end = GoalPeriod.endOf(date, frequency);
            boolean closed = end.isBefore(today) && !end.isAfter(last);
            boolean achieved = summarizePeriod(goal, date, end, timeline, periods.getOrDefault(date, List.of())).completed();
            streaks.record(achieved, closed);
        }
        return streaks.summary();
    }

    @Transactional
    public boolean canReflect(long ownerId, long goalId, LocalDate periodStart) {
        Goal goal = ownedGoalForUpdate(ownerId, goalId);
        GoalFrequency frequency = goal.frequency();
        LocalDate today = LocalDate.now(clock);
        if (!periodStart.isBefore(today) || !periodStart.equals(GoalPeriod.startOf(periodStart, frequency))
                || periodStart.isBefore(GoalPeriod.startOf(goal.startDate(), frequency))) {
            return false;
        }
        LocalDate end = GoalPeriod.endOf(periodStart, frequency);
        if (!end.isBefore(today) || (goal.archivedAt() != null && end.isAfter(goal.archivedAt()))) {
            return false;
        }
        return !summarizePeriod(goal, periodStart, end, targets.findAllByGoalIdOrderByEffectiveFromAsc(goalId),
                entries.findAllByGoalIdAndEntryDateBetweenOrderByEntryDateDescIdDesc(goalId, periodStart, end))
                .completed();
    }

    public record GoalTrend(long id, String name, String unit, List<GoalPeriodSummary> periods) {
    }

    @Transactional(readOnly = true)
    public List<GoalTrend> progress(long ownerId, LocalDate from, LocalDate to) {
        List<Goal> owned = goals.findAllByOwnerIdOrderByIdAsc(ownerId).stream()
                .filter(goal -> !goal.startDate().isAfter(to))
                .filter(goal -> goal.archivedAt() == null || !goal.archivedAt().isBefore(from))
                .toList();
        if (owned.isEmpty()) {
            return List.of();
        }

        List<Long> ids = owned.stream().map(Goal::id).toList();
        Map<Long, List<GoalTarget>> timelines = targets.findAllByGoalIdIn(ids).stream()
                .collect(Collectors.groupingBy(GoalTarget::goalId));
        LocalDate earliestPeriod = owned.stream().map(goal -> GoalPeriod.startOf(from, goal.frequency()))
                .min(LocalDate::compareTo).orElseThrow();
        Map<Long, List<GoalEntry>> byGoal = entries.findAllByGoalIdInAndEntryDateBetween(ids, earliestPeriod, to)
                .stream().collect(Collectors.groupingBy(GoalEntry::goalId));

        return owned.stream().map(goal -> {
            LocalDate first = from.isAfter(goal.startDate()) ? from : goal.startDate();
            LocalDate last = goal.archivedAt() != null && goal.archivedAt().isBefore(to) ? goal.archivedAt() : to;
            Map<LocalDate, List<GoalEntry>> byPeriod = byGoal.getOrDefault(goal.id(), List.of()).stream()
                    .collect(Collectors.groupingBy(entry -> GoalPeriod.startOf(entry.entryDate(), goal.frequency())));
            List<GoalPeriodSummary> periods = new ArrayList<>();
            for (LocalDate start = GoalPeriod.startOf(first, goal.frequency()); !start.isAfter(last);
                 start = GoalPeriod.nextStart(start, goal.frequency())) {
                LocalDate end = GoalPeriod.endOf(start, goal.frequency());
                periods.add(summarizePeriod(goal, start, end, timelines.get(goal.id()),
                        byPeriod.getOrDefault(start, List.of())));
            }
            return new GoalTrend(goal.id(), goal.name(), goal.unit(), periods);
        }).toList();
    }

    private List<GoalTarget> withTargetChange(long goalId, List<GoalTarget> timeline, LocalDate effectiveFrom,
                                              BigDecimal newAmount) {
        List<GoalTarget> obsolete = timeline.stream()
                .filter(entry -> entry.effectiveFrom().isAfter(effectiveFrom))
                .toList();
        List<GoalTarget> kept = timeline;
        if (!obsolete.isEmpty()) {
            targets.deleteAll(obsolete);
            targets.flush();
            kept = timeline.stream()
                    .filter(entry -> !entry.effectiveFrom().isAfter(effectiveFrom))
                    .toList();
        }
        GoalTarget existing = kept.stream()
                .filter(entry -> entry.effectiveFrom().equals(effectiveFrom))
                .findFirst()
                .orElse(null);
        List<GoalTarget> prior = kept.stream()
                .filter(entry -> entry.effectiveFrom().isBefore(effectiveFrom))
                .toList();
        if (!prior.isEmpty()) {
            GoalTarget previous = GoalPeriod.latestTarget(prior);
            if (previous.targetAmount().compareTo(newAmount) == 0) {
                if (existing != null) {
                    targets.delete(existing);
                    targets.flush();
                }
                return prior;
            }
        }
        if (existing != null) {
            existing.targetAmount(newAmount);
            return kept;
        }
        GoalTarget created = targets.save(new GoalTarget(goalId, effectiveFrom, newAmount));
        return Stream.concat(kept.stream(), Stream.of(created))
                .sorted(Comparator.comparing(GoalTarget::effectiveFrom))
                .toList();
    }

    private Goal ownedGoalForUpdate(long ownerId, long goalId) {
        return goals.findForUpdateByIdAndOwnerId(goalId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meta não encontrada."));
    }

    private GoalView loadView(Goal goal, LocalDate referenceDate, LocalDate today) {
        List<GoalTarget> timeline = targets.findAllByGoalIdOrderByEffectiveFromAsc(goal.id());
        LocalDate periodStart = GoalPeriod.startOf(referenceDate, goal.frequency());
        LocalDate periodEnd = GoalPeriod.endOf(periodStart, goal.frequency());
        List<GoalEntry> periodEntries = entries.findAllByGoalIdAndEntryDateBetweenOrderByEntryDateDescIdDesc(
                goal.id(), periodStart, periodEnd);
        return buildView(goal, timeline, periodEntries, referenceDate, today);
    }

    private GoalView buildView(Goal goal, List<GoalTarget> timeline, List<GoalEntry> candidateEntries,
                               LocalDate referenceDate, LocalDate today) {
        LocalDate periodStart = GoalPeriod.startOf(referenceDate, goal.frequency());
        LocalDate periodEnd = GoalPeriod.endOf(periodStart, goal.frequency());
        boolean startedInPeriod = !goal.startDate().isAfter(periodEnd);
        GoalPeriodSummary summary = summarizePeriod(goal, periodStart, periodEnd, timeline, candidateEntries);

        GoalTarget latest = GoalPeriod.latestTarget(timeline);
        BigDecimal nextTargetAmount = null;
        LocalDate nextTargetEffectiveFrom = null;
        if (latest.effectiveFrom().isAfter(periodStart)) {
            nextTargetAmount = GoalPeriod.displayAmount(latest.targetAmount());
            nextTargetEffectiveFrom = latest.effectiveFrom();
        }

        return new GoalView(
                goal.id(),
                goal.name(),
                goal.description(),
                goal.category(),
                goal.unit(),
                goal.frequency(),
                goal.startDate(),
                goal.status(),
                goal.archivedAt(),
                ExerciseGoalMetric.classify(goal.unit()),
                referenceDate,
                today,
                startedInPeriod,
                summary,
                GoalPeriod.displayAmount(latest.targetAmount()),
                nextTargetAmount,
                nextTargetEffectiveFrom
        );
    }

    private GoalPeriodSummary summarizePeriod(Goal goal, LocalDate periodStart, LocalDate periodEnd,
                                              List<GoalTarget> timeline, List<GoalEntry> allEntries) {
        GoalTarget applicable = GoalPeriod.applicableTarget(periodStart, timeline);
        boolean hours = ExerciseGoalMetric.classify(goal.unit()) == ExerciseGoalMetric.HOURS;
        BigDecimal minutesPerHour = BigDecimal.valueOf(60);
        BigDecimal achievedRaw = BigDecimal.ZERO;
        int count = 0;
        for (GoalEntry entry : allEntries) {
            if (!entry.entryDate().isBefore(periodStart) && !entry.entryDate().isAfter(periodEnd)) {
                BigDecimal amount = entry.amount();
                if (hours) {
                    amount = amount.multiply(minutesPerHour);
                    if (entry.source() == GoalEntrySource.EXERCISE) {
                        // Four decimal places in stored hours still uniquely identify the original whole minute.
                        amount = amount.setScale(0, RoundingMode.HALF_UP);
                    }
                }
                achievedRaw = achievedRaw.add(amount);
                count++;
            }
        }
        BigDecimal targetDisplay = GoalPeriod.displayAmount(applicable.targetAmount());
        BigDecimal targetRaw = hours ? applicable.targetAmount().multiply(minutesPerHour) : applicable.targetAmount();
        BigDecimal achievedDisplay = hours
                ? achievedRaw.divide(minutesPerHour, 2, RoundingMode.HALF_UP)
                : GoalPeriod.displayAmount(achievedRaw);
        BigDecimal percentage = GoalPeriod.percentage(achievedRaw, targetRaw);
        boolean completed = achievedRaw.compareTo(targetRaw) >= 0;
        return new GoalPeriodSummary(
                periodStart, periodEnd, targetDisplay, achievedDisplay, percentage, completed, count);
    }

    private LocalDate resolveReferenceDate(LocalDate requested, LocalDate today) {
        LocalDate date = requested == null ? today : requested;
        if (date.isBefore(today.minusDays(QUERY_PAST_WINDOW_DAYS))
                || date.isAfter(today.plusDays(QUERY_FUTURE_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
        }
        return date;
    }

    private static void validateStartDate(LocalDate startDate, LocalDate today) {
        if (startDate.isBefore(today.minusDays(START_DATE_WINDOW_DAYS))
                || startDate.isAfter(today.plusDays(START_DATE_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A data de início deve estar entre dois anos atrás e dois anos à frente.");
        }
    }

    private static void validateEntryDate(Goal goal, LocalDate entryDate, LocalDate today) {
        if (entryDate.isAfter(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Não é possível registrar progresso em uma data futura.");
        }
        if (entryDate.isBefore(goal.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A data do registro é anterior à data de início da meta.");
        }
    }

    private static void requireActive(Goal goal) {
        if (goal.status() == GoalStatus.ARCHIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Meta arquivada não pode ser alterada.");
        }
    }

    private Goal ownedGoal(long ownerId, long id) {
        return goals.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meta não encontrada."));
    }
}
