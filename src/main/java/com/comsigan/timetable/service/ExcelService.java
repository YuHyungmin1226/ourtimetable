package com.comsigan.timetable.service;

import com.comsigan.timetable.domain.TimetableSlot;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class ExcelService {

    public List<TimetableSlot> parseTimetableExcel(MultipartFile file) throws IOException {
        List<TimetableSlot> slots = new ArrayList<>();
        Workbook workbook = new XSSFWorkbook(file.getInputStream());
        Sheet sheet = workbook.getSheetAt(0);

        // Simple parsing logic: skip header, read Grade, Class, Day, Period, Teacher, Subject
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            slots.add(TimetableSlot.builder()
                    .grade((int) row.getCell(0).getNumericCellValue())
                    .classNumber((int) row.getCell(1).getNumericCellValue())
                    .dayOfWeek((int) row.getCell(2).getNumericCellValue())
                    .period((int) row.getCell(3).getNumericCellValue())
                    .teacherName(row.getCell(4).getStringCellValue())
                    .subjectName(row.getCell(5).getStringCellValue())
                    .build());
        }
        workbook.close();
        return slots;
    }

    public byte[] generateTimetableExcel(List<TimetableSlot> slots) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Timetable");

        // Header
        Row header = sheet.createRow(0);
        String[] columns = {"Grade", "Class", "Day", "Period", "Teacher", "Subject"};
        for (int i = 0; i < columns.length; i++) {
            header.createCell(i).setCellValue(columns[i]);
        }

        // Data
        int rowIdx = 1;
        for (TimetableSlot slot : slots) {
            Row row = sheet.createRow(rowIdx++);
            row.createCell(0).setCellValue(slot.getGrade());
            row.createCell(1).setCellValue(slot.getClassNumber());
            row.createCell(2).setCellValue(slot.getDayOfWeek());
            row.createCell(3).setCellValue(slot.getPeriod());
            row.createCell(4).setCellValue(slot.getTeacherName());
            row.createCell(5).setCellValue(slot.getSubjectName());
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        workbook.close();
        return out.toByteArray();
    }
}
