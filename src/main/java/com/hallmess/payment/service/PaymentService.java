package com.hallmess.payment.service;

import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.entity.BillStatus;
import com.hallmess.billing.repository.BillRepository;
import com.hallmess.common.exception.ConflictException;
import com.hallmess.common.exception.ResourceNotFoundException;
import com.hallmess.payment.dto.PaymentRequest;
import com.hallmess.payment.dto.PaymentResponse;
import com.hallmess.payment.entity.Payment;
import com.hallmess.payment.entity.PaymentStatus;
import com.hallmess.payment.exception.PaymentDeclinedException;
import com.hallmess.payment.gateway.GatewayCharge;
import com.hallmess.payment.gateway.GatewayResult;
import com.hallmess.payment.gateway.PaymentGateway;
import com.hallmess.payment.repository.PaymentRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

@Service
public class PaymentService {

    private final BillRepository billRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public PaymentService(BillRepository billRepository, PaymentRepository paymentRepository,
                          PaymentGateway paymentGateway, TransactionTemplate transactionTemplate, Clock clock) {
        this.billRepository = billRepository;
        this.paymentRepository = paymentRepository;
        this.paymentGateway = paymentGateway;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    /**
     * Pays the whole bill. The attempt is saved and committed first, and only then is a decline reported,
     * so a failed attempt stays in the payment history even though the caller receives an error.
     */
    public PaymentResponse pay(Long billId, Long callerUserId, PaymentRequest request) {
        Payment payment = transactionTemplate.execute(status -> attempt(billId, callerUserId, request));
        if (payment.getStatus() == PaymentStatus.FAILED) {
            throw new PaymentDeclinedException("Payment declined: " + payment.getFailureReason());
        }
        return PaymentResponse.from(payment);
    }

    private Payment attempt(Long billId, Long callerUserId, PaymentRequest request) {
        // The row lock makes a second simultaneous request wait, then find the bill already PAID.
        Bill bill = billRepository.findByIdForUpdate(billId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill " + billId + " not found"));

        if (!bill.getResident().getUser().getId().equals(callerUserId)) {
            throw new AccessDeniedException("Only the resident who owns a bill can pay it");
        }
        if (bill.getStatus() == BillStatus.PAID) {
            throw new ConflictException("This bill is already paid");
        }
        if (bill.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ConflictException("This bill has nothing to pay");
        }

        GatewayResult result = paymentGateway.charge(new GatewayCharge(bill.getTotalAmount(), request.method(),
                request.account(), "HallMess bill " + YearMonth.from(bill.getBillingMonth())));

        Payment payment = new Payment(bill, bill.getTotalAmount(), request.method(), result.reference(),
                LocalDateTime.now(clock),
                result.approved() ? PaymentStatus.SUCCESS : PaymentStatus.FAILED,
                result.failureReason());
        payment = paymentRepository.save(payment);

        if (result.approved()) {
            bill.markPaid();
        }
        return payment;
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> listAll() {
        return paymentRepository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .map(PaymentResponse::from)
                .toList();
    }
}
