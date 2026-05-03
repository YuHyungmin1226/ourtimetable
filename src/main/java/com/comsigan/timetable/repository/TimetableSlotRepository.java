package com.comsigan.timetable.repository;

import com.comsigan.timetable.domain.TimetableSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TimetableSlotRepository extends JpaRepository<TimetableSlot, Long> {
    List<TimetableSlot> findByTimetableId(Long timetableId);
    List<TimetableSlot> findByTimetableIdAndGradeAndClassNumber(Long timetableId, Integer grade, Integer classNumber);
}
