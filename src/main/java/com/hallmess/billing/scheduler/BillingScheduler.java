package com.hallmess.billing.scheduler;

import com.hallmess.billing.dto.GenerateBillsResponse;
import com.hallmess.billing.service.BillGenerationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.YearMonth;

/**
 * Bills the month that just ended, at 02:00 on the 1st of every month (Asia/Dhaka unless app.timezone says
 * otherwise). It regenerates, so a bill created earlier in the month (for example for a demo) gets its final
 * numbers, including meals scanned after it was first generated. Paid bills are never changed.
 */
@Component
@EnableScheduling
public class BillingScheduler {

    private static final Logger log = LoggerFactory.getLogger(BillingScheduler.class);

    private final BillGenerationService billGenerationService;
    private final Clock clock;

    public BillingScheduler(BillGenerationService billGenerationService, Clock clock) {
        this.billGenerationService = billGenerationService;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.billing.cron:0 0 2 1 * *}", zone = "${app.timezone:Asia/Dhaka}")
    public void generatePreviousMonth() {
        YearMonth previous = YearMonth.now(clock).minusMonths(1);
        try {
            GenerateBillsResponse result = billGenerationService.generateForMonth(previous, true);
            log.info("Scheduled billing for {} finished: {}", previous, result);
        } catch (RuntimeException e) {
            log.error("Scheduled billing for {} failed", previous, e);
        }
    }
}
