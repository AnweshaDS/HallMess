package com.hallmess.billing.service;

import com.hallmess.billing.dto.GenerateBillsResponse;
import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.repository.BillRepository;
import com.hallmess.billing.repository.FixedChargeRepository;
import com.hallmess.common.exception.BadRequestException;
import com.hallmess.selection.repository.MealOffPeriodRepository;
import com.hallmess.token.TokenUsageService;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.repository.ResidentRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

/**
 * Creates the monthly bills. Each resident is billed in its own transaction, so one failure never rolls back
 * the others, and running it twice is safe: a resident who already has a bill for the month is left unchanged.
 */
@Service
public class BillGenerationService {

    private static final Logger log = LoggerFactory.getLogger(BillGenerationService.class);

    private enum Outcome { CREATED, ALREADY_EXISTS, NO_CHARGES }

    private final ResidentRepository residentRepository;
    private final BillRepository billRepository;
    private final FixedChargeRepository fixedChargeRepository;
    private final MealOffPeriodRepository mealOffPeriodRepository;
    private final TokenUsageService tokenUsageService;
    private final BillCalculator calculator;
    private final TransactionTemplate transactionTemplate;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public BillGenerationService(ResidentRepository residentRepository, BillRepository billRepository,
                                 FixedChargeRepository fixedChargeRepository,
                                 MealOffPeriodRepository mealOffPeriodRepository,
                                 TokenUsageService tokenUsageService, BillCalculator calculator,
                                 TransactionTemplate transactionTemplate, MeterRegistry meterRegistry,
                                 Clock clock) {
        this.residentRepository = residentRepository;
        this.billRepository = billRepository;
        this.fixedChargeRepository = fixedChargeRepository;
        this.mealOffPeriodRepository = mealOffPeriodRepository;
        this.tokenUsageService = tokenUsageService;
        this.calculator = calculator;
        this.transactionTemplate = transactionTemplate;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    public GenerateBillsResponse generateForMonth(YearMonth month) {
        if (month.isAfter(YearMonth.now(clock))) {
            throw new BadRequestException("Bills cannot be generated for a future month");
        }

        int generated = 0;
        int alreadyExisting = 0;
        int noCharges = 0;
        for (Resident resident : residentRepository.findAll()) {
            if (!resident.isActive()) {
                continue;
            }
            Long residentId = resident.getId();
            Outcome outcome;
            try {
                outcome = transactionTemplate.execute(status -> createBill(residentId, month));
            } catch (DataIntegrityViolationException e) {
                // Another run (for example the scheduler) created this bill a moment ago.
                outcome = Outcome.ALREADY_EXISTS;
            }
            if (outcome == Outcome.CREATED) {
                generated++;
            } else if (outcome == Outcome.NO_CHARGES) {
                noCharges++;
            } else {
                alreadyExisting++;
            }
        }
        log.info("Bills for {}: {} generated, {} already existed, {} had nothing to bill",
                month, generated, alreadyExisting, noCharges);
        return new GenerateBillsResponse(month.toString(), generated, alreadyExisting, noCharges);
    }

    private Outcome createBill(Long residentId, YearMonth month) {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();
        if (billRepository.existsByResidentIdAndBillingMonth(residentId, from)) {
            return Outcome.ALREADY_EXISTS;
        }

        var lines = calculator.calculate(month,
                tokenUsageService.findUsedMeals(residentId, from, to),
                tokenUsageService.findUsedGuestMeals(residentId, from, to),
                fixedChargeRepository.findByActiveTrueOrderByIdAsc(),
                mealOffPeriodRepository.findByResidentId(residentId));
        if (lines.isEmpty()) {
            return Outcome.NO_CHARGES;
        }

        Bill bill = new Bill(residentRepository.getReferenceById(residentId), from, LocalDateTime.now(clock));
        for (BillLine line : lines) {
            bill.addItem(line.type(), line.description(), line.quantity(), line.unitAmount(), line.amount());
        }
        billRepository.save(bill);
        meterRegistry.counter("bills_generated_total").increment();
        return Outcome.CREATED;
    }
}
