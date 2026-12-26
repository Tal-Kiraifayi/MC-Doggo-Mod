package dev.dogbreeds.core;

/**
 * The percentile rolls behind a dog's assignment. These are the current values recorded in
 * ADR 0007, unconfirmed until playtesting; changing one needs the owner's decision.
 */
public final class RollThresholds {
    /** Percentile rolls are drawn from 1 to 100 inclusive. */
    public static final int MIN_ROLL = 1;
    public static final int MAX_ROLL = 100;

    /** A roll of this value or lower makes an All American Dog (3%). */
    public static final int ALL_AMERICAN_DOG_MAX_ROLL = 3;

    /** Role rolls: below 60 Companion, 60 to 90 Service, 91 and above Working. */
    public static final int SERVICE_MIN_ROLL = 60;
    public static final int WORKING_MIN_ROLL = 91;

    private RollThresholds() {}

    /** Exclusive upper bound for {@code RandomGenerator.nextInt(origin, bound)}. */
    public static int rollBound() {
        return MAX_ROLL + 1;
    }

    public static boolean isAllAmericanDog(int roll) {
        return roll <= ALL_AMERICAN_DOG_MAX_ROLL;
    }
}
