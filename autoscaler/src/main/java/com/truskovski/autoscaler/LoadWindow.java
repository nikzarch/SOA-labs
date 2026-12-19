package com.truskovski.autoscaler;

final class LoadWindow {
    enum Decision { START, HOLD, STOP }

    private final Settings settings;
    private long previous = -1;
    private long sampledAt;
    private double highSeconds;
    private double lowSeconds;
    private double rate;

    LoadWindow(Settings settings) {
        this.settings = settings;
    }

    void reset() {
        previous = -1;
        highSeconds = lowSeconds = rate = 0;
    }

    double rate() {
        return rate;
    }

    Decision sample(long total, long nanos, int active) {
        double elapsed = (nanos - sampledAt) / 1e9;
        if (previous < 0 || total < previous || elapsed <= 0 || elapsed > settings.poll() * 3.0) {
            reset();
        } else {
            rate = (total - previous) / elapsed;
            highSeconds = rate >= (double) settings.high() * active ? highSeconds + elapsed : 0;
            lowSeconds = rate <= (double) settings.low() * Math.max(1, active - 1) ? lowSeconds + elapsed : 0;
        }
        sampledAt = nanos;
        previous = total;
        if (highSeconds >= settings.upSeconds()) {
            return Decision.START;
        }
        return lowSeconds >= settings.downSeconds() ? Decision.STOP : Decision.HOLD;
    }
}
