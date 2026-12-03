package com.hallmess.billing.service;

import com.hallmess.billing.dto.BillResponse;
import com.hallmess.billing.entity.BillStatus;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Proxy pattern: it has the same interface as BillServiceImpl and stands in front of it.
 * <ul>
 *   <li>Protection: a resident may read only the bills of their own account; MANAGER and ADMIN may read any.
 *       The check runs before anything is returned, including cached bills.</li>
 *   <li>Caching: only PAID bills are cached. A paid bill can never change (it is never recalculated), so the cache
 *       can never serve stale data. An unpaid bill can be regenerated or paid at any moment, so it is always read
 *       fresh. Who owns a bill never changes either, so owners are cached too.</li>
 * </ul>
 * Both caches are small least-recently-used maps, so memory stays bounded.
 */
@Service
@Primary
public class BillServiceProxy implements BillService {

    private static final int MAX_CACHED_ENTRIES = 500;

    private final BillService target;
    private final Map<Long, Long> ownerCache = lruCache(MAX_CACHED_ENTRIES);
    private final Map<Long, BillResponse> paidBillCache = lruCache(MAX_CACHED_ENTRIES);

    public BillServiceProxy(@Qualifier("billServiceImpl") BillService target) {
        this.target = target;
    }

    @Override
    public List<BillResponse> listForUser(Long userId) {
        // Always the caller's own bills, and it includes unpaid ones, so it is never cached.
        return target.listForUser(userId);
    }

    @Override
    public BillResponse getBill(Long billId, BillViewer viewer) {
        if (!viewer.canViewAnyBill() && !ownerUserId(billId).equals(viewer.userId())) {
            throw new AccessDeniedException("You can only view your own bills");
        }

        BillResponse cached = paidBillCache.get(billId);
        if (cached != null) {
            return cached;
        }
        BillResponse bill = target.getBill(billId, viewer);
        if (bill.status() == BillStatus.PAID) {
            paidBillCache.put(billId, bill);
        }
        return bill;
    }

    @Override
    public Long ownerUserId(Long billId) {
        Long cached = ownerCache.get(billId);
        if (cached != null) {
            return cached;
        }
        Long owner = target.ownerUserId(billId);
        ownerCache.put(billId, owner);
        return owner;
    }

    private static <K, V> Map<K, V> lruCache(int maxEntries) {
        return Collections.synchronizedMap(new LinkedHashMap<K, V>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > maxEntries;
            }
        });
    }
}
