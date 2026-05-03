package com.comsigan.timetable.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "timetable_slots")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TimetableSlot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "timetable_id")
    private Timetable timetable;

    private Integer grade;
    private Integer classNumber;
    private Integer dayOfWeek; // 1: Mon, 5: Fri
    private Integer period;

    private Long teacherId;
    private String teacherName;
    private String subjectName;
    private String classroom;

    private Boolean isChanged;
}
