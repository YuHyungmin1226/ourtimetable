package com.comsigan.timetable.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "timetables")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Timetable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long schoolId;
    private Integer academicYear;
    private Integer semester;

    @Enumerated(EnumType.STRING)
    private TimetableStatus status; // DRAFT, PUBLISHED, ARCHIVED

    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;

    public enum TimetableStatus {
        DRAFT, PUBLISHED, ARCHIVED
    }
}
