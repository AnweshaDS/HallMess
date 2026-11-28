package com.hallmess.billing.controller;

import com.hallmess.billing.dto.BillResponse;
import com.hallmess.billing.dto.GenerateBillsResponse;
import com.hallmess.billing.service.BillGenerationService;
import com.hallmess.billing.service.BillService;
import com.hallmess.common.CurrentUser;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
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

    /** Generates the bills of every active resident for the month (YYYY-MM). Safe to call again. */
    @PostMapping("/api/admin/bills/generate")
    @PreAuthorize("hasRole('ADMIN')")
    public GenerateBillsResponse generate(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return billGenerationService.generateForMonth(month);
    }

    @GetMapping("/api/bills/me")
    @PreAuthorize("hasRole('RESIDENT')")
    public List<BillResponse> myBills(Authentication authentication) {
        return billService.listForUser(CurrentUser.id(authentication));
    }
}
