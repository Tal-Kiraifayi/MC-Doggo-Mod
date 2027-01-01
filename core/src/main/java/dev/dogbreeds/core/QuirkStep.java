package dev.dogbreeds.core;

/** One thing that a dog does during a quirk. */
interface QuirkStep {
    /** @param age 0 in the step's first tick */
    Progress tick(QuirkDog dog, QuirkDog.Owner owner, int age);

    default void cutShort(QuirkDog dog) {}

    /** GIVES_UP ends the whole quirk. */
    enum Progress { GOES_ON, DONE, GIVES_UP }
}
