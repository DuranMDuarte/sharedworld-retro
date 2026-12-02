package link.sharedworld.progress;

import link.sharedworld.text.Component;

public final class SharedWorldProgressState {
    private final Component title;
    private final Component label;
    private final String phase;
    private final ProgressMode mode;
    private final Double targetFraction;
    private final Double displayedFraction;
    private final Double lastStableFraction;
    private final Long bytesDone;
    private final Long bytesTotal;

    public Component title() {
        return this.title;
    }

    public Component label() {
        return this.label;
    }

    public String phase() {
        return this.phase;
    }

    public ProgressMode mode() {
        return this.mode;
    }

    public Double targetFraction() {
        return this.targetFraction;
    }

    public Double displayedFraction() {
        return this.displayedFraction;
    }

    public Double lastStableFraction() {
        return this.lastStableFraction;
    }

    public Long bytesDone() {
        return this.bytesDone;
    }

    public Long bytesTotal() {
        return this.bytesTotal;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        SharedWorldProgressState other = (SharedWorldProgressState) o;
        return java.util.Objects.equals(this.title, other.title) && java.util.Objects.equals(this.label, other.label) && java.util.Objects.equals(this.phase, other.phase) && java.util.Objects.equals(this.mode, other.mode) && java.util.Objects.equals(this.targetFraction, other.targetFraction) && java.util.Objects.equals(this.displayedFraction, other.displayedFraction) && java.util.Objects.equals(this.lastStableFraction, other.lastStableFraction) && java.util.Objects.equals(this.bytesDone, other.bytesDone) && java.util.Objects.equals(this.bytesTotal, other.bytesTotal);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(this.title, this.label, this.phase, this.mode, this.targetFraction, this.displayedFraction, this.lastStableFraction, this.bytesDone, this.bytesTotal);
    }

    @Override
    public String toString() {
        return "SharedWorldProgressState[" + "title=" + this.title + ", " + "label=" + this.label + ", " + "phase=" + this.phase + ", " + "mode=" + this.mode + ", " + "targetFraction=" + this.targetFraction + ", " + "displayedFraction=" + this.displayedFraction + ", " + "lastStableFraction=" + this.lastStableFraction + ", " + "bytesDone=" + this.bytesDone + ", " + "bytesTotal=" + this.bytesTotal + "]";
    }

    public SharedWorldProgressState(Component title, Component label, String phase, ProgressMode mode, Double targetFraction, Double displayedFraction, Double lastStableFraction, Long bytesDone, Long bytesTotal) {
        targetFraction = clamp(targetFraction);
        displayedFraction = clamp(displayedFraction);
        lastStableFraction = clamp(lastStableFraction);
    
        this.title = title;
        this.label = label;
        this.phase = phase;
        this.mode = mode;
        this.targetFraction = targetFraction;
        this.displayedFraction = displayedFraction;
        this.lastStableFraction = lastStableFraction;
        this.bytesDone = bytesDone;
        this.bytesTotal = bytesTotal;
    }

    public static SharedWorldProgressState determinate(
            Component title,
            Component label,
            String phase,
            double targetFraction,
            SharedWorldProgressState previous,
            Long bytesDone,
            Long bytesTotal
    ) {
        double clampedTarget = clamp(targetFraction);
        return new SharedWorldProgressState(
                title,
                label,
                phase,
                ProgressMode.DETERMINATE,
                clampedTarget,
                clampedTarget,
                clampedTarget,
                bytesDone,
                bytesTotal
        );
    }

    public static SharedWorldProgressState indeterminate(
            Component title,
            Component label,
            String phase,
            SharedWorldProgressState previous
    ) {
        return new SharedWorldProgressState(
                title,
                label,
                phase,
                ProgressMode.INDETERMINATE,
                null,
                previous == null ? null : previous.displayedFraction,
                previous == null ? null : (previous.lastStableFraction != null ? previous.lastStableFraction : previous.displayedFraction),
                null,
                null
        );
    }

    private static Double clamp(Double value) {
        if (value == null) {
            return null;
        }
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private static double clamp(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    public enum ProgressMode {
        DETERMINATE,
        INDETERMINATE
    }
}
