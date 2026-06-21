package com.comsigan.timetable.service;

import com.comsigan.timetable.domain.*;
import com.comsigan.timetable.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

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

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public TimetableSlot addSlot(Long timetableId, TimetableSlot slot) {
        return addSlotInternal(timetableId, slot);
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void importSlots(Long timetableId, List<TimetableSlot> slots) {
        if (slots.isEmpty()) {
            throw new IllegalArgumentException("가져올 시간표 행이 없습니다.");
        }
        for (TimetableSlot slot : slots) {
            addSlotInternal(timetableId, slot);
        }
    }

    private TimetableSlot addSlotInternal(Long timetableId, TimetableSlot slot) {
        validateSlot(slot);
        Timetable timetable = getTimetableOrThrow(timetableId);
        requireEditable(timetable);
        
        // Conflict validation: A teacher cannot be in two places at the same time
        List<TimetableSlot> allSlots = timetableSlotRepository.findActiveByTimetableId(timetableId);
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
        slot.setIsCancelled(false);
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

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void publishTimetable(Long timetableId) {
        Timetable timetable = getTimetableOrThrow(timetableId);
        if (timetable.getStatus() == Timetable.TimetableStatus.ARCHIVED) {
            throw new IllegalArgumentException("보관된 시간표는 게시할 수 없습니다.");
        }
        if (timetable.getStatus() == Timetable.TimetableStatus.PUBLISHED) {
            return;
        }
        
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

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public TimetableChange swapSlots(Long timetableId, Long slotAId, Long slotBId) {
        if (slotAId.equals(slotBId)) {
            throw new IllegalArgumentException("서로 다른 수업만 교체할 수 있습니다.");
        }

        TimetableSlot slotA = timetableSlotRepository.findById(slotAId)
                .orElseThrow(() -> notFound("Timetable slot not found"));
        TimetableSlot slotB = timetableSlotRepository.findById(slotBId)
                .orElseThrow(() -> notFound("Timetable slot not found"));
        validateSlotBelongsToTimetable(timetableId, slotA);
        validateSlotBelongsToTimetable(timetableId, slotB);
        requireEditable(getTimetableOrThrow(timetableId));
        if (Boolean.TRUE.equals(slotA.getIsCancelled()) || Boolean.TRUE.equals(slotB.getIsCancelled())) {
            throw new IllegalArgumentException("취소된 수업은 교체할 수 없습니다.");
        }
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
                .orElseThrow(() -> notFound("Change record not found"));
        requireEditable(change.getTimetable());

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

        if (change.getChangeType() == TimetableChange.ChangeType.CANCEL) {
            rollbackCancel(change);
            change.setStatus(TimetableChange.ChangeStatus.CANCELLED);
            timetableChangeRepository.save(change);
            return;
        }

        if (change.getChangeType() != TimetableChange.ChangeType.MODIFY || change.getSlotId() == null) {
            throw new IllegalArgumentException("이 변경 유형은 아직 롤백할 수 없습니다.");
        }

        TimetableSlot slot = timetableSlotRepository.findById(change.getSlotId())
                .orElseThrow(() -> notFound("Timetable slot not found"));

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
                .orElseThrow(() -> notFound("Timetable slot not found"));
        TimetableSlot slotB = timetableSlotRepository.findById(change.getRelatedSlotId())
                .orElseThrow(() -> notFound("Timetable slot not found"));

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
                .orElseThrow(() -> notFound("Timetable slot not found"));

        ensureSlotMatchesChangeCurrentState(slot, change.getNewSubjectName(), change.getNewTeacherName(), change.getNewTeacherId());
        timetableSlotRepository.delete(slot);
    }

    private void rollbackCancel(TimetableChange change) {
        if (change.getSlotId() == null) {
            throw new IllegalArgumentException("취소 이력 정보가 부족해 롤백할 수 없습니다.");
        }

        TimetableSlot slot = timetableSlotRepository.findById(change.getSlotId())
                .orElseThrow(() -> notFound("Timetable slot not found"));
        if (!Boolean.TRUE.equals(slot.getIsCancelled())) {
            throw new IllegalArgumentException("이미 복원된 수업입니다.");
        }
        ensureSlotMatchesChangeCurrentState(slot, change.getOriginalSubjectName(), change.getOriginalTeacherName(), change.getOriginalTeacherId());
        boolean replacementExists = timetableSlotRepository.findActiveByTimetableId(slot.getTimetable().getId()).stream()
                .anyMatch(active -> !active.getId().equals(slot.getId())
                        && active.getGrade().equals(slot.getGrade())
                        && active.getClassNumber().equals(slot.getClassNumber())
                        && active.getDayOfWeek().equals(slot.getDayOfWeek())
                        && active.getPeriod().equals(slot.getPeriod()));
        if (replacementExists) {
            throw new IllegalArgumentException("같은 시간에 새 수업이 있어 취소를 되돌릴 수 없습니다.");
        }
        slot.setIsCancelled(false);
        timetableSlotRepository.save(slot);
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
        List<TimetableSlot> allSlots = timetableSlotRepository.findActiveByTimetableId(timetableId);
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

    @Transactional
    public void cancelSlot(Long timetableId, Long slotId) {
        Timetable timetable = getTimetableOrThrow(timetableId);
        requireEditable(timetable);
        TimetableSlot slot = timetableSlotRepository.findById(slotId)
                .orElseThrow(() -> notFound("Timetable slot not found"));
        validateSlotBelongsToTimetable(timetableId, slot);
        if (Boolean.TRUE.equals(slot.getIsCancelled())) {
            return;
        }

        slot.setIsCancelled(true);
        timetableSlotRepository.save(slot);
        timetableChangeRepository.save(TimetableChange.builder()
                .timetable(timetable)
                .slotId(slot.getId())
                .grade(slot.getGrade())
                .classNumber(slot.getClassNumber())
                .dayOfWeek(slot.getDayOfWeek())
                .period(slot.getPeriod())
                .changeType(TimetableChange.ChangeType.CANCEL)
                .originalTeacherId(slot.getTeacherId())
                .originalTeacherName(slot.getTeacherName())
                .originalSubjectName(slot.getSubjectName())
                .reason(String.format("[%d-%d %s %d교시] 수업 취소: %s(%s)",
                        slot.getGrade(), slot.getClassNumber(), getDayName(slot.getDayOfWeek()), slot.getPeriod(),
                        slot.getSubjectName(), slot.getTeacherName()))
                .createdAt(LocalDateTime.now())
                .status(TimetableChange.ChangeStatus.ACTIVE)
                .build());
    }

    public List<TimetableSlot> getPublishedTimetable(Long timetableId, Integer grade, Integer classNumber) {
        requirePublished(timetableId);
        return timetableSlotRepository.findActiveByTimetableIdAndGradeAndClassNumber(timetableId, grade, classNumber);
    }

    public List<TimetableSlot> getPublishedTeacherTimetable(Long timetableId, String teacherName) {
        if (teacherName == null || teacherName.isBlank()) {
            throw new IllegalArgumentException("교사명을 입력하세요.");
        }
        requirePublished(timetableId);
        return timetableSlotRepository.findActiveByTimetableIdAndTeacherName(timetableId, teacherName.trim());
    }

    public List<TimetableSlot> getAllSlots(Long timetableId) {
        getTimetableOrThrow(timetableId);
        return timetableSlotRepository.findActiveByTimetableId(timetableId);
    }

    public List<TimetableChange> getChangeHistory(Long timetableId) {
        getTimetableOrThrow(timetableId);
        return timetableChangeRepository.findByTimetableIdOrderByCreatedAtDescIdDesc(timetableId);
    }

    private void validateSlot(TimetableSlot slot) {
        if (slot == null || slot.getGrade() == null || slot.getGrade() < 1 || slot.getGrade() > 12
                || slot.getClassNumber() == null || slot.getClassNumber() < 1 || slot.getClassNumber() > 100
                || slot.getDayOfWeek() == null || slot.getDayOfWeek() < 1 || slot.getDayOfWeek() > 5
                || slot.getPeriod() == null || slot.getPeriod() < 1 || slot.getPeriod() > 12
                || slot.getTeacherName() == null || slot.getTeacherName().isBlank() || slot.getTeacherName().length() > 100
                || slot.getSubjectName() == null || slot.getSubjectName().isBlank() || slot.getSubjectName().length() > 100) {
            throw new IllegalArgumentException("학년·반·요일·교시·교사·과목을 올바르게 입력하세요.");
        }
        slot.setTeacherName(slot.getTeacherName().trim());
        slot.setSubjectName(slot.getSubjectName().trim());
    }

    private Timetable getTimetableOrThrow(Long timetableId) {
        return timetableRepository.findById(timetableId)
                .orElseThrow(() -> notFound("Timetable not found"));
    }

    private void requirePublished(Long timetableId) {
        Timetable timetable = getTimetableOrThrow(timetableId);
        if (timetable.getStatus() != Timetable.TimetableStatus.PUBLISHED) {
            throw notFound("Published timetable not found");
        }
    }

    private void requireEditable(Timetable timetable) {
        if (timetable.getStatus() == Timetable.TimetableStatus.ARCHIVED) {
            throw new IllegalArgumentException("보관된 시간표는 수정할 수 없습니다.");
        }
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
