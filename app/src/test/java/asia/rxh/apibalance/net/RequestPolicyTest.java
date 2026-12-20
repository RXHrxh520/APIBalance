/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 余额查询统一超时/重试策略的边界回归。 */
public class RequestPolicyTest {

    @Test
    public void timeoutIsClampedToReasonableRange() {
        assertEquals(15, RequestPolicy.timeoutSec(0));
        assertEquals(15, RequestPolicy.timeoutSec(-3));
        assertEquals(5, RequestPolicy.timeoutSec(1));
        assertEquals(10, RequestPolicy.timeoutSec(10));
        assertEquals(60, RequestPolicy.timeoutSec(60));
        assertEquals(60, RequestPolicy.timeoutSec(300));
    }

    @Test
    public void retryCountIsClamped() {
        assertEquals(0, RequestPolicy.retryCount(-1));
        assertEquals(0, RequestPolicy.retryCount(0));
        assertEquals(3, RequestPolicy.retryCount(3));
        assertEquals(5, RequestPolicy.retryCount(99));
    }

    @Test
    public void onlyTemporaryStatusesAreRetryable() {
        assertTrue(RequestPolicy.retryableStatus(408));
        assertTrue(RequestPolicy.retryableStatus(425));
        assertTrue(RequestPolicy.retryableStatus(429));
        assertTrue(RequestPolicy.retryableStatus(500));
        assertTrue(RequestPolicy.retryableStatus(503));
        assertTrue(RequestPolicy.retryableStatus(599));
        assertFalse(RequestPolicy.retryableStatus(400));
        assertFalse(RequestPolicy.retryableStatus(401));
        assertFalse(RequestPolicy.retryableStatus(404));
        assertFalse(RequestPolicy.retryableStatus(600));
    }

    @Test
    public void backoffGrowsAndCaps() {
        assertEquals(1200, RequestPolicy.backoffMs(0));
        assertEquals(1200, RequestPolicy.backoffMs(1));
        assertEquals(2400, RequestPolicy.backoffMs(2));
        assertEquals(4800, RequestPolicy.backoffMs(3));
        assertEquals(6000, RequestPolicy.backoffMs(4));
        assertEquals(6000, RequestPolicy.backoffMs(20));
    }

    @Test
    public void retryAfterHonorsHeaderAndClamps() {
        assertEquals(1200, RequestPolicy.retryAfterMs(null));
        assertEquals(1200, RequestPolicy.retryAfterMs("  "));
        assertEquals(1200, RequestPolicy.retryAfterMs("not-a-number"));
        assertEquals(2000, RequestPolicy.retryAfterMs("2"));
        assertEquals(200, RequestPolicy.retryAfterMs("0"));
        assertEquals(8000, RequestPolicy.retryAfterMs("30"));
        assertEquals(3000, RequestPolicy.retryAfterMs("bad", 3000));
    }
}
