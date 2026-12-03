package com.hallmess.billing.service;

import com.hallmess.billing.dto.BillResponse;
import com.hallmess.billing.entity.Bill;
import com.hallmess.billing.repository.BillRepository;
import com.hallmess.common.exception.ResourceNotFoundException;
import com.hallmess.user.entity.Resident;
import com.hallmess.user.repository.ResidentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * The real bill reader. It performs NO access checks on purpose: that is the job of BillServiceProxy.
 * Inject BillService (which resolves to the proxy), never this class directly.
 */
@Service
public class BillServiceImpl implements BillService {

    private final BillRepository billRepository;
    private final ResidentRepository residentRepository;

    public BillServiceImpl(BillRepository billRepository, ResidentRepository residentRepository) {
        this.billRepository = billRepository;
        this.residentRepository = residentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillResponse> listForUser(Long userId) {
        Resident resident = residentRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resident profile not found"));
        return billRepository.findByResidentIdOrderByBillingMonthDesc(resident.getId()).stream()
                .map(BillResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BillResponse getBill(Long billId, BillViewer viewer) {
        Bill bill = billRepository.findWithItemsById(billId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill " + billId + " not found"));
        return BillResponse.from(bill);
    }

    @Override
    @Transactional(readOnly = true)
    public Long ownerUserId(Long billId) {
        return billRepository.findOwnerUserId(billId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill " + billId + " not found"));
    }
}
