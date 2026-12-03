package com.hallmess.billing.controller;

import com.hallmess.billing.dto.BillResponse;
import com.hallmess.billing.dto.GenerateBillsResponse;
import com.hallmess.billing.service.BillGenerationService;
import com.hallmess.billing.service.BillService;
import com.hallmess.billing.service.BillViewer;
import com.hallmess.common.CurrentUser;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

@RestController
public class BillController {

    private final BillGenerationService billGenerationService;
    private final BillService billService;

    public BillController(BillGenerationService billGenerationService, BillService billService) {
        this.billGenerationService = billGenerationService;
        this.billService = billService;
    }

    /**
     * Generates the bills of every active resident for the month (YYYY-MM). Safe to call again.
     * With regenerate=true, bills that are still unpaid are recalculated from the latest scans; paid bills
     * are never changed.
     */
    @PostMapping("/api/admin/bills/generate")
    @PreAuthorize("hasRole('ADMIN')")
    public GenerateBillsResponse generate(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
                                          @RequestParam(defaultValue = "false") boolean regenerate) {
        return billGenerationService.generateForMonth(month, regenerate);
    }

    @GetMapping("/api/bills/me")
    @PreAuthorize("hasRole('RESIDENT')")
    public List<BillResponse> myBills(Authentication authentication) {
        return billService.listForUser(CurrentUser.id(authentication));
    }

    /** The owner, a MANAGER or an ADMIN. Anyone else gets 403 (from the proxy), a missing bill gets 404. */
    @GetMapping("/api/bills/{id}")
    @PreAuthorize("hasAnyRole('RESIDENT', 'MANAGER', 'ADMIN')")
    public BillResponse getBill(@PathVariable Long id, Authentication authentication) {
        boolean canViewAnyBill = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_MANAGER")
                        || authority.getAuthority().equals("ROLE_ADMIN"));
        return billService.getBill(id, new BillViewer(CurrentUser.id(authentication), canViewAnyBill));
    }
}
