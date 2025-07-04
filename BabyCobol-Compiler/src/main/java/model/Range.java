package model;

public class Range {
    public final Comparable low;
    public final Comparable high;

    public Range(Comparable low, Comparable high) {
        this.low = low;
        this.high = high;
    }

    public boolean contains(Comparable value) {
        return low.compareTo(value) <= 0 && high.compareTo(value) >= 0;
    }
}
