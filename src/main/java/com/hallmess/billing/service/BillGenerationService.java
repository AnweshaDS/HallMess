package com.hallmess.billing.service;

import com.hallmess.billing.dto.GenerateBillsResponse;
import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.entity.BillStatus;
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
import java.util.List;
import java.util.Optional;

/**
 * Creates the monthly bills. Each resident is billed in its own transaction, so one failure never rolls back
 * the others. Running it twice is safe:
 * <ul>
 *   <li>regenerate=false: a resident who already has a bill for the month is left unchanged.</li>
 *   <li>regenerate=true: a bill that is still unpaid (GENERATED) is recalculated from the latest scans, a missing
 *       bill is created, and a PAID bill is never touched.</li>
 * </ul>
 */
@Service
public class BillGenerationService {

    private static final Logger log = LoggerFactory.getLogger(BillGenerationService.class);

    private enum Outcome { CREATED, REGENERATED, SKIPPED_PAID, ALREADY_EXISTS, NO_CHARGES }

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

    /** Creates missing bills and leaves existing ones unchanged. */
    public GenerateBillsResponse generateForMonth(YearMonth month) {
        return generateForMonth(month, false);
    }

    public GenerateBillsResponse generateForMonth(YearMonth month, boolean regenerate) {
        if (month.isAfter(YearMonth.now(clock))) {
            throw new BadRequestException("Bills cannot be generated for a future month");
        }

        int generated = 0;
        int regenerated = 0;
        int skippedPaid = 0;
        int alreadyExisting = 0;
        int noCharges = 0;
        for (Resident resident : residentRepository.findAll()) {
            if (!resident.isActive()) {
                continue;
            }
            Long residentId = resident.getId();
            Outcome outcome;
            try {
                outcome = transactionTemplate.execute(status -> process(residentId, month, regenerate));
            } catch (DataIntegrityViolationException e) {
                // Another run (for example the scheduler) created this bill a moment ago.
                outcome = Outcome.ALREADY_EXISTS;
            }
            switch (outcome) {
                case CREATED -> generated++;
                case REGENERATED -> regenerated++;
                case SKIPPED_PAID -> skippedPaid++;
                case NO_CHARGES -> noCharges++;
                default -> alreadyExisting++;
            }
        }
        log.info("Bills for {} (regenerate={}): {} created, {} recalculated, {} paid left as they are, "
                        + "{} left unchanged, {} had nothing to bill",
                month, regenerate, generated, regenerated, skippedPaid, alreadyExisting, noCharges);
        return new GenerateBillsResponse(month.toString(), regenerate, generated, regenerated,
                skippedPaid, alreadyExisting, noCharges);
    }

    private Outcome process(Long residentId, YearMonth month, boolean regenerate) {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();

        Optional<Bill> existing;
        if (regenerate) {
            existing = billRepository.findForUpdate(residentId, from); // locks the row
        } else if (billRepository.existsByResidentIdAndBillingMonth(residentId, from)) {
            return Outcome.ALREADY_EXISTS;
        } else {
            existing = Optional.empty();
        }

        if (existing.isPresent() && existing.get().getStatus() == BillStatus.PAID) {
            return Outcome.SKIPPED_PAID;
        }

        List<BillLine> lines = calculator.calculate(month,
                tokenUsageService.findUsedMeals(residentId, from, to),
                tokenUsageService.findUsedGuestMeals(residentId, from, to),
                fixedChargeRepository.findByActiveTrueOrderByIdAsc(),
                mealOffPeriodRepository.findByResidentId(residentId));
        LocalDateTime now = LocalDateTime.now(clock);

        if (existing.isPresent()) {
            Bill bill = existing.get();
            bill.startRecalculation(now);
            addLines(bill, lines);
            return Outcome.REGENERATED;
        }

        if (lines.isEmpty()) {
            return Outcome.NO_CHARGES;
        }
        Bill bill = new Bill(residentRepository.getReferenceById(residentId), from, now);
        addLines(bill, lines);
        billRepository.save(bill);
        meterRegistry.counter("bills.generated").increment();
        return Outcome.CREATED;
    }

    private void addLines(Bill bill, List<BillLine> lines) {
        for (BillLine line : lines) {
            bill.addItem(line.type(), line.description(), line.quantity(), line.unitAmount(), line.amount());
        }
    }
}
