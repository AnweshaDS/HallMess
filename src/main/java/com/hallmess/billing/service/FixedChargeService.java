package com.hallmess.billing.service;

import com.hallmess.billing.dto.FixedChargeRequest;
import com.hallmess.billing.dto.FixedChargeResponse;
import com.hallmess.billing.entity.FixedCharge;
import com.hallmess.billing.repository.FixedChargeRepository;
import com.hallmess.common.exception.ConflictException;
import com.hallmess.common.exception.ResourceNotFoundException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FixedChargeService {

    private final FixedChargeRepository repository;

    public FixedChargeService(FixedChargeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<FixedChargeResponse> list() {
        return repository.findAll(Sort.by("id")).stream().map(FixedChargeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public FixedChargeResponse get(Long id) {
        return FixedChargeResponse.from(find(id));
    }

    @Transactional
    public FixedChargeResponse create(FixedChargeRequest request) {
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A fixed charge named '" + name + "' already exists");
        }
        boolean active = request.active() == null || request.active();
        return FixedChargeResponse.from(
                repository.save(new FixedCharge(name, request.amount(), request.type(), active)));
    }

    @Transactional
    public FixedChargeResponse update(Long id, FixedChargeRequest request) {
        FixedCharge charge = find(id);
        String name = request.name().trim();
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("A fixed charge named '" + name + "' already exists");
        }
        charge.setName(name);
        charge.setAmount(request.amount());
        charge.setType(request.type());
        if (request.active() != null) {
            charge.setActive(request.active());
        }
        return FixedChargeResponse.from(charge);
    }

    /** Safe to delete: bills keep their own copy of the description and amount. */
    @Transactional
    public void delete(Long id) {
        repository.delete(find(id));
    }

    private FixedCharge find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed charge " + id + " not found"));
    }
}
