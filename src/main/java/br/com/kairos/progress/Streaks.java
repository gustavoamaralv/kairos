package br.com.kairos.progress;

/** Acumula os períodos elegíveis em ordem cronológica. */
public final class Streaks {
    public record Summary(int current, int longest) {
    }

    private int current;
    private int longest;

    public void record(boolean achieved, boolean closed) {
        if (achieved) {
            current++;
            longest = Math.max(longest, current);
        } else if (closed) {
            current = 0;
        }
    }

    public Summary summary() {
        return new Summary(current, longest);
    }
}
