package com.hallmess.selection.service;

import com.hallmess.meal.entity.MealStatus;
import com.hallmess.selection.dto.MealOffPeriodRequest;
import com.hallmess.selection.dto.MealOffPeriodResponse;
import com.hallmess.selection.entity.MealOffPeriod;
import com.hallmess.selection.entity.SelectionStatus;
import com.hallmess.selection.repository.MealOffPeriodRepository;
import com.hallmess.selection.repository.MealSelectionRepository;
import com.hallmess.token.TokenService;
import com.hallmess.user.repository.ResidentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.hallmess.meal.config.MessConfig;
import java.time.temporal.ChronoUnit;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class MealOffPeriodService {

    private final MealOffPeriodRepository periodRepository;
    private final ResidentRepository residentRepository;
    private final MealSelectionRepository selectionRepository;
    private final TokenService tokenService;
    private final Clock clock;

    public MealOffPeriodService(MealOffPeriodRepository periodRepository,
                                ResidentRepository residentRepository,
                                MealSelectionRepository selectionRepository,
                                TokenService tokenService,
                                Clock clock) {
        this.periodRepository = periodRepository;
        this.residentRepository = residentRepository;
        this.selectionRepository = selectionRepository;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    @Transactional
    public MealOffPeriodResponse create(Long residentId, MealOffPeriodRequest request) {
        requireResident(residentId);
        validateDates(request, null);
        rejectOverlap(residentId, request, null);
        MealOffPeriod saved = periodRepository.save(new MealOffPeriod(
                residentId, request.startDate(), request.endDate(), request.reason()));
        optOutOpenSelections(residentId, request);
        return MealOffPeriodResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<MealOffPeriodResponse> findAll(Long residentId) {
        requireResident(residentId);
        return periodRepository.findByResidentId(residentId).stream()
                .sorted(Comparator.comparing(MealOffPeriod::getStartDate))
                .map(MealOffPeriodResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MealOffPeriodResponse findById(Long residentId, Long id) {
        return MealOffPeriodResponse.from(getOwned(residentId, id));
    }

    @Transactional
    public MealOffPeriodResponse update(Long residentId, Long id, MealOffPeriodRequest request) {
        MealOffPeriod period = getOwned(residentId, id);
        validateDates(request, period.getStartDate());
        rejectOverlap(residentId, request, id);
        period.setStartDate(request.startDate());
        period.setEndDate(request.endDate());
        period.setReason(request.reason());
        optOutOpenSelections(residentId, request);
        return MealOffPeriodResponse.from(period);
    }

    @Transactional
    public void delete(Long residentId, Long id) {
        periodRepository.delete(getOwned(residentId, id));
    }

    // Someone else's period looks exactly like a missing one (404), so ids cannot be probed.
    private MealOffPeriod getOwned(Long residentId, Long id) {
        return periodRepository.findById(id)
                .filter(period -> period.getResidentId().equals(residentId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Meal-off period not found: " + id));
    }

    private void requireResident(Long residentId) {
        if (!residentRepository.existsById(residentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resident not found: " + residentId);
        }
    }

    // A start date in the past is only allowed when an existing period keeps its start unchanged.
    private void validateDates(MealOffPeriodRequest request, LocalDate existingStart) {
        if (request.endDate().isBefore(request.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date must not be before start date");
        }
        long days = ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1;
        int maxDays = MessConfig.getInstance().maxMealOffDays();
        if (days > maxDays) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A meal-off period can be at most " + maxDays + " days");
        }
        LocalDate today = LocalDate.now(clock);
        if (request.startDate().isBefore(today) && !request.startDate().equals(existingStart)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date must not be in the past");
        }
    }

    private void rejectOverlap(Long residentId, MealOffPeriodRequest request, Long ignoreId) {
        boolean overlaps = periodRepository.findByResidentId(residentId).stream()
                .filter(other -> ignoreId == null || !ignoreId.equals(other.getId()))
                .anyMatch(other -> !other.getStartDate().isAfter(request.endDate())
                        && !other.getEndDate().isBefore(request.startDate()));
        if (overlaps) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This period overlaps another meal-off period");
        }
    }

    // Only meals that are still open for selection can be changed; closed ones stay as they are.
    private void optOutOpenSelections(Long residentId, MealOffPeriodRequest request) {
        LocalDateTime now = LocalDateTime.now(clock);
        selectionRepository.findByResidentAndStatusAndMealDateBetween(
                        residentId, SelectionStatus.OPTED_IN, request.startDate(), request.endDate())
                .stream()
                .filter(s -> s.getMeal().getStatus() == MealStatus.OPEN
                        && now.isBefore(s.getMeal().getCutoffTime()))
                .forEach(s -> {
                    s.setStatus(SelectionStatus.OPTED_OUT);
                    s.setUpdatedAt(now);
                    tokenService.revokeToken(s.getId());
                });
    }
}
