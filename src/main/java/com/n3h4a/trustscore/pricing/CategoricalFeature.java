package com.n3h4a.trustscore.pricing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * One-hot encoding for a text column. Categories seen fewer than {@code minCount} times are dropped,
 * and the most common category is the baseline (encoded as all zeros) so the columns stay independent.
 */
final class CategoricalFeature {

    private final String baseline;
    private final List<String> columns;

    private CategoricalFeature(String baseline, List<String> columns) {
        this.baseline = baseline;
        this.columns = columns;
    }

    static <T> CategoricalFeature fit(List<T> rows, Function<T, String> value, int minCount) {
        Map<String, Long> counts = rows.stream()
                .map(value)
                .map(CarSpec::normalise)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        String baseline = counts.entrySet().stream()
                .max(Map.Entry.<String, Long>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .orElseThrow();
        List<String> columns = new ArrayList<>(counts.entrySet().stream()
                .filter(entry -> entry.getValue() >= minCount)
                .map(Map.Entry::getKey)
                .filter(category -> !category.equals(baseline))
                .sorted(Comparator.naturalOrder())
                .toList());
        return new CategoricalFeature(baseline, Collections.unmodifiableList(columns));
    }

    /** The encoding as plain data, so another implementation (the static demo) can reproduce it. */
    PriceModel.CategoricalParams params() {
        return new PriceModel.CategoricalParams(baseline, columns);
    }

    int width() {
        return columns.size();
    }

    boolean knows(String category) {
        String normalised = CarSpec.normalise(category);
        return normalised.equals(baseline) || columns.contains(normalised);
    }

    void encode(String category, double[] target, int offset) {
        int index = columns.indexOf(CarSpec.normalise(category));
        if (index >= 0) {
            target[offset + index] = 1.0;
        }
    }
}
