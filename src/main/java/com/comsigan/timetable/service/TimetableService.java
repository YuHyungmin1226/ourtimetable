package com.comsigan.timetable.service;

import com.comsigan.timetable.domain.*;
import com.comsigan.timetable.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TimetableService {
    private final TimetableRepository timetableRepository;
    private final TimetableSlotRepository timetableSlotRepository;
    private final TimetableChangeRepository timetableChangeRepository;

    @Transactional
    public Timetable createDraftTimetable(Long schoolId, Integer year, Integer semester) {
        Timetable timetable = Timetable.builder()
                .schoolId(schoolId)
                .academicYear(year)
                .semester(semester)
                .status(Timetable.TimetableStatus.DRAFT)
                .createdAt(LocalDateTime.now())
                .build();
        return timetableRepository.save(timetable);
    }

    private String getDayName(Integer day) {
        return switch (day) {
            case 1 -> "월요일"; case 2 -> "화요일"; case 3 -> "수요일";
            case 4 -> "목요일"; case 5 -> "금요일";
            default -> day + "요일";
        };
    }

    @Transactional
    public TimetableSlot addSlot(Long timetableId, TimetableSlot slot) {
        Timetable timetable = timetableRepository.findById(timetableId)
                .orElseThrow(() -> new RuntimeException("Timetable not found"));
        
        // Conflict validation: A teacher cannot be in two places at the same time
        List<TimetableSlot> allSlots = timetableSlotRepository.findByTimetableId(timetableId);
        Optional<TimetableSlot> conflict = allSlots.stream()
                .filter(s -> s.getDayOfWeek().equals(slot.getDayOfWeek()) &&
                               s.getPeriod().equals(slot.getPeriod()) &&
                               s.getTeacherName().equals(slot.getTeacherName()) &&
                               !(s.getGrade().equals(slot.getGrade()) && s.getClassNumber().equals(slot.getClassNumber())))
                .findFirst();
        
        if (conflict.isPresent()) {
            TimetableSlot c = conflict.get();
            throw new RuntimeException(String.format("교사 충돌: %s 선생님은 이미 %d학년 %d반 수업이 배정되어 있습니다.", 
                    slot.getTeacherName(), c.getGrade(), c.getClassNumber()));
        }
        
        // Validation: Same grade/class/day/period cannot have multiple slots
        Optional<TimetableSlot> existing = allSlots.stream()
                .filter(s -> s.getGrade().equals(slot.getGrade()) && 
                             s.getClassNumber().equals(slot.getClassNumber()) &&
                             s.getDayOfWeek().equals(slot.getDayOfWeek()) &&
                             s.getPeriod().equals(slot.getPeriod()))
                .findFirst();
        
        if (existing.isPresent()) {
            TimetableSlot s = existing.get();
            String oldInfo = String.format("%s(%s)", s.getSubjectName(), s.getTeacherName());
            s.setTeacherName(slot.getTeacherName());
            s.setSubjectName(slot.getSubjectName());
            TimetableSlot updated = timetableSlotRepository.save(s);

            timetableChangeRepository.save(TimetableChange.builder()
                    .timetable(timetable)
                    .changeType(TimetableChange.ChangeType.MODIFY)
                    .reason(String.format("[%d-%d %s %d교시] 수업 변경: %s -> %s(%s)", 
                        s.getGrade(), s.getClassNumber(), getDayName(s.getDayOfWeek()), s.getPeriod(), oldInfo, slot.getSubjectName(), slot.getTeacherName()))
                    .createdAt(LocalDateTime.now())
                    .status(TimetableChange.ChangeStatus.ACTIVE)
                    .build());

            return updated;
        }

        slot.setTimetable(timetable);
        TimetableSlot savedSlot = timetableSlotRepository.save(slot);

        timetableChangeRepository.save(TimetableChange.builder()
                .timetable(timetable)
                .changeType(TimetableChange.ChangeType.MODIFY)
                .reason(String.format("[%d-%d %s %d교시] 수업 추가: %s(%s)", 
                    slot.getGrade(), slot.getClassNumber(), getDayName(slot.getDayOfWeek()), slot.getPeriod(), slot.getSubjectName(), slot.getTeacherName()))
                .createdAt(LocalDateTime.now())
                .status(TimetableChange.ChangeStatus.ACTIVE)
                .build());

        return savedSlot;
    }

    @Transactional
    public void publishTimetable(Long timetableId) {
        Timetable timetable = timetableRepository.findById(timetableId)
                .orElseThrow(() -> new RuntimeException("Timetable not found"));
        
        // Archive existing published timetable for the same school/semester
        timetableRepository.findBySchoolIdAndAcademicYearAndSemesterAndStatus(
                timetable.getSchoolId(), timetable.getAcademicYear(), timetable.getSemester(), Timetable.TimetableStatus.PUBLISHED)
                .ifPresent(old -> {
                    old.setStatus(Timetable.TimetableStatus.ARCHIVED);
                    timetableRepository.save(old);
                });

        timetable.setStatus(Timetable.TimetableStatus.PUBLISHED);
        timetable.setPublishedAt(LocalDateTime.now());
        timetableRepository.save(timetable);
    }

    @Transactional
    public TimetableChange swapSlots(Long timetableId, Long slotAId, Long slotBId) {
        TimetableSlot slotA = timetableSlotRepository.findById(slotAId).orElseThrow();
        TimetableSlot slotB = timetableSlotRepository.findById(slotBId).orElseThrow();

        // Swap data
        String tempSubject = slotA.getSubjectName();
        String tempTeacher = slotA.getTeacherName();
        
        slotA.setSubjectName(slotB.getSubjectName());
        slotA.setTeacherName(slotB.getTeacherName());
        slotB.setSubjectName(tempSubject);
        slotB.setTeacherName(tempTeacher);

        timetableSlotRepository.save(slotA);
        timetableSlotRepository.save(slotB);

        TimetableChange change = TimetableChange.builder()
                .timetable(slotA.getTimetable())
                .changeType(TimetableChange.ChangeType.SWAP)
                .reason(String.format("[%d-%d %s %d교시 %s(%s)] <-> [%d-%d %s %d교시 %s(%s)] 수업 교체", 
                    slotA.getGrade(), slotA.getClassNumber(), getDayName(slotA.getDayOfWeek()), slotA.getPeriod(), slotB.getSubjectName(), slotB.getTeacherName(),
                    slotB.getGrade(), slotB.getClassNumber(), getDayName(slotB.getDayOfWeek()), slotB.getPeriod(), slotA.getSubjectName(), slotA.getTeacherName()))
                .createdAt(LocalDateTime.now())
                .status(TimetableChange.ChangeStatus.ACTIVE)
                .build();
        
        return timetableChangeRepository.save(change);
    }

    @Transactional
    public void rollbackChange(Long changeId) {
        TimetableChange change = timetableChangeRepository.findById(changeId)
                .orElseThrow(() -> new RuntimeException("Change record not found"));
        
        change.setStatus(TimetableChange.ChangeStatus.CANCELLED);
        timetableChangeRepository.save(change);
    }

    public List<TimetableSlot> getTimetable(Long timetableId, Integer grade, Integer classNumber) {
        return timetableSlotRepository.findByTimetableIdAndGradeAndClassNumber(timetableId, grade, classNumber);
    }

    public List<TimetableSlot> getAllSlots(Long timetableId) {
        return timetableSlotRepository.findByTimetableId(timetableId);
    }

    public List<TimetableChange> getChangeHistory(Long timetableId) {
        return timetableChangeRepository.findByTimetableId(timetableId);
    }
}
