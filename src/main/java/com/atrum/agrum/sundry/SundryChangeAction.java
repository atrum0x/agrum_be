package com.atrum.agrum.sundry;

public enum SundryChangeAction {
    // A user changed the Day (SR-03)
    CHANGE_DAY,
    // Correct Attendance changed the attendance to another work type that is not weighed, or changed its
    // site, division, field or category
    UPDATED,
    // Correct Attendance changed the attendance to a weighed work type, or the attendance was deleted
    REMOVED
}
