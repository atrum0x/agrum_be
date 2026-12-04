package com.atrum.agrum.estate;

/**
 * Error messages from Site Basic Data (FSD v2.8 section 2.3 D), keyed by validation id.
 * SB-10 (one default field per division) is applied by clearing the other defaults.
 * SB-14 (Edit permission) is the endpoint grant.
 */
public final class SiteMessages {

    public static final String SB_01_SITE_CODE = "Please enter the Site Code.";
    public static final String SB_02_SITE_EXISTS = "Site Code already exists. Please enter a different code.";
    public static final String SB_03_SITE_NAME = "Please enter the Site Name.";
    public static final String SB_07_MAX_TRANSACTIONS = "Maximum Weight Transactions must be a whole number of 1 or more.";
    public static final String SB_09_FIELD_EXISTS = "This Field already exists for this site.";
    public static final String SB_11_WORK_TYPE_EXISTS = "This Work Type already exists for this site.";
    public static final String SB_12_IN_USE = "This item is in use and cannot be changed or removed.";
    public static final String SB_13_WEIGHED_TODAY = "Weighing has already been recorded today for this work type.";
    public static final String SB_15_DIVISION_EXISTS = "This Division already exists for this site.";
    public static final String SB_16_WORK_TYPE_ID_EXISTS = "This Work Type ID already exists for this site.";
    public static final String SB_17_DIVISION_HAS_FIELDS = "Remove the fields of this division first.";
    public static final String SB_18_DIVISION_VARIANCE = "Please enter a valid variance percentage (for example 2 or -2).";
    public static final String SB_19_BACKDATE_WEIGHED = "Backdate Attendance is allowed only for work types that are not weighed.";
    public static final String SB_20_DAY_FULL_NORM = "Full-Day Norm for Day Calculation must be greater than 0.";
    public static final String SB_21_OW_FULL_NORM = "Full-Day Norm for Overweight Calculation must be greater than 0.";
    public static final String SB_22_OW_HALF_NORM =
            "Half-Day Norm for Overweight Calculation cannot be greater than the Full-Day Norm for Overweight Calculation.";

    private SiteMessages() {}
}
