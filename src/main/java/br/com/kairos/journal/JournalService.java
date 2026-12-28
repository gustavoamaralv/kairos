package br.com.kairos.journal;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Service
public class JournalService {
    private static final int LOOKBACK_DAYS = 730;
    private static final int MAX_RANGE_DAYS = 366;

    private final DailyCheckinRepository checkins;
    private final WeeklyReviewRepository reviews;
    private final Clock clock;

    JournalService(DailyCheckinRepository checkins, WeeklyReviewRepository reviews, Clock clock) {
        this.checkins = checkins;
        this.reviews = reviews;
        this.clock = clock;
    }

    public record CheckinInput(
            @Min(1) @Max(5) Integer mood,
            @Min(1) @Max(5) Integer energy,
            @Pattern(regexp = "[^\\x00]*", message = "A nota contém um caractere inválido.")
            @Size(max = 1000) String note,
            @Pattern(regexp = "[^\\x00]*", message = "Os destaques contêm um caractere inválido.")
            @Size(max = 500) String highlights,
            @Pattern(regexp = "[^\\x00]*", message = "Os ajustes contêm um caractere inválido.")
            @Size(max = 500) String adjustments) {
    }

    public record WeeklyReviewInput(
            @Pattern(regexp = "[^\\x00]*", message = "As vitórias contêm um caractere inválido.")
            @Size(max = 1000) String wins,
            @Pattern(regexp = "[^\\x00]*", message = "Os obstáculos contêm um caractere inválido.")
            @Size(max = 1000) String obstacles,
            @Pattern(regexp = "[^\\x00]*", message = "Os ajustes de metas contêm um caractere inválido.")
            @Size(max = 1000) String goalAdjustments) {
    }

    @Transactional(readOnly = true)
    public List<DailyCheckinView> checkinsInRange(long ownerId, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock);
        LocalDate end = to == null ? today : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        if (end.isAfter(today) || start.isAfter(end) || start.isBefore(today.minusDays(LOOKBACK_DAYS))
                || ChronoUnit.DAYS.between(start, end) >= MAX_RANGE_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Informe um período válido até hoje, com no máximo 366 dias.");
        }
        return checkins.findAllByOwnerIdAndEntryDateBetweenOrderByEntryDateDesc(ownerId, start, end)
                .stream().map(DailyCheckin::view).toList();
    }

    @Transactional(readOnly = true)
    public DailyCheckinView checkinForDate(long ownerId, LocalDate date) {
        LocalDate target = validateCheckinDate(date);
        return checkins.findByOwnerIdAndEntryDate(ownerId, target)
                .map(DailyCheckin::view)
                .orElseGet(() -> new DailyCheckinView(target, null, null, null, null, null, null));
    }

    @Transactional
    public DailyCheckinView saveCheckin(long ownerId, LocalDate date, CheckinInput input) {
        LocalDate target = validateCheckinDate(date);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        DailyCheckin entity = checkins.findByOwnerIdAndEntryDate(ownerId, target)
                .orElseGet(() -> new DailyCheckin(ownerId, target, now));
        entity.update(input.mood(), input.energy(), input.note(), input.highlights(), input.adjustments(), now);
        if (entity.isEmpty()) {
            checkins.findByOwnerIdAndEntryDate(ownerId, target).ifPresent(checkins::delete);
            return new DailyCheckinView(target, null, null, null, null, null, null);
        }
        return checkins.save(entity).view();
    }

    @Transactional
    public void deleteCheckin(long ownerId, LocalDate date) {
        LocalDate target = validateCheckinDate(date);
        checkins.findByOwnerIdAndEntryDate(ownerId, target).ifPresent(checkins::delete);
    }

    @Transactional(readOnly = true)
    public List<WeeklyReviewView> recentReviews(long ownerId) {
        return reviews.findTop12ByOwnerIdOrderByWeekStartDesc(ownerId).stream()
                .map(WeeklyReview::view).toList();
    }

    @Transactional(readOnly = true)
    public WeeklyReviewView reviewForWeek(long ownerId, LocalDate anyDateInWeek) {
        LocalDate weekStart = normalizeWeekStart(anyDateInWeek);
        return reviews.findByOwnerIdAndWeekStart(ownerId, weekStart)
                .map(WeeklyReview::view)
                .orElseGet(() -> new WeeklyReviewView(weekStart, weekStart.plusDays(6), null, null, null, null));
    }

    @Transactional
    public WeeklyReviewView saveWeeklyReview(long ownerId, LocalDate anyDateInWeek, WeeklyReviewInput input) {
        LocalDate weekStart = normalizeWeekStart(anyDateInWeek);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        WeeklyReview entity = reviews.findByOwnerIdAndWeekStart(ownerId, weekStart)
                .orElseGet(() -> new WeeklyReview(ownerId, weekStart, now));
        entity.update(input.wins(), input.obstacles(), input.goalAdjustments(), now);
        if (entity.isEmpty()) {
            reviews.findByOwnerIdAndWeekStart(ownerId, weekStart).ifPresent(reviews::delete);
            return new WeeklyReviewView(weekStart, weekStart.plusDays(6), null, null, null, null);
        }
        return reviews.save(entity).view();
    }

    private LocalDate validateCheckinDate(LocalDate date) {
        LocalDate today = LocalDate.now(clock);
        LocalDate target = date == null ? today : date;
        if (target.isAfter(today) || target.isBefore(today.minusDays(LOOKBACK_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O diário aceita datas até hoje, nos últimos 730 dias.");
        }
        return target;
    }

    private LocalDate normalizeWeekStart(LocalDate date) {
        LocalDate today = LocalDate.now(clock);
        LocalDate target = date == null ? today : date;
        LocalDate currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekStart = target.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (weekStart.isAfter(currentWeekStart) || weekStart.isBefore(today.minusDays(LOOKBACK_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A revisão semanal aceita semanas até a semana atual.");
        }
        return weekStart;
    }
}
