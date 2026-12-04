package com.atrum.agrum.sundry;

/**
 * Error messages from Sundry Records (FSD v2.8 section 2.11 D), keyed by validation id.
 * SR-02 is the estate filter; SR-03 (Change Day permission) is the endpoint grant.
 */
public final class SundryMessages {

    public static final String SR_01_DATES_REQUIRED = "Please enter Date From and Date To.";
    public static final String SR_01_DATES = "Date From cannot be later than Date To.";
    public static final String SR_04_REASON = "Please enter the reason for the change.";
    public static final String SR_05_SAME_DAY = "Please select a different Day.";
    public static final String DAY_REQUIRED = "Please select the Day.";
    public static final String NOT_FOUND = "Sundry record not found.";

    private SundryMessages() {}
}
