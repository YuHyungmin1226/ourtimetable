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
        if (file.isEmpty()) {
            throw new IllegalArgumentException("업로드할 엑셀 파일이 비어 있습니다.");
        }

        List<TimetableSlot> slots = new ArrayList<>();
        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("시간표 시트를 찾을 수 없습니다.");
            }

            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || isBlankRow(row, formatter)) continue;

                int excelRow = i + 1;
                slots.add(TimetableSlot.builder()
                        .grade(readWholeNumber(row, 0, "학년", excelRow, formatter))
                        .classNumber(readWholeNumber(row, 1, "반", excelRow, formatter))
                        .dayOfWeek(readWholeNumber(row, 2, "요일", excelRow, formatter))
                        .period(readWholeNumber(row, 3, "교시", excelRow, formatter))
                        .teacherName(readRequiredText(row, 4, "교사", excelRow, formatter))
                        .subjectName(readRequiredText(row, 5, "과목", excelRow, formatter))
                        .build());
            }
        }
        return slots;
    }

    private boolean isBlankRow(Row row, DataFormatter formatter) {
        for (int index = 0; index < 6; index++) {
            Cell cell = row.getCell(index, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            if (cell != null && !formatter.formatCellValue(cell).isBlank()) return false;
        }
        return true;
    }

    private int readWholeNumber(Row row, int column, String fieldName, int excelRow, DataFormatter formatter) {
        String value = readRequiredText(row, column, fieldName, excelRow, formatter);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(excelRow + "행 " + fieldName + "은 정수여야 합니다.");
        }
    }

    private String readRequiredText(Row row, int column, String fieldName, int excelRow, DataFormatter formatter) {
        Cell cell = row.getCell(column, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        String value = cell == null ? "" : formatter.formatCellValue(cell).trim();
        if (value.isBlank()) {
            throw new IllegalArgumentException(excelRow + "행 " + fieldName + "은 필수입니다.");
        }
        return value;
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
