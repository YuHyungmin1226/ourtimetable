package com.comsigan.timetable.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "timetable_changes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TimetableChange {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @ManyToOne
    @JoinColumn(name = "timetable_id")
    private Timetable timetable;

    private LocalDate targetDate;
    private Long slotId;
    private Long relatedSlotId;
    private Integer grade;
    private Integer classNumber;
    private Integer dayOfWeek;
    private Integer period;

    @Enumerated(EnumType.STRING)
    private ChangeType changeType; // SWAP, MOVE, MAKEUP, CANCEL

    private Long originalTeacherId;
    private String originalTeacherName;
    private String originalSubjectName;

    private Long newTeacherId;
    private String newTeacherName;
    private String newSubjectName;

    private String reason;
    private LocalDateTime createdAt;
    private Long createdBy;

    @Enumerated(EnumType.STRING)
    private ChangeStatus status; // ACTIVE, CANCELLED

    public enum ChangeType {
        ADD, SWAP, MOVE, MAKEUP, CANCEL, MODIFY
    }

    public enum ChangeStatus {
        ACTIVE, CANCELLED
    }
}
