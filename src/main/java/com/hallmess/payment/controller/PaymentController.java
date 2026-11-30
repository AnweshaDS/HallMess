package com.hallmess.payment.controller;

import com.hallmess.common.CurrentUser;
import com.hallmess.payment.dto.PaymentRequest;
import com.hallmess.payment.dto.PaymentResponse;
import com.hallmess.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** 201 when paid, 402 when the gateway declines, 403 for someone else's bill, 409 when already paid. */
    @PostMapping("/api/bills/{id}/payments")
    @PreAuthorize("hasRole('RESIDENT')")
    public ResponseEntity<PaymentResponse> pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest request,
                                               Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.pay(id, CurrentUser.id(authentication), request));
    }

    @GetMapping("/api/admin/payments")
    @PreAuthorize("hasRole('ADMIN')")
    public List<PaymentResponse> listAll() {
        return paymentService.listAll();
    }
}
