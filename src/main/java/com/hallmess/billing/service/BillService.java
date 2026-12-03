package com.hallmess.billing.service;

import com.hallmess.billing.dto.BillResponse;

import java.util.List;

/**
 * Reading bills. BillServiceImpl does the work with no access checks; BillServiceProxy stands in front of it,
 * enforces ownership and caches paid bills. Controllers depend on this interface, so they always get the proxy.
 */
public interface BillService {

    /** The bills of the resident who owns this user account, newest month first. */
    List<BillResponse> listForUser(Long userId);

    /** One bill with its lines. 404 if it does not exist. The proxy refuses it (403) unless the viewer may see it. */
    BillResponse getBill(Long billId, BillViewer viewer);

    /** The id of the user account that owns the bill (used by the proxy for the ownership check). 404 if unknown. */
    Long ownerUserId(Long billId);
}
