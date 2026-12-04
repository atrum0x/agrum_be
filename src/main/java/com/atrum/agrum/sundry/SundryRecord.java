package com.atrum.agrum.sundry;

import com.atrum.agrum.attendance.Attendance;
import com.atrum.agrum.security.EstateSecuredEntity;
import com.atrum.agrum.user.AppUser;
import com.atrum.agrum.weight.DayClassification;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Sundry Record (FSD v2.8 section 2.11, CR-04): one per attendance whose work type is not weighed,
 * created as Full Day. Site, worker, date, division, field, work type, category and Recorded By / At
 * are read from the attendance, so a correction is reflected without copying. estate_id is kept in
 * step with the attendance's working site so the estate filter applies (SR-02).
 */
@Entity
@Table(
        name = "sundry_records",
        indexes = {
                @Index(name = "idx_sundry_estate", columnList = "estate_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class SundryRecord extends EstateSecuredEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sundry_id")
    private Long id;

    // Written through attendanceId; one Sundry Record per attendance
    @Column(name = "attendance_id", nullable = false, unique = true, updatable = false)
    private UUID attendanceId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attendance_id", insertable = false, updatable = false)
    private Attendance attendance;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_type", nullable = false, length = 10)
    private DayClassification dayType = DayClassification.FULL_DAY;

    // Latest Day change; null if never changed
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by")
    private AppUser changedBy;

    @Column(name = "changed_at")
    private Instant changedAt;

    @Column(name = "change_reason", length = 300)
    private String changeReason;

    // SR-06
    @Version
    @Column(name = "row_version", nullable = false)
    private Integer rowVersion;
}
