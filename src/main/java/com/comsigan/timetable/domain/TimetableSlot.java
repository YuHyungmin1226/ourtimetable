package com.comsigan.timetable.domain;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Table(name = "timetable_slots", uniqueConstraints = @UniqueConstraint(
        name = "uk_timetable_slot_position",
        columnNames = {"timetable_id", "grade", "class_number", "day_of_week", "period", "is_cancelled"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TimetableSlot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @ManyToOne
    @JoinColumn(name = "timetable_id")
    @JsonIgnore
    private Timetable timetable;

    @NotNull @Min(1) @Max(12)
    private Integer grade;
    @NotNull @Min(1) @Max(100)
    private Integer classNumber;
    @NotNull @Min(1) @Max(5)
    private Integer dayOfWeek; // 1: Mon, 5: Fri
    @NotNull @Min(1) @Max(12)
    private Integer period;

    private Long teacherId;
    @NotBlank @Size(max = 100)
    private String teacherName;
    @NotBlank @Size(max = 100)
    private String subjectName;
    private String classroom;

    private Boolean isChanged;

    @Builder.Default
    @Column(nullable = false)
    private Boolean isCancelled = false;
}
