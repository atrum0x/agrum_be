package com.atrum.agrum.sundry;

import com.atrum.agrum.security.EstateSecuredEntity;
import com.atrum.agrum.user.AppUser;
import com.atrum.agrum.weight.DayClassification;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * History of a Sundry Record (FSD v2.8 2.11, 4.6): every Day change, and every update or removal caused
 * by Correct Attendance or Delete. sundry_id and attendance_id are plain values, so the history stays
 * after the record is removed. estate_id is the site at the time, for the estate filter.
 */
@Entity
@Table(
        name = "sundry_record_changes",
        indexes = {
                @Index(name = "idx_sundry_change_record", columnList = "sundry_id, changed_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class SundryRecordChange extends EstateSecuredEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "change_id")
    private Long id;

    @Column(name = "sundry_id", nullable = false, updatable = false)
    private Long sundryId;

    @Column(name = "attendance_id", nullable = false, updatable = false)
    private UUID attendanceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 15, updatable = false)
    private SundryChangeAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_day_type", length = 10, updatable = false)
    private DayClassification oldDayType;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_day_type", length = 10, updatable = false)
    private DayClassification newDayType;

    // Mandatory for CHANGE_DAY (SR-04); the correction's reason for UPDATED / REMOVED
    @Column(name = "change_reason", length = 300, updatable = false)
    private String changeReason;

    // What the attendance correction changed, e.g. "Work Type: WEEDING to PRUNING"
    @Column(name = "details", length = 500, updatable = false)
    private String details;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by", nullable = false, updatable = false)
    private AppUser changedBy;

    @CreationTimestamp
    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;
}
