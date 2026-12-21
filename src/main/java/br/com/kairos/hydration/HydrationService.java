package br.com.kairos.hydration;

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

/**
 * Acompanhamento diário de consumo de água em mililitros.
 * Não define metas automáticas: a primeira configuração do usuário vale no dia inicial, e alterações posteriores
 * entram em vigor no dia seguinte, preservando o histórico diário independente.
 */
@Service
public class HydrationService {
    private static final int PAST_WINDOW_DAYS = 730;
    private static final int FUTURE_WINDOW_DAYS = 366;
    private static final int HISTORY_DEFAULT_DAYS = 14;
    private static final int HISTORY_MAX_DAYS = 366;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final HydrationGoalRepository goals;
    private final HydrationEntryRepository entries;
    private final Clock clock;

    HydrationService(HydrationGoalRepository goals, HydrationEntryRepository entries, Clock clock) {
        this.goals = goals;
        this.entries = entries;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    HydrationDayView day(long ownerId, LocalDate requestedDate) {
        LocalDate today = LocalDate.now(clock);
        LocalDate date = requestedDate == null ? today : requestedDate;
        if (date.isBefore(today.minusDays(PAST_WINDOW_DAYS)) || date.isAfter(today.plusDays(FUTURE_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
        }
        List<HydrationGoal> timeline = goals.findAllByOwnerIdOrderByEffectiveFromAsc(ownerId);
        List<HydrationEntry> dayEntries = entries.findAllByOwnerIdAndEntryDateOrderByIdAsc(ownerId, date);
        return buildDayView(date, today, timeline, dayEntries);
    }

    @Transactional
    HydrationDayView configureGoal(long ownerId, HydrationGoalInput input) {
        LocalDate today = LocalDate.now(clock);
        List<HydrationGoal> timeline = goals.findAllByOwnerIdOrderByEffectiveFromAsc(ownerId);

        if (timeline.isEmpty()) {
            HydrationGoal first = goals.save(new HydrationGoal(ownerId, today, input.targetMl()));
            timeline = List.of(first);
        } else {
            LocalDate tomorrow = today.plusDays(1);
            List<HydrationGoal> obsolete = timeline.stream()
                    .filter(g -> g.effectiveFrom().isAfter(tomorrow))
                    .toList();
            List<HydrationGoal> kept = timeline;
            if (!obsolete.isEmpty()) {
                goals.deleteAll(obsolete);
                goals.flush();
                kept = timeline.stream()
                        .filter(g -> !g.effectiveFrom().isAfter(tomorrow))
                        .toList();
            }

            HydrationGoal scheduledTomorrow = kept.stream()
                    .filter(g -> g.effectiveFrom().equals(tomorrow))
                    .findFirst()
                    .orElse(null);
            HydrationGoal activeToday = applicableGoal(today, kept);

            if (activeToday == null) {
                // Caso extremo: havia apenas um registro futuro (sem meta vigente hoje).
                if (scheduledTomorrow != null) {
                    goals.delete(scheduledTomorrow);
                    goals.flush();
                }
                HydrationGoal created = goals.save(new HydrationGoal(ownerId, today, input.targetMl()));
                timeline = List.of(created);
            } else if (activeToday.targetMl() == input.targetMl()) {
                // Voltou para o valor já vigente hoje: remove agendamento redundante para amanhã.
                if (scheduledTomorrow != null) {
                    goals.delete(scheduledTomorrow);
                    goals.flush();
                }
                timeline = kept.stream().filter(g -> !g.effectiveFrom().equals(tomorrow)).toList();
            } else if (scheduledTomorrow != null) {
                scheduledTomorrow.targetMl(input.targetMl());
                timeline = kept;
            } else {
                HydrationGoal created = goals.save(new HydrationGoal(ownerId, tomorrow, input.targetMl()));
                List<HydrationGoal> updated = new ArrayList<>(kept);
                updated.add(created);
                timeline = updated;
            }
        }

        List<HydrationEntry> todayEntries = entries.findAllByOwnerIdAndEntryDateOrderByIdAsc(ownerId, today);
        return buildDayView(today, today, timeline, todayEntries);
    }

    @Transactional
    HydrationEntryView addEntry(long ownerId, HydrationEntryInput input) {
        LocalDate today = LocalDate.now(clock);
        validateEntryDate(input.date(), today);
        HydrationEntry saved = entries.save(
                new HydrationEntry(ownerId, input.date(), input.amountMl(), clock.instant()));
        return saved.view();
    }

    @Transactional
    HydrationEntryView updateEntry(long ownerId, long id, HydrationEntryInput input) {
        HydrationEntry entry = entries.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro de água não encontrado."));
        LocalDate today = LocalDate.now(clock);
        validateEntryDate(input.date(), today);
        entry.update(input.date(), input.amountMl());
        return entry.view();
    }

    @Transactional
    void deleteEntry(long ownerId, long id) {
        HydrationEntry entry = entries.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro de água não encontrado."));
        entries.delete(entry);
    }

    @Transactional(readOnly = true)
    public List<HydrationHistoryDay> history(long ownerId, LocalDate requestedFrom, LocalDate requestedTo) {
        LocalDate today = LocalDate.now(clock);
        LocalDate to = requestedTo == null ? today : requestedTo;
        LocalDate from = requestedFrom == null ? to.minusDays(HISTORY_DEFAULT_DAYS - 1) : requestedFrom;
        if (to.isAfter(today) || from.isAfter(to) || ChronoUnit.DAYS.between(from, to) >= HISTORY_MAX_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Informe um período até hoje, com no máximo 366 dias.");
        }
        List<HydrationGoal> timeline = goals.findAllByOwnerIdOrderByEffectiveFromAsc(ownerId);
        Map<LocalDate, List<HydrationEntry>> byDate = entries
                .findAllByOwnerIdAndEntryDateBetweenOrderByEntryDateDescIdDesc(ownerId, from, to).stream()
                .collect(Collectors.groupingBy(HydrationEntry::entryDate));

        List<HydrationHistoryDay> days = new ArrayList<>();
        for (LocalDate day = to; !day.isBefore(from); day = day.minusDays(1)) {
            List<HydrationEntry> dayEntries = byDate.getOrDefault(day, List.of());
            int consumed = dayEntries.stream().mapToInt(HydrationEntry::amountMl).sum();
            HydrationGoal goal = applicableGoal(day, timeline);
            Integer target = goal == null ? null : goal.targetMl();
            days.add(new HydrationHistoryDay(day, consumed, target, percentage(consumed, target), dayEntries.size()));
        }
        return days;
    }

    @Transactional(readOnly = true)
    public Streaks.Summary streaks(long ownerId) {
        LocalDate today = LocalDate.now(clock);
        List<HydrationGoal> timeline = goals.findAllByOwnerIdOrderByEffectiveFromAsc(ownerId);
        Streaks streaks = new Streaks();
        if (timeline.isEmpty() || timeline.getFirst().effectiveFrom().isAfter(today)) {
            return streaks.summary();
        }
        LocalDate first = timeline.getFirst().effectiveFrom();
        Map<LocalDate, Long> consumed = entries.findAllByOwnerIdAndEntryDateBetweenOrderByEntryDateDescIdDesc(
                        ownerId, first, today).stream()
                .collect(Collectors.groupingBy(HydrationEntry::entryDate, Collectors.summingLong(HydrationEntry::amountMl)));
        int targetIndex = 0;
        for (LocalDate date = first; !date.isAfter(today); date = date.plusDays(1)) {
            if (targetIndex + 1 < timeline.size() && timeline.get(targetIndex + 1).effectiveFrom().equals(date)) {
                targetIndex++;
            }
            boolean reached = consumed.getOrDefault(date, 0L) >= timeline.get(targetIndex).targetMl();
            streaks.record(reached, date.isBefore(today));
        }
        return streaks.summary();
    }

    @Transactional(readOnly = true)
    public boolean canReflect(long ownerId, LocalDate date) {
        if (!date.isBefore(LocalDate.now(clock))) {
            return false;
        }
        HydrationGoal goal = applicableGoal(date, goals.findAllByOwnerIdOrderByEffectiveFromAsc(ownerId));
        return goal != null && entries.findAllByOwnerIdAndEntryDateOrderByIdAsc(ownerId, date).stream()
                .mapToLong(HydrationEntry::amountMl).sum() < goal.targetMl();
    }

    private HydrationDayView buildDayView(LocalDate date, LocalDate today, List<HydrationGoal> timeline,
                                          List<HydrationEntry> dayEntries) {
        int consumed = dayEntries.stream().mapToInt(HydrationEntry::amountMl).sum();
        HydrationGoal activeForDate = applicableGoal(date, timeline);
        Integer targetMl = activeForDate == null ? null : activeForDate.targetMl();

        HydrationGoal latest = timeline.stream()
                .max(Comparator.comparing(HydrationGoal::effectiveFrom))
                .orElse(null);
        Integer configuredTargetMl = latest == null ? null : latest.targetMl();
        Integer scheduledTargetMl = null;
        LocalDate scheduledEffectiveFrom = null;
        if (latest != null && latest.effectiveFrom().isAfter(today)) {
            scheduledTargetMl = latest.targetMl();
            scheduledEffectiveFrom = latest.effectiveFrom();
        }

        return new HydrationDayView(
                date,
                today,
                consumed,
                targetMl,
                percentage(consumed, targetMl),
                configuredTargetMl,
                scheduledTargetMl,
                scheduledEffectiveFrom,
                dayEntries.stream().map(HydrationEntry::view).toList()
        );
    }

    private static HydrationGoal applicableGoal(LocalDate date, List<HydrationGoal> timeline) {
        return timeline.stream()
                .filter(g -> !g.effectiveFrom().isAfter(date))
                .max(Comparator.comparing(HydrationGoal::effectiveFrom))
                .orElse(null);
    }

    private static BigDecimal percentage(int consumedMl, Integer targetMl) {
        if (targetMl == null || targetMl <= 0) {
            return null;
        }
        if (consumedMl <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(consumedMl)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(targetMl), 1, RoundingMode.HALF_UP);
    }

    private static void validateEntryDate(LocalDate date, LocalDate today) {
        if (date.isAfter(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Não é possível registrar consumo de água em uma data futura.");
        }
        if (date.isBefore(today.minusDays(PAST_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
        }
    }
}
