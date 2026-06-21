package com.comsigan.timetable.repository;

import com.comsigan.timetable.domain.TimetableSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface TimetableSlotRepository extends JpaRepository<TimetableSlot, Long> {
    @Query("""
            select s from TimetableSlot s
            where s.timetable.id = :timetableId and coalesce(s.isCancelled, false) = false
            order by s.dayOfWeek, s.period, s.grade, s.classNumber
            """)
    List<TimetableSlot> findActiveByTimetableId(@Param("timetableId") Long timetableId);

    @Query("""
            select s from TimetableSlot s
            where s.timetable.id = :timetableId and s.grade = :grade and s.classNumber = :classNumber
              and coalesce(s.isCancelled, false) = false
            order by s.dayOfWeek, s.period
            """)
    List<TimetableSlot> findActiveByTimetableIdAndGradeAndClassNumber(
            @Param("timetableId") Long timetableId, @Param("grade") Integer grade, @Param("classNumber") Integer classNumber);

    @Query("""
            select s from TimetableSlot s
            where s.timetable.id = :timetableId and lower(trim(s.teacherName)) = lower(trim(:teacherName))
              and coalesce(s.isCancelled, false) = false
            order by s.dayOfWeek, s.period, s.grade, s.classNumber
            """)
    List<TimetableSlot> findActiveByTimetableIdAndTeacherName(
            @Param("timetableId") Long timetableId, @Param("teacherName") String teacherName);
}
