package app.VBeta.mvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import app.VBeta.api.dto.account.UserAccountDTO;
import app.VBeta.api.dto.discussions.UserDiscussionData;
import app.VBeta.api.dto.report.*;
import app.VBeta.application.AuthorizationService;
import app.VBeta.application.ReportService;
import app.VBeta.controller.ContentReportController;
import app.VBeta.domain.model.discussions.DiscussionType;
import app.VBeta.domain.model.report.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@WebMvcTest(controllers = ContentReportController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
public class ContentReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    AuthorizationService authorizationService;

    @MockitoBean
    ReportService reportService;

    @Test
    @DisplayName("Test for user report discussion. Happy path return 201")
    void happyPath_return201_whenAuthenticatedUserReportDiscussion() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid()).thenReturn("testFirebaseUid");

        doNothing().when(reportService).createNewReport(
                org.mockito.ArgumentMatchers.any(ReportRequest.class),
                org.mockito.ArgumentMatchers.eq("testFirebaseUid")
        );

        ReportRequest request = new ReportRequest(
                ReportTargetType.DISCUSSION,
                "Spammy comment",
                ReportCategoryName.SPAM,
                2L
        );

        mockMvc.perform(post("/api/report/create")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(content().string("")
        );

        verify(reportService, times(1))
                .createNewReport(request, "testFirebaseUid");
    }

    @Test
    @DisplayName("Test for user report duplicate discussion report")
    void duplicateOpenReport_returnsConflict() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid()).thenReturn("testFirebaseUid");

        org.mockito.Mockito.doThrow(new app.VBeta.api.error.ConflictException("Report already exists"))
                .when(reportService)
                .createNewReport(
                        org.mockito.ArgumentMatchers.any(ReportRequest.class),
                        org.mockito.ArgumentMatchers.eq("testFirebaseUid")
                );

        ReportRequest request = new ReportRequest(
                ReportTargetType.DISCUSSION,
                "Spammy comment",
                ReportCategoryName.SPAM,
                1L
        );

        mockMvc.perform(post("/api/report/create")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("CONFLICT"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.message").value("Report already exists"));
    }

    @Test
    @DisplayName("Test for guest/unauthenticated user reporting. Expected 401")
    void returns401_whenNoAuthentication() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid())
                .thenThrow(new app.VBeta.api.error.UnauthorizedException("Missing or invalid authentication token"));

        ReportRequest request = new ReportRequest(
                ReportTargetType.DISCUSSION,
                "Spammy comment",
                ReportCategoryName.SPAM,
                2L
        );

        mockMvc.perform(post("/api/report/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("UNAUTHORIZED"));

        verifyNoInteractions(reportService);
    }

    @Test
    @DisplayName("Test for blank report reason. Expected 400")
    void returns400_whenReportReasonIsBlank() throws Exception {
        ReportRequest request = new ReportRequest(
                ReportTargetType.DISCUSSION,
                "   ",
                ReportCategoryName.SPAM,
                2L
        );

        mockMvc.perform(post("/api/report/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reportService);
    }

    @Test
    @DisplayName("Test for reporting a missing discussion. Expected 404")
    void returns404_whenDiscussionDoesNotExist() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid()).thenReturn("testFirebaseUid");
        doThrow(new app.VBeta.api.error.NotFoundException("Discussion not found"))
                .when(reportService)
                .createNewReport(
                        org.mockito.ArgumentMatchers.any(ReportRequest.class),
                        org.mockito.ArgumentMatchers.eq("testFirebaseUid"));

        ReportRequest request = new ReportRequest(
                ReportTargetType.DISCUSSION,
                "Spammy comment",
                ReportCategoryName.SPAM,
                999L
        );

        mockMvc.perform(post("/api/report/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Test for fetching all current open reports. Expected 200")
    void return200_whenCallGetReports() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid()).thenReturn("testFirebaseUid3");

        ReportsPayload payload = queuePayload();
        when(reportService.getReportQueue("testFirebaseUid3")).thenReturn(payload);

        mockMvc.perform(get("/api/report/reports"))
                .andExpect(status().isOk())
                .andExpect(content().json(objectMapper.writeValueAsString(payload)));

        verify(reportService, times(1)).getReportQueue("testFirebaseUid3");
        verify(reportService, never()).getReport(anyString(), anyLong());
    }

    @Test
    @DisplayName("Test for fetching report from a reportId")
    void return200_whenCallGetReportById() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid()).thenReturn("testFirebaseUid3");
        ReportsPayload payload = queuePayload();

        when(reportService.getReport("testFirebaseUid3", 1L)).thenReturn(payload);

        mockMvc.perform(get("/api/report/reports")
                        .param("reportId", "1"))
                .andExpect(status().isOk())
                .andExpect(content().json(objectMapper.writeValueAsString(payload)));

        verify(reportService, times(1)).getReport("testFirebaseUid3", 1L);
        verify(reportService, never()).getReportQueue(anyString());
    }

    @Test
    @DisplayName("GET /api/report/reports maps missing auth to 401")
    void return401_whenGetReportQueueUnauthenticated() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid())
                .thenThrow(new app.VBeta.api.error.UnauthorizedException("Missing or invalid authentication token"));

        mockMvc.perform(get("/api/report/reports"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.message").value("Missing or invalid authentication token"));

        verifyNoInteractions(reportService);
    }

    @Test
    @DisplayName("GET /api/report/reports maps unauthorized role to 403")
    void return403_whenGetReportQueueUnauthorized() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid()).thenReturn("testFirebaseUid");
        when(reportService.getReportQueue("testFirebaseUid"))
                .thenThrow(new app.VBeta.api.error.ForbiddenException("Role CLIMBER is not allowed to perform action VIEW_REPORTS"));

        mockMvc.perform(get("/api/report/reports"))
                .andExpect(status().isForbidden())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.message").value("Role CLIMBER is not allowed to perform action VIEW_REPORTS"));

        verify(reportService, times(1)).getReportQueue("testFirebaseUid");
        verify(reportService, never()).getReport(anyString(), anyLong());
    }

    @Test
    @DisplayName("GET /api/report/reports?reportId= maps missing report to 404")
    void return404_whenGetReportByIdNotFound() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid()).thenReturn("testFirebaseUid3");
        when(reportService.getReport("testFirebaseUid3", 999L))
                .thenThrow(new app.VBeta.api.error.NotFoundException("Report not found"));

        mockMvc.perform(get("/api/report/reports").param("reportId", "999"))
                .andExpect(status().isNotFound())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.message").value("Report not found"));

        verify(reportService, times(1)).getReport("testFirebaseUid3", 999L);
        verify(reportService, never()).getReportQueue(anyString());
    }

    @Test
    @DisplayName("GET /api/report/reports?reportId= maps unauthorized role to 403")
    void return403_whenGetReportByIdUnauthorized() throws Exception {
        when(authorizationService.getAuthenticatedFirebaseUid()).thenReturn("testFirebaseUid");
        when(reportService.getReport("testFirebaseUid", 1L))
                .thenThrow(new app.VBeta.api.error.ForbiddenException("Role CLIMBER is not allowed to perform action VIEW_REPORTS"));

        mockMvc.perform(get("/api/report/reports").param("reportId", "1"))
                .andExpect(status().isForbidden())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.message").value("Role CLIMBER is not allowed to perform action VIEW_REPORTS"));

        verify(reportService, times(1)).getReport("testFirebaseUid", 1L);
        verify(reportService, never()).getReportQueue(anyString());
    }

    private static ReportsPayload queuePayload() {
        UserAccountDTO reporter = new UserAccountDTO(2L, "sam", "sam@example.com", "CLIMBER");
        ReportUserDTO reportUser = new ReportUserDTO(
                11L,
                reporter,
                ReportCategoryName.SPAM,
                "Spammy comment",
                Instant.parse("2026-08-16T15:00:00Z")
        );
        ReportDTO report = new ReportDTO(
                ReportTargetType.DISCUSSION,
                new UserDiscussionData(
                        40L,
                        8L,
                        "alex",
                        null,
                        "hello",
                        null,
                        LocalDateTime.of(2026, 8, 16, 10, 0),
                        false
                ),
                null,
                null,
                null,
                List.of(reportUser)
        );
        CategoryTallyDTO tally = new CategoryTallyDTO(ReportCategoryName.SPAM, 1, 2);
        return new ReportsPayload(List.of(new ReportPriorityDTO(report, List.of(tally), 2)));
    }
}
