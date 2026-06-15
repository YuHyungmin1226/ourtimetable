package com.comsigan.timetable.service;

import com.comsigan.timetable.domain.*;
import com.comsigan.timetable.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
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
                               isSameTeacher(s, slot) &&
                               !(s.getGrade().equals(slot.getGrade()) && s.getClassNumber().equals(slot.getClassNumber())))
                .findFirst();
        
        if (conflict.isPresent()) {
            TimetableSlot c = conflict.get();
            throw new IllegalArgumentException(String.format("교사 충돌: %s 선생님은 이미 %d학년 %d반 수업이 배정되어 있습니다.", 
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
            String originalSubjectName = s.getSubjectName();
            String originalTeacherName = s.getTeacherName();
            Long originalTeacherId = s.getTeacherId();
            s.setTeacherName(slot.getTeacherName());
            s.setSubjectName(slot.getSubjectName());
            s.setTeacherId(slot.getTeacherId());
            TimetableSlot updated = timetableSlotRepository.save(s);

            timetableChangeRepository.save(TimetableChange.builder()
                    .timetable(timetable)
                    .slotId(s.getId())
                    .grade(s.getGrade())
                    .classNumber(s.getClassNumber())
                    .dayOfWeek(s.getDayOfWeek())
                    .period(s.getPeriod())
                    .changeType(TimetableChange.ChangeType.MODIFY)
                    .originalTeacherId(originalTeacherId)
                    .originalTeacherName(originalTeacherName)
                    .originalSubjectName(originalSubjectName)
                    .newTeacherId(slot.getTeacherId())
                    .newTeacherName(slot.getTeacherName())
                    .newSubjectName(slot.getSubjectName())
                    .reason(String.format("[%d-%d %s %d교시] 수업 변경: %s -> %s(%s)", 
                        s.getGrade(), s.getClassNumber(), getDayName(s.getDayOfWeek()), s.getPeriod(), oldInfo, slot.getSubjectName(), slot.getTeacherName()))
                    .createdAt(LocalDateTime.now())
                    .status(TimetableChange.ChangeStatus.ACTIVE)
                    .build());

            return updated;
        }

        slot.setTimetable(timetable);
        slot.setId(null);
        TimetableSlot savedSlot = timetableSlotRepository.save(slot);

        timetableChangeRepository.save(TimetableChange.builder()
                .timetable(timetable)
                .slotId(savedSlot.getId())
                .grade(savedSlot.getGrade())
                .classNumber(savedSlot.getClassNumber())
                .dayOfWeek(savedSlot.getDayOfWeek())
                .period(savedSlot.getPeriod())
                .changeType(TimetableChange.ChangeType.ADD)
                .newTeacherId(savedSlot.getTeacherId())
                .newTeacherName(savedSlot.getTeacherName())
                .newSubjectName(savedSlot.getSubjectName())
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
        if (slotAId.equals(slotBId)) {
            throw new IllegalArgumentException("서로 다른 수업만 교체할 수 있습니다.");
        }

        TimetableSlot slotA = timetableSlotRepository.findById(slotAId).orElseThrow();
        TimetableSlot slotB = timetableSlotRepository.findById(slotBId).orElseThrow();
        validateSlotBelongsToTimetable(timetableId, slotA);
        validateSlotBelongsToTimetable(timetableId, slotB);
        validateTeacherAvailableForSwap(timetableId, slotA, slotB);

        // Swap data
        String tempSubject = slotA.getSubjectName();
        String tempTeacher = slotA.getTeacherName();
        Long tempTeacherId = slotA.getTeacherId();
        String slotBSubject = slotB.getSubjectName();
        String slotBTeacher = slotB.getTeacherName();
        Long slotBTeacherId = slotB.getTeacherId();
        
        slotA.setSubjectName(slotB.getSubjectName());
        slotA.setTeacherName(slotB.getTeacherName());
        slotA.setTeacherId(slotB.getTeacherId());
        slotB.setSubjectName(tempSubject);
        slotB.setTeacherName(tempTeacher);
        slotB.setTeacherId(tempTeacherId);

        timetableSlotRepository.save(slotA);
        timetableSlotRepository.save(slotB);

        TimetableChange change = TimetableChange.builder()
                .timetable(slotA.getTimetable())
                .slotId(slotA.getId())
                .relatedSlotId(slotB.getId())
                .grade(slotA.getGrade())
                .classNumber(slotA.getClassNumber())
                .dayOfWeek(slotA.getDayOfWeek())
                .period(slotA.getPeriod())
                .changeType(TimetableChange.ChangeType.SWAP)
                .originalTeacherId(tempTeacherId)
                .originalTeacherName(tempTeacher)
                .originalSubjectName(tempSubject)
                .newTeacherId(slotBTeacherId)
                .newTeacherName(slotBTeacher)
                .newSubjectName(slotBSubject)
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

        if (change.getStatus() == TimetableChange.ChangeStatus.CANCELLED) {
            return;
        }

        if (change.getChangeType() == TimetableChange.ChangeType.SWAP) {
            rollbackSwap(change);
            change.setStatus(TimetableChange.ChangeStatus.CANCELLED);
            timetableChangeRepository.save(change);
            return;
        }

        if (change.getChangeType() == TimetableChange.ChangeType.ADD) {
            rollbackAdd(change);
            change.setStatus(TimetableChange.ChangeStatus.CANCELLED);
            timetableChangeRepository.save(change);
            return;
        }

        if (change.getChangeType() != TimetableChange.ChangeType.MODIFY || change.getSlotId() == null) {
            throw new IllegalArgumentException("이 변경 유형은 아직 롤백할 수 없습니다.");
        }

        TimetableSlot slot = timetableSlotRepository.findById(change.getSlotId())
                .orElseThrow(() -> new RuntimeException("Timetable slot not found"));

        ensureSlotMatchesChangeCurrentState(slot, change.getNewSubjectName(), change.getNewTeacherName(), change.getNewTeacherId());

        slot.setSubjectName(change.getOriginalSubjectName());
        slot.setTeacherName(change.getOriginalTeacherName());
        slot.setTeacherId(change.getOriginalTeacherId());
        timetableSlotRepository.save(slot);
        
        change.setStatus(TimetableChange.ChangeStatus.CANCELLED);
        timetableChangeRepository.save(change);
    }

    private void rollbackSwap(TimetableChange change) {
        if (change.getSlotId() == null || change.getRelatedSlotId() == null) {
            throw new IllegalArgumentException("교체 이력 정보가 부족해 롤백할 수 없습니다.");
        }

        TimetableSlot slotA = timetableSlotRepository.findById(change.getSlotId())
                .orElseThrow(() -> new RuntimeException("Timetable slot not found"));
        TimetableSlot slotB = timetableSlotRepository.findById(change.getRelatedSlotId())
                .orElseThrow(() -> new RuntimeException("Timetable slot not found"));

        ensureSlotMatchesChangeCurrentState(slotA, change.getNewSubjectName(), change.getNewTeacherName(), change.getNewTeacherId());
        ensureSlotMatchesChangeCurrentState(slotB, change.getOriginalSubjectName(), change.getOriginalTeacherName(), change.getOriginalTeacherId());

        slotA.setSubjectName(change.getOriginalSubjectName());
        slotA.setTeacherName(change.getOriginalTeacherName());
        slotA.setTeacherId(change.getOriginalTeacherId());
        slotB.setSubjectName(change.getNewSubjectName());
        slotB.setTeacherName(change.getNewTeacherName());
        slotB.setTeacherId(change.getNewTeacherId());

        timetableSlotRepository.save(slotA);
        timetableSlotRepository.save(slotB);
    }

    private void rollbackAdd(TimetableChange change) {
        if (change.getSlotId() == null) {
            throw new IllegalArgumentException("추가 이력 정보가 부족해 롤백할 수 없습니다.");
        }

        TimetableSlot slot = timetableSlotRepository.findById(change.getSlotId())
                .orElseThrow(() -> new RuntimeException("Timetable slot not found"));

        ensureSlotMatchesChangeCurrentState(slot, change.getNewSubjectName(), change.getNewTeacherName(), change.getNewTeacherId());
        timetableSlotRepository.delete(slot);
    }

    private void ensureSlotMatchesChangeCurrentState(TimetableSlot slot, String subjectName, String teacherName, Long teacherId) {
        if (!Objects.equals(slot.getSubjectName(), subjectName)
                || !Objects.equals(slot.getTeacherName(), teacherName)
                || !Objects.equals(slot.getTeacherId(), teacherId)) {
            throw new IllegalArgumentException("이후 변경이 있어 이 이력은 롤백할 수 없습니다.");
        }
    }

    private void validateSlotBelongsToTimetable(Long timetableId, TimetableSlot slot) {
        if (slot.getTimetable() == null || !timetableId.equals(slot.getTimetable().getId())) {
            throw new IllegalArgumentException("요청한 시간표에 속한 수업만 교체할 수 있습니다.");
        }
    }

    private void validateTeacherAvailableForSwap(Long timetableId, TimetableSlot slotA, TimetableSlot slotB) {
        List<TimetableSlot> allSlots = timetableSlotRepository.findByTimetableId(timetableId);
        ensureNoTeacherConflictAfterSwap(allSlots, slotA, slotB, slotB.getTeacherId(), slotB.getTeacherName());
        ensureNoTeacherConflictAfterSwap(allSlots, slotB, slotA, slotA.getTeacherId(), slotA.getTeacherName());
    }

    private void ensureNoTeacherConflictAfterSwap(List<TimetableSlot> allSlots, TimetableSlot targetSlot, TimetableSlot ignoredSlot, Long incomingTeacherId, String incomingTeacherName) {
        if (incomingTeacherId == null && (incomingTeacherName == null || incomingTeacherName.isBlank())) {
            return;
        }

        Optional<TimetableSlot> conflict = allSlots.stream()
                .filter(s -> !s.getId().equals(targetSlot.getId()))
                .filter(s -> !s.getId().equals(ignoredSlot.getId()))
                .filter(s -> s.getDayOfWeek().equals(targetSlot.getDayOfWeek()))
                .filter(s -> s.getPeriod().equals(targetSlot.getPeriod()))
                .filter(s -> isSameTeacher(s.getTeacherId(), s.getTeacherName(), incomingTeacherId, incomingTeacherName))
                .findFirst();

        if (conflict.isPresent()) {
            TimetableSlot c = conflict.get();
            throw new IllegalArgumentException(String.format("교사 충돌: %s 선생님은 이미 %d학년 %d반 수업이 배정되어 있습니다.",
                    incomingTeacherName, c.getGrade(), c.getClassNumber()));
        }
    }

    private boolean isSameTeacher(TimetableSlot existing, TimetableSlot incoming) {
        return isSameTeacher(existing.getTeacherId(), existing.getTeacherName(), incoming.getTeacherId(), incoming.getTeacherName());
    }

    private boolean isSameTeacher(Long existingTeacherId, String existingTeacherName, Long incomingTeacherId, String incomingTeacherName) {
        if (existingTeacherId != null && incomingTeacherId != null) {
            return existingTeacherId.equals(incomingTeacherId);
        }

        if (existingTeacherName == null || incomingTeacherName == null) {
            return false;
        }

        return existingTeacherName.trim().equals(incomingTeacherName.trim());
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
