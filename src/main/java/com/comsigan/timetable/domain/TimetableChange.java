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

    @ManyToOne
    @JoinColumn(name = "timetable_id")
    private Timetable timetable;

    private LocalDate targetDate;
    private Integer grade;
    private Integer classNumber;
    private Integer period;

    @Enumerated(EnumType.STRING)
    private ChangeType changeType; // SWAP, MOVE, MAKEUP, CANCEL

    private Long originalTeacherId;
    private String originalSubjectName;

    private Long newTeacherId;
    private String newSubjectName;

    private String reason;
    private LocalDateTime createdAt;
    private Long createdBy;

    @Enumerated(EnumType.STRING)
    private ChangeStatus status; // ACTIVE, CANCELLED

    public enum ChangeType {
        SWAP, MOVE, MAKEUP, CANCEL, MODIFY
    }

    public enum ChangeStatus {
        ACTIVE, CANCELLED
    }
}
