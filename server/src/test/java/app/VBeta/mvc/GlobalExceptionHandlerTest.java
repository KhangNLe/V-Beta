package app.VBeta.mvc;

import app.VBeta.api.dto.account.AccountRequest;
import app.VBeta.api.error.BadRequestException;
import app.VBeta.api.error.ConflictException;
import app.VBeta.api.error.ForbiddenException;
import app.VBeta.api.error.NotFoundException;
import app.VBeta.api.error.UnauthorizedException;
import app.VBeta.config.GlobalExceptionHandler;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.ErrorProbeController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, GlobalExceptionHandlerTest.ErrorProbeController.class})
@ActiveProfiles("test")
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("NotFoundException returns the shared 404 envelope")
    void returns404Envelope_forNotFoundException() throws Exception {
        mockMvc.perform(get("/api/error-probe/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Report not found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/error-probe/not-found"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("UnauthorizedException returns the shared 401 envelope")
    void returns401Envelope_forUnauthorizedException() throws Exception {
        mockMvc.perform(get("/api/error-probe/unauthorized"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid authentication token"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/error-probe/unauthorized"));
    }

    @Test
    @DisplayName("ForbiddenException returns the shared 403 envelope")
    void returns403Envelope_forForbiddenException() throws Exception {
        mockMvc.perform(get("/api/error-probe/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Role CLIMBER is not allowed to perform action VIEW_REPORTS"))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("ConflictException returns the shared 409 envelope")
    void returns409Envelope_forConflictException() throws Exception {
        mockMvc.perform(get("/api/error-probe/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Report already exists"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("BadRequestException returns the shared 400 envelope")
    void returns400Envelope_forBadRequestException() throws Exception {
        mockMvc.perform(get("/api/error-probe/bad-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Invalid appeal status"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("IllegalArgumentException returns the shared 400 envelope")
    void returns400Envelope_forIllegalArgumentException() throws Exception {
        mockMvc.perform(get("/api/error-probe/illegal-argument"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Unsupported image type"));
    }

    @Test
    @DisplayName("@Valid request body failures return the shared 400 envelope")
    void returns400Envelope_forInvalidRequestBody() throws Exception {
        mockMvc.perform(post("/api/error-probe/valid-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "climber01",
                                  "email": " "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(containsString("email")))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/error-probe/valid-body"));
    }

    @Test
    @DisplayName("Type mismatch returns the shared 400 envelope")
    void returns400Envelope_forTypeMismatch() throws Exception {
        mockMvc.perform(get("/api/error-probe/typed").param("id", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Invalid value for parameter id"))
                .andExpect(jsonPath("$.path").value("/api/error-probe/typed"));
    }

    @Test
    @DisplayName("Missing request parameter returns the shared 400 envelope")
    void returns400Envelope_forMissingParameter() throws Exception {
        mockMvc.perform(get("/api/error-probe/required"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Missing required parameter name"));
    }

    @Test
    @DisplayName("Malformed JSON body returns the shared 400 envelope")
    void returns400Envelope_forUnreadableBody() throws Exception {
        mockMvc.perform(post("/api/error-probe/valid-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    @DisplayName("Constraint violations return the shared 400 envelope")
    void returns400Envelope_forConstraintViolation() throws Exception {
        mockMvc.perform(get("/api/error-probe/constraint").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/error-probe/constraint"));
    }

    @Test
    @DisplayName("ResponseStatusException returns the shared envelope for its status")
    void returnsEnvelope_forResponseStatusException() throws Exception {
        mockMvc.perform(get("/api/error-probe/response-status"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid authentication"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/error-probe/response-status"));
    }

    @Test
    @DisplayName("Unknown URLs return the shared 404 envelope")
    void returns404Envelope_forUnknownUrl() throws Exception {
        mockMvc.perform(get("/api/error-probe/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("No endpoint found for GET /api/error-probe/does-not-exist"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/error-probe/does-not-exist"));
    }

    @Test
    @DisplayName("Unsupported HTTP methods return the shared 405 envelope and an Allow header")
    void returns405Envelope_forUnsupportedMethod() throws Exception {
        mockMvc.perform(put("/api/error-probe/not-found"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string("Allow", containsString("GET")))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message").value(containsString("PUT")))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.path").value("/api/error-probe/not-found"));
    }

    @Test
    @DisplayName("Unsupported content types return the shared 415 envelope")
    void returns415Envelope_forUnsupportedContentType() throws Exception {
        mockMvc.perform(post("/api/error-probe/valid-body")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("username=climber01"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"))
                .andExpect(jsonPath("$.message").value("Content type text/plain is not supported"))
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.path").value("/api/error-probe/valid-body"));
    }

    @Test
    @DisplayName("Unhandled exceptions return a generic 500 envelope")
    void returnsGeneric500Envelope_forUnhandledException() throws Exception {
        mockMvc.perform(get("/api/error-probe/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(jsonPath("$.message").value(not(containsString("secret db failure"))))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.path").value("/api/error-probe/boom"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @RestController
    @Validated
    @RequestMapping("/api/error-probe")
    static class ErrorProbeController {

        @GetMapping("/not-found")
        void notFound() {
            throw new NotFoundException("Report not found");
        }

        @GetMapping("/unauthorized")
        void unauthorized() {
            throw new UnauthorizedException("Missing or invalid authentication token");
        }

        @GetMapping("/forbidden")
        void forbidden() {
            throw new ForbiddenException("Role CLIMBER is not allowed to perform action VIEW_REPORTS");
        }

        @GetMapping("/conflict")
        void conflict() {
            throw new ConflictException("Report already exists");
        }

        @GetMapping("/bad-request")
        void badRequest() {
            throw new BadRequestException("Invalid appeal status");
        }

        @GetMapping("/illegal-argument")
        void illegalArgument() {
            throw new IllegalArgumentException("Unsupported image type");
        }

        @PostMapping("/valid-body")
        void validBody(@Valid @RequestBody AccountRequest body) {
        }

        @GetMapping("/typed")
        void typed(@RequestParam Long id) {
        }

        @GetMapping("/required")
        void required(@RequestParam String name) {
        }

        @GetMapping("/constraint")
        void constraint(@RequestParam @Min(1) int page) {
        }

        @GetMapping("/response-status")
        void responseStatus() {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid authentication");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("secret db failure");
        }
    }
}
