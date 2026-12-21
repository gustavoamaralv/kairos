package br.com.kairos.habit;

import java.time.DayOfWeek;
import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;

/** Máscara de dias da semana: bit 0 = segunda-feira (ISO 1) ... bit 6 = domingo (ISO 7). */
final class Weekdays {
    static final int ALL = 0b1111111;

    private Weekdays() {
    }

    static int mask(Collection<Integer> isoDays) {
        int mask = 0;
        for (int day : isoDays) {
            mask |= 1 << (day - 1);
        }
        return mask;
    }

    static boolean includes(int mask, DayOfWeek day) {
        return (mask & (1 << (day.getValue() - 1))) != 0;
    }

    static List<Integer> days(int mask) {
        return IntStream.rangeClosed(1, 7).filter(day -> (mask & (1 << (day - 1))) != 0).boxed().toList();
    }
}
