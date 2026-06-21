package com.comsigan.timetable.controller;

import com.comsigan.timetable.domain.*;
import com.comsigan.timetable.service.ExcelService;
import com.comsigan.timetable.service.TimetableService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/timetables")
@RequiredArgsConstructor
public class TimetableController {
    private final TimetableService timetableService;
    private final ExcelService excelService;

    @PostMapping("/draft")
    public Timetable createDraft(@RequestParam Long schoolId, @RequestParam Integer year, @RequestParam Integer semester) {
        return timetableService.createDraftTimetable(schoolId, year, semester);
    }

    @PostMapping("/{id}/slots")
    public TimetableSlot addSlot(@PathVariable Long id, @Valid @RequestBody TimetableSlot slot) {
        return timetableService.addSlot(id, slot);
    }

    @DeleteMapping("/{id}/slots/{slotId}")
    public void deleteSlot(@PathVariable Long id, @PathVariable Long slotId) {
        timetableService.cancelSlot(id, slotId);
    }

    @PostMapping("/{id}/publish")
    public void publish(@PathVariable Long id) {
        timetableService.publishTimetable(id);
    }

    @GetMapping("/{id}/view")
    public List<TimetableSlot> getTimetable(@PathVariable Long id, @RequestParam Integer grade, @RequestParam Integer classNumber) {
        return timetableService.getPublishedTimetable(id, grade, classNumber);
    }

    @GetMapping("/{id}/teacher-view")
    public List<TimetableSlot> getTeacherTimetable(@PathVariable Long id, @RequestParam String teacherName) {
        return timetableService.getPublishedTeacherTimetable(id, teacherName);
    }

    @GetMapping("/{id}/history")
    public List<TimetableChange> getHistory(@PathVariable Long id) {
        return timetableService.getChangeHistory(id);
    }

    @GetMapping("/{id}/all")
    public List<TimetableSlot> getAll(@PathVariable Long id) {
        return timetableService.getAllSlots(id);
    }

    @PostMapping("/{id}/swap")
    public TimetableChange swap(@PathVariable Long id, @RequestParam Long slotAId, @RequestParam Long slotBId) {
        return timetableService.swapSlots(id, slotAId, slotBId);
    }

    @PostMapping("/{id}/excel/upload")
    public ResponseEntity<String> uploadExcel(@PathVariable Long id, @RequestParam("file") MultipartFile file) throws IOException {
        List<TimetableSlot> slots = excelService.parseTimetableExcel(file);
        timetableService.importSlots(id, slots);
        return ResponseEntity.ok("Excel uploaded successfully");
    }

    @GetMapping("/{id}/excel/download")
    public ResponseEntity<byte[]> downloadExcel(@PathVariable Long id) throws IOException {
        List<TimetableSlot> allSlots = timetableService.getAllSlots(id); 
        byte[] excelContent = excelService.generateTimetableExcel(allSlots);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=timetable.xlsx")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(excelContent);
    }

    @DeleteMapping("/changes/{changeId}")
    public void rollbackChange(@PathVariable Long changeId) {
        timetableService.rollbackChange(changeId);
    }
}
