/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Test;

/** 认证请求头清理与火山签名范围的回归。 */
public class NetworkClientAuthTest {

    @Test
    public void cleanKeyStripsBearerAndFullAuthorizationHeader() {
        assertEquals("sk-abc", NetworkClient.cleanKey("sk-abc"));
        assertEquals("sk-abc", NetworkClient.cleanKey("Bearer sk-abc"));
        assertEquals("sk-abc", NetworkClient.cleanKey("Authorization: sk-abc"));
        assertEquals("sk-abc", NetworkClient.cleanKey("Authorization: Bearer sk-abc"));
    }

    @Test
    public void volcSignerUsesBillingServiceRegion() {
        Map<String, String> headers = NetworkClient.VolcSigner.headers("ak-test", "sk-test");
        assertTrue(headers.get("Authorization").contains("/cn-beijing/billing/request"));
    }
}
