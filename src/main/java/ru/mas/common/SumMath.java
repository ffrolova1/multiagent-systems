package ru.mas.common;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Арифметика задачи «сумма целых чисел от A до B включительно».
 */
public final class SumMath {

    private SumMath() {
    }

    public static long rangeSum(int a, int b) {
        long low = Math.min(a, b);
        long high = Math.max(a, b);
        long count = high - low + 1;
        return count * (low + high) / 2;
    }

    public static int low(int a, int b) {
        return Math.min(a, b);
    }

    public static int high(int a, int b) {
        return Math.max(a, b);
    }

    /**
     * Делит диапазон [a; b] на {@code parts} максимально равных частей.
     *
     * <p>Если чисел меньше, чем частей, возвращается столько частей, сколько
     * есть чисел (пустые диапазоны не создаются).</p>
     */
    public static List<Range> split(int a, int b, int parts) {
        int low = low(a, b);
        int high = high(a, b);
        int total = high - low + 1;
        int count = Math.max(1, Math.min(parts, total));

        int base = total / count;
        int remainder = total % count;

        List<Range> result = new ArrayList<>(count);
        int start = low;
        for (int i = 0; i < count; i++) {
            int size = base + (i < remainder ? 1 : 0);
            int end = start + size - 1;
            result.add(new Range(start, end));
            start = end + 1;
        }
        return Collections.unmodifiableList(result);
    }

    public static final class Range {
        private final int from;
        private final int to;

        public Range(int from, int to) {
            this.from = from;
            this.to = to;
        }

        public int from() {
            return from;
        }

        public int to() {
            return to;
        }

        public long sum() {
            return rangeSum(from, to);
        }

        @Override
        public String toString() {
            return "[" + from + ";" + to + "]";
        }
    }
}
