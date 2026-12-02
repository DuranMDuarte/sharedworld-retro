package link.sharedworld.sync;

public final class WorldSyncProgress {
    private final String stage;
    private final double fraction;
    private final Long bytesDone;
    private final Long bytesTotal;
    private final String detailLine;

    public WorldSyncProgress(String stage, double fraction, Long bytesDone, Long bytesTotal, String detailLine) {
        this.stage = stage;
        this.fraction = fraction;
        this.bytesDone = bytesDone;
        this.bytesTotal = bytesTotal;
        this.detailLine = detailLine;
    }

    public String stage() {
        return this.stage;
    }

    public double fraction() {
        return this.fraction;
    }

    public Long bytesDone() {
        return this.bytesDone;
    }

    public Long bytesTotal() {
        return this.bytesTotal;
    }

    public String detailLine() {
        return this.detailLine;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        WorldSyncProgress other = (WorldSyncProgress) o;
        return java.util.Objects.equals(this.stage, other.stage) && Double.compare(this.fraction, other.fraction) == 0 && java.util.Objects.equals(this.bytesDone, other.bytesDone) && java.util.Objects.equals(this.bytesTotal, other.bytesTotal) && java.util.Objects.equals(this.detailLine, other.detailLine);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(this.stage, this.fraction, this.bytesDone, this.bytesTotal, this.detailLine);
    }

    @Override
    public String toString() {
        return "WorldSyncProgress[" + "stage=" + this.stage + ", " + "fraction=" + this.fraction + ", " + "bytesDone=" + this.bytesDone + ", " + "bytesTotal=" + this.bytesTotal + ", " + "detailLine=" + this.detailLine + "]";
    }


}
