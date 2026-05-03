package com.comsigan.timetable.repository;

import com.comsigan.timetable.domain.Timetable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface TimetableRepository extends JpaRepository<Timetable, Long> {
    Optional<Timetable> findBySchoolIdAndAcademicYearAndSemesterAndStatus(
            Long schoolId, Integer academicYear, Integer semester, Timetable.TimetableStatus status);
}
