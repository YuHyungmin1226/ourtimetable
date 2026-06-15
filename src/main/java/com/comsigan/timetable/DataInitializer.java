package com.comsigan.timetable;

import com.comsigan.timetable.domain.Timetable;
import com.comsigan.timetable.domain.TimetableSlot;
import com.comsigan.timetable.repository.TimetableRepository;
import com.comsigan.timetable.service.TimetableService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(TimetableService timetableService, TimetableRepository timetableRepository) {
        return args -> {
            if (timetableRepository.findBySchoolIdAndAcademicYearAndSemesterAndStatus(
                    1L, 2026, 1, Timetable.TimetableStatus.PUBLISHED).isPresent()) {
                return;
            }

            // Create a draft timetable for school 1, 2026, semester 1
            Timetable timetable = timetableService.createDraftTimetable(1L, 2026, 1);

            // Add some slots
            timetableService.addSlot(timetable.getId(), TimetableSlot.builder()
                    .grade(1)
                    .classNumber(1)
                    .dayOfWeek(1)
                    .period(1)
                    .teacherId(101L)
                    .teacherName("홍길동")
                    .subjectName("국어")
                    .build());

            timetableService.addSlot(timetable.getId(), TimetableSlot.builder()
                    .grade(1)
                    .classNumber(1)
                    .dayOfWeek(1)
                    .period(2)
                    .teacherId(102L)
                    .teacherName("이순신")
                    .subjectName("수학")
                    .build());

            // Publish the timetable
            timetableService.publishTimetable(timetable.getId());
            
            System.out.println("Sample data initialized. Timetable ID: " + timetable.getId());
        };
    }
}
