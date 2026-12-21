package br.com.kairos.progress;

import br.com.kairos.goal.GoalService;
import br.com.kairos.habit.RoutineService;
import br.com.kairos.hydration.HydrationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
class ActivityInsights {
    private final RoutineService routine;
    private final GoalService goals;
    private final HydrationService hydration;
    private final ReflectionRepository reflections;

    ActivityInsights(RoutineService routine, GoalService goals, HydrationService hydration,
                     ReflectionRepository reflections) {
        this.routine = routine;
        this.goals = goals;
        this.hydration = hydration;
        this.reflections = reflections;
    }

    @Transactional(readOnly = true)
    Insights get(long ownerId, ReflectionKind kind, long subjectId) {
        validateSubject(kind, subjectId);
        Streaks.Summary streaks = switch (kind) {
            case HABIT -> routine.streaks(ownerId, subjectId);
            case GOAL -> goals.streaks(ownerId, subjectId);
            case HYDRATION -> hydration.streaks(ownerId);
        };
        var notes = reflections.findAllByOwnerIdAndKindAndSubjectIdOrderByPeriodStartDesc(ownerId, kind, subjectId)
                .stream().map(ActivityReflection::view).toList();
        return new Insights(streaks, notes);
    }

    @Transactional
    ActivityReflection.View save(long ownerId, ReflectionKind kind, long subjectId, LocalDate date,
                                 ReflectionReason reason, String details) {
        validateSubject(kind, subjectId);
        ActivityReflection note = reflections.findByOwnerIdAndKindAndSubjectIdAndPeriodStart(ownerId, kind, subjectId, date)
                .orElseGet(() -> newNote(ownerId, kind, subjectId, date));
        note.change(reason, details);
        return reflections.save(note).view();
    }

    @Transactional
    void delete(long ownerId, ReflectionKind kind, long subjectId, LocalDate date) {
        validateSubject(kind, subjectId);
        ActivityReflection note = reflections.findByOwnerIdAndKindAndSubjectIdAndPeriodStart(ownerId, kind, subjectId, date)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Anotação não encontrada."));
        reflections.delete(note);
    }

    private ActivityReflection newNote(long ownerId, ReflectionKind kind, long subjectId, LocalDate date) {
        boolean allowed = switch (kind) {
            case HABIT -> routine.canReflect(ownerId, subjectId, date);
            case GOAL -> goals.canReflect(ownerId, subjectId, date);
            case HYDRATION -> hydration.canReflect(ownerId, date);
        };
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Registre anotações em ocorrências programadas ou períodos encerrados sem realização.");
        }
        return new ActivityReflection(ownerId, kind, subjectId, date);
    }

    private static void validateSubject(ReflectionKind kind, long subjectId) {
        if (kind == ReflectionKind.HYDRATION ? subjectId != 0 : subjectId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Atividade inválida.");
        }
    }

    record Insights(Streaks.Summary streaks, List<ActivityReflection.View> notes) {
    }
}
