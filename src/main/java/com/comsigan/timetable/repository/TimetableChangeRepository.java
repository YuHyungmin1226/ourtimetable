package com.comsigan.timetable.repository;

import com.comsigan.timetable.domain.TimetableChange;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TimetableChangeRepository extends JpaRepository<TimetableChange, Long> {
    List<TimetableChange> findByTimetableId(Long timetableId);
    List<TimetableChange> findByTimetableIdOrderByCreatedAtDescIdDesc(Long timetableId);
}
