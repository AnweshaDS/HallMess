package com.hallmess.billing.service;

import com.hallmess.billing.dto.BillResponse;

import java.util.List;

/**
 * Reading bills. The real work is in BillServiceImpl; a BillServiceProxy (ownership checks and caching)
 * is added in front of it in a later PR, so callers always depend on this interface.
 */
public interface BillService {

    /** The bills of the resident who owns this user account, newest month first. */
    List<BillResponse> listForUser(Long userId);
}
