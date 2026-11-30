package com.n3h4a.trustscore.pricing;

/**
 * The attributes of a car that drive its resale price.
 *
 * @param make         brand, e.g. "Maruti"
 * @param model        model name without the brand, e.g. "Swift"
 * @param year         manufacturing year
 * @param kmDriven     odometer reading in km
 * @param fuel         Petrol, Diesel, CNG, LPG or Electric
 * @param transmission Manual or Automatic
 * @param sellerType   Individual, Dealer or Trustmark Dealer
 * @param owners       number of previous owners
 */
public record CarSpec(
        String make,
        String model,
        int year,
        long kmDriven,
        String fuel,
        String transmission,
        String sellerType,
        OwnerCount owners) {

    /** Key used to group comparable cars: brand plus the first word of the model. */
    public String modelKey() {
        String firstModelWord = model.trim().split("\\s+")[0];
        return normalise(make) + " " + normalise(firstModelWord);
    }

    public String makeKey() {
        return normalise(make);
    }

    static String normalise(String value) {
        return value.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
