package com.n3h4a.trustscore.checks;

/**
 * Formats amounts the Indian way: ₹3,50,000 and ₹1,25,00,000. The JDK's number formats only support
 * a single grouping size, so the lakh/crore grouping is done by hand.
 */
final class Rupees {

    private Rupees() {
    }

    static String format(long amount) {
        String sign = amount < 0 ? "-" : "";
        String digits = Long.toString(Math.abs(amount));
        if (digits.length() <= 3) {
            return sign + "₹" + digits;
        }
        String lastThree = digits.substring(digits.length() - 3);
        String rest = digits.substring(0, digits.length() - 3);
        StringBuilder grouped = new StringBuilder();
        int firstGroup = rest.length() % 2 == 0 ? 2 : 1;
        grouped.append(rest, 0, firstGroup);
        for (int i = firstGroup; i < rest.length(); i += 2) {
            grouped.append(',').append(rest, i, i + 2);
        }
        return sign + "₹" + grouped + "," + lastThree;
    }
}
