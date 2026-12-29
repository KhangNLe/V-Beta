package app.VBeta.controller;

import app.VBeta.api.dto.moderation.*;
import app.VBeta.api.error.BadRequestException;
import app.VBeta.application.AppealService;
import app.VBeta.application.AuthorizationService;
import app.VBeta.application.ModerationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * {@code ModerationController} accepts admin report-queue decisions, exposes
 * the append-only moderation logbook, and handles content-owner appeals.
 * <p>
 * Resolve is action-gated with
 * {@link app.VBeta.domain.model.actions.ActionDefinition#MODERATE_REPORT}.
 * Logbook reads are action-gated with
 * {@link app.VBeta.domain.model.actions.ActionDefinition#VIEW_MODERATION_LOGS}.
 * Appeal create is authenticated only. Owner deletion notice is authenticated
 * only ({@code GET /api/moderate/appeal/notice}). Appeal queue and detail are action-gated
 * with {@link app.VBeta.domain.model.actions.ActionDefinition#VIEW_APPEALS}.
 * Appeal resolve is action-gated with
 * {@link app.VBeta.domain.model.actions.ActionDefinition#MODERATE_APPEAL}.
 * Caller identity is taken from {@link AuthorizationService}, not the request body.
 */
@RestController
@RequestMapping("/api/moderate")
public class ModerationController {
    private final AuthorizationService authorizationService;
    private final ModerationService moderationService;
    private final AppealService appealService;

    /**
     * Constructs a new {@code ModerationController} with required services.
     *
     * @param authorizationService service for authentication context
     * @param moderationService service for report-queue resolve and logbook reads
     * @param appealService service for owner appeal create and admin appeal-queue reads
     */
    public ModerationController(AuthorizationService authorizationService,
                                ModerationService moderationService,
                                AppealService appealService) {
        this.authorizationService = authorizationService;
        this.moderationService = moderationService;
        this.appealService = appealService;
    }

    /**
     * Applies a dismiss or content-removed decision to each eligible report id.
     * <p>
     * On success the response is {@code 200} with an empty body, including when
     * every id was skipped. Bean validation failures return {@code 400}.
     *
     * @param moderationRequest report ids, decision, and required admin notes
     * @return empty {@code 200} on success
     */
    @PostMapping("/report")
    public ResponseEntity<Void> moderateReport(@Valid @RequestBody ModerationRequest moderationRequest) {
        String firebaseUid = authorizationService.getAuthenticatedFirebaseUid();
        moderationService.createModerationForReportQueue(moderationRequest, firebaseUid);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    /**
     * Returns moderation logbook rows for an admin.
     * <p>
     * With {@code moderationId}, the response is that one row. Without it, the
     * response is a page of 25 rows newest-first ({@code offSetPlace} is 1-based;
     * page {@code n} skips {@code 25 × (n - 1)} rows). {@code offSetPlace <= 0}
     * is {@code 400}.
     *
     * @param moderationId optional logbook row id
     * @param offSetPlace 1-based page when listing (default {@code 1})
     * @return {@link ModerationPayload}; empty {@code moderationLogs} when the page has no rows
     */
    @GetMapping("/logbook")
    public ResponseEntity<ModerationPayload> getLogbook(@RequestParam(required = false) Long moderationId,
                                        @RequestParam(defaultValue = "1") int offSetPlace) {
        String firebaseUid = authorizationService.getAuthenticatedFirebaseUid();
        if (offSetPlace <= 0){
            throw new BadRequestException("offSetPlace must be greater than 0");
        }
        ModerationPayload payload;
        if (moderationId != null) {
            payload = moderationService.getModerationLog(firebaseUid, moderationId);
        } else {
            payload = moderationService.getLogbook(firebaseUid, offSetPlace);
        }
        return new ResponseEntity<>(payload, HttpStatus.OK);
    }

    /**
     * Creates a one-time appeal for a {@code CONTENT_REMOVED} discussion the
     * caller owns.
     * <p>
     * On success the response is {@code 201} with an empty body.
     * Bean validation failures return {@code 400}.
     *
     * @param appealRequest report id and owner reason
     * @return empty {@code 201} on success
     */
    @PostMapping("/appeal")
    public ResponseEntity<Void> createUserAppeal(@Valid @RequestBody AppealRequest appealRequest) {
        String firebaseUid = authorizationService.getAuthenticatedFirebaseUid();
        appealService.createAppeal(appealRequest, firebaseUid);
        return new ResponseEntity<>(HttpStatus.CREATED);
    }

    /**
     * Returns the owner deletion notice for one report.
     * <p>
     * Authenticated only. The caller must own the removed discussion.
     *
     * @param reportId report named in {@code /appeals?reportId=}
     * @return {@link OwnerDeletionNoticeDTO}
     */
    @GetMapping("/appeal/notice")
    public ResponseEntity<OwnerDeletionNoticeDTO> getOwnerDeletionNotice(@RequestParam Long reportId) {
        String firebaseUid = authorizationService.getAuthenticatedFirebaseUid();
        OwnerDeletionNoticeDTO notice = appealService.getOwnerDeletionNotice(reportId, firebaseUid);
        return new ResponseEntity<>(notice, HttpStatus.OK);
    }

    /**
     * Returns OPEN appeals for an admin, one appeal by id, or one appeal by report.
     * <p>
     * With {@code appealId}, the response is that one row. With {@code reportId}
     * and no {@code appealId}, the response is the appeal for that report.
     * Without either, the response is OPEN appeals newest-first. Appeals filed
     * by the viewing admin are omitted (empty list) or treated as missing
     * ({@code 404} for get-by-id/report).
     *
     * @param appealId optional appeal id
     * @param reportId optional report id
     * @return {@link AppealPayload}; empty {@code appeals} when the queue has no rows
     */
    @GetMapping("/appeal")
    public ResponseEntity<AppealPayload> getUserAppeal(@RequestParam(required = false) Long appealId,
                                       @RequestParam(required = false) Long reportId) {
        String firebaseUid = authorizationService.getAuthenticatedFirebaseUid();
        AppealPayload payload;
        if (appealId != null) {
            payload = appealService.getUserAppeal(appealId, firebaseUid);
        } else if (reportId != null) {
            payload = appealService.getAppealByReport(reportId, firebaseUid);
        } else {
            payload = appealService.getAppeals(firebaseUid);
        }
        return new ResponseEntity<>(payload, HttpStatus.OK);
    }

    /**
     * Applies an approve or deny decision to one OPEN appeal.
     * <p>
     * On success the response is {@code 200} with an empty body.
     * Bean validation failures return {@code 400}.
     *
     * @param moderateAppealRequest appeal id, {@code APPROVED} or {@code DENIED}, and admin notes
     * @return empty {@code 200} on success
     */
    @PatchMapping("/appeal")
    public ResponseEntity<Void> moderateAppeal(@Valid @RequestBody ModerateAppealRequest moderateAppealRequest) {
        String firebaseUid = authorizationService.getAuthenticatedFirebaseUid();
        appealService.moderateAppeal(moderateAppealRequest, firebaseUid);
        return new ResponseEntity<>(HttpStatus.OK);
    }
}
