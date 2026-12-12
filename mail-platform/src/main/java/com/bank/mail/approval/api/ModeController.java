package com.bank.mail.approval.api;

import com.bank.mail.approval.mode.OperationMode;
import com.bank.mail.approval.mode.OperationModeConfig;
import com.bank.mail.approval.mode.OperationModeHistory;
import com.bank.mail.approval.mode.OperationModeService;
import com.bank.mail.approval.mode.PromotionService;
import com.bank.mail.shared.security.CurrentUserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Operation-mode admin API (§11A). Changing/promoting a category's mode is ceiling-checked. */
@RestController
@RequestMapping("/api/v1/mode")
public class ModeController {

    private final OperationModeService modeService;
    private final PromotionService promotionService;
    private final CurrentUserService currentUser;

    public ModeController(OperationModeService modeService, PromotionService promotionService,
                          CurrentUserService currentUser) {
        this.modeService = modeService;
        this.promotionService = promotionService;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<OperationModeConfig> all() {
        return modeService.all();
    }

    @PostMapping
    public OperationModeConfig setMode(@RequestBody SetModeRequest request) {
        return modeService.setMode(request.categoryCode(), OperationMode.valueOf(request.mode().toUpperCase()));
    }

    /** Promote a category to Semi-Auto/Auto with a shadow period + audited history (§11A.3). */
    @PostMapping("/promote")
    public OperationModeConfig promote(@RequestBody PromoteRequest request) {
        return modeService.promote(request.categoryCode(),
                OperationMode.valueOf(request.mode().toUpperCase()),
                currentUser.currentUserOr(request.userId()),
                request.reason(), request.evidenceUrl());
    }

    /** §11A.3 promotion-readiness snapshot for a category. */
    @GetMapping("/readiness/{category}")
    public Map<String, Object> readiness(@PathVariable String category) {
        return promotionService.readiness(category);
    }

    @GetMapping("/history")
    public List<OperationModeHistory> history() {
        return modeService.history();
    }

    public record SetModeRequest(String categoryCode, String mode) { }
    public record PromoteRequest(String categoryCode, String mode, String reason, String evidenceUrl, UUID userId) { }
}
