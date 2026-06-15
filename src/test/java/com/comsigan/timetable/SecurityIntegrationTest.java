package com.comsigan.timetable;

import com.comsigan.timetable.domain.TimetableChange;
import com.comsigan.timetable.domain.TimetableSlot;
import com.comsigan.timetable.repository.TimetableChangeRepository;
import com.comsigan.timetable.repository.TimetableSlotRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TimetableSlotRepository timetableSlotRepository;

    @Autowired
    private TimetableChangeRepository timetableChangeRepository;

    private String adminAuthorization() {
        return "Basic " + Base64.getEncoder().encodeToString("admin:test-admin-password".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void publicTimetableViewRemainsReadableOnInternalNetwork() throws Exception {
        mockMvc.perform(get("/api/v1/timetables/1/view")
                        .param("grade", "1")
                        .param("classNumber", "1"))
                .andExpect(status().isOk());
    }

    @Test
    void anonymousUsersCannotChangeTimetableSlots() throws Exception {
        mockMvc.perform(post("/api/v1/timetables/1/slots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grade": 1,
                                  "classNumber": 1,
                                  "dayOfWeek": 2,
                                  "period": 1,
                                  "teacherName": "무단사용자",
                                  "subjectName": "무단변경"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousUsersCannotReadSensitiveTimetableData() throws Exception {
        mockMvc.perform(get("/api/v1/timetables/1/all"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/timetables/1/history"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/timetables/1/excel/download"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousUsersCannotUseOtherAdminRoutes() throws Exception {
        mockMvc.perform(post("/api/v1/timetables/draft")
                        .param("schoolId", "1")
                        .param("year", "2026")
                        .param("semester", "1"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/timetables/1/publish"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/timetables/1/swap")
                        .param("slotAId", "1")
                        .param("slotBId", "2"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/timetables/changes/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void configuredAdminCanReadSensitiveTimetableData() throws Exception {
        mockMvc.perform(get("/api/v1/auth/admin")
                        .header("Authorization", adminAuthorization()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/timetables/1/all")
                        .header("Authorization", adminAuthorization()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/timetables/1/history")
                        .header("Authorization", adminAuthorization()))
                .andExpect(status().isOk());
    }

    @Test
    void adminCannotSwapSlotsAcrossDifferentTimetables() throws Exception {
        MvcResult timetableResult = mockMvc.perform(post("/api/v1/timetables/draft")
                        .header("Authorization", adminAuthorization())
                        .param("schoolId", "2")
                        .param("year", "2026")
                        .param("semester", "1"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode timetable = objectMapper.readTree(timetableResult.getResponse().getContentAsString());

        MvcResult slotResult = mockMvc.perform(post("/api/v1/timetables/" + timetable.get("id").asLong() + "/slots")
                        .header("Authorization", adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grade": 1,
                                  "classNumber": 1,
                                  "dayOfWeek": 1,
                                  "period": 1,
                                  "teacherName": "다른시간표교사",
                                  "subjectName": "다른시간표과목"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode otherSlot = objectMapper.readTree(slotResult.getResponse().getContentAsString());

        mockMvc.perform(post("/api/v1/timetables/1/swap")
                        .header("Authorization", adminAuthorization())
                        .param("slotAId", "1")
                        .param("slotBId", String.valueOf(otherSlot.get("id").asLong())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rollbackRestoresModifiedSlotContent() throws Exception {
        mockMvc.perform(post("/api/v1/timetables/1/slots")
                        .header("Authorization", adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grade": 1,
                                  "classNumber": 1,
                                  "dayOfWeek": 1,
                                  "period": 1,
                                  "teacherName": "변경후교사",
                                  "subjectName": "변경후과목"
                                }
                                """))
                .andExpect(status().isOk());

        TimetableChange change = timetableChangeRepository.findByTimetableId(1L).stream()
                .max(Comparator.comparing(TimetableChange::getId))
                .orElseThrow();

        mockMvc.perform(delete("/api/v1/timetables/changes/" + change.getId())
                        .header("Authorization", adminAuthorization()))
                .andExpect(status().isOk());

        TimetableSlot restored = timetableSlotRepository.findById(1L).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(restored.getTeacherName()).isEqualTo("홍길동");
        org.assertj.core.api.Assertions.assertThat(restored.getSubjectName()).isEqualTo("국어");
    }

    @Test
    void rollbackRestoresSwappedSlotContent() throws Exception {
        TimetableSlot originalFirst = timetableSlotRepository.findById(1L).orElseThrow();
        TimetableSlot originalSecond = timetableSlotRepository.findById(2L).orElseThrow();

        mockMvc.perform(post("/api/v1/timetables/1/swap")
                        .header("Authorization", adminAuthorization())
                        .param("slotAId", "1")
                        .param("slotBId", "2"))
                .andExpect(status().isOk());

        TimetableChange change = timetableChangeRepository.findByTimetableId(1L).stream()
                .filter(c -> c.getChangeType() == TimetableChange.ChangeType.SWAP)
                .max(Comparator.comparing(TimetableChange::getId))
                .orElseThrow();

        mockMvc.perform(delete("/api/v1/timetables/changes/" + change.getId())
                        .header("Authorization", adminAuthorization()))
                .andExpect(status().isOk());

        TimetableSlot restoredFirst = timetableSlotRepository.findById(1L).orElseThrow();
        TimetableSlot restoredSecond = timetableSlotRepository.findById(2L).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(restoredFirst.getTeacherName()).isEqualTo(originalFirst.getTeacherName());
        org.assertj.core.api.Assertions.assertThat(restoredFirst.getSubjectName()).isEqualTo(originalFirst.getSubjectName());
        org.assertj.core.api.Assertions.assertThat(restoredSecond.getTeacherName()).isEqualTo(originalSecond.getTeacherName());
        org.assertj.core.api.Assertions.assertThat(restoredSecond.getSubjectName()).isEqualTo(originalSecond.getSubjectName());
    }

    @Test
    void adminSlotCreateIgnoresClientSuppliedExistingId() throws Exception {
        mockMvc.perform(post("/api/v1/timetables/1/slots")
                        .header("Authorization", adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": 2,
                                  "grade": 1,
                                  "classNumber": 2,
                                  "dayOfWeek": 2,
                                  "period": 1,
                                  "teacherId": 301,
                                  "teacherName": "신규교사",
                                  "subjectName": "신규과목"
                                }
                                """))
                .andExpect(status().isOk());

        TimetableSlot existingSlot = timetableSlotRepository.findById(2L).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(existingSlot.getTeacherName()).isEqualTo("이순신");
        org.assertj.core.api.Assertions.assertThat(existingSlot.getSubjectName()).isEqualTo("수학");
    }

    @Test
    void rollbackRejectsStaleModifiedSlotContent() throws Exception {
        mockMvc.perform(post("/api/v1/timetables/1/slots")
                        .header("Authorization", adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grade": 1,
                                  "classNumber": 1,
                                  "dayOfWeek": 1,
                                  "period": 1,
                                  "teacherName": "첫변경교사",
                                  "subjectName": "첫변경과목"
                                }
                                """))
                .andExpect(status().isOk());

        TimetableChange firstChange = timetableChangeRepository.findByTimetableId(1L).stream()
                .max(Comparator.comparing(TimetableChange::getId))
                .orElseThrow();

        mockMvc.perform(post("/api/v1/timetables/1/slots")
                        .header("Authorization", adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grade": 1,
                                  "classNumber": 1,
                                  "dayOfWeek": 1,
                                  "period": 1,
                                  "teacherName": "두번째변경교사",
                                  "subjectName": "두번째변경과목"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/timetables/changes/" + firstChange.getId())
                        .header("Authorization", adminAuthorization()))
                .andExpect(status().isBadRequest());

        TimetableSlot current = timetableSlotRepository.findById(1L).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(current.getTeacherName()).isEqualTo("두번째변경교사");
        org.assertj.core.api.Assertions.assertThat(current.getSubjectName()).isEqualTo("두번째변경과목");
    }

    @Test
    void rollbackRestoresExistingSlotWithNullOriginalValues() throws Exception {
        TimetableSlot slot = timetableSlotRepository.findById(1L).orElseThrow();
        slot.setTeacherId(null);
        slot.setTeacherName(null);
        slot.setSubjectName(null);
        timetableSlotRepository.save(slot);

        mockMvc.perform(post("/api/v1/timetables/1/slots")
                        .header("Authorization", adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grade": 1,
                                  "classNumber": 1,
                                  "dayOfWeek": 1,
                                  "period": 1,
                                  "teacherName": "빈칸변경교사",
                                  "subjectName": "빈칸변경과목"
                                }
                                """))
                .andExpect(status().isOk());

        TimetableChange change = timetableChangeRepository.findByTimetableId(1L).stream()
                .max(Comparator.comparing(TimetableChange::getId))
                .orElseThrow();

        mockMvc.perform(delete("/api/v1/timetables/changes/" + change.getId())
                        .header("Authorization", adminAuthorization()))
                .andExpect(status().isOk());

        TimetableSlot restored = timetableSlotRepository.findById(1L).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(restored.getTeacherName()).isNull();
        org.assertj.core.api.Assertions.assertThat(restored.getSubjectName()).isNull();
    }

    @Test
    void adminCannotDoubleBookSameTeacherIdWithDifferentName() throws Exception {
        mockMvc.perform(post("/api/v1/timetables/1/slots")
                        .header("Authorization", adminAuthorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grade": 1,
                                  "classNumber": 2,
                                  "dayOfWeek": 1,
                                  "period": 1,
                                  "teacherId": 101,
                                  "teacherName": "다른표기",
                                  "subjectName": "중복교사"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}
