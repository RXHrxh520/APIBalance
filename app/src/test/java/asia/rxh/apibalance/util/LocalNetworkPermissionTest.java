package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Android 17 本地网络权限的主机分类：只对本地地址提示授权，公网域名不打扰。 */
public class LocalNetworkPermissionTest {

    @Test
    public void recognizesLocalHosts() {
        assertTrue(LocalNetworkPermission.isLocalHost("localhost"));
        assertTrue(LocalNetworkPermission.isLocalHost("127.0.0.1"));
        assertTrue(LocalNetworkPermission.isLocalHost("10.0.0.8"));
        assertTrue(LocalNetworkPermission.isLocalHost("172.20.1.2"));
        assertTrue(LocalNetworkPermission.isLocalHost("192.168.1.30"));
        assertTrue(LocalNetworkPermission.isLocalHost("169.254.10.2"));
        assertTrue(LocalNetworkPermission.isLocalHost("[::1]"));
        assertTrue(LocalNetworkPermission.isLocalHost("fd12:3456::1"));
        assertTrue(LocalNetworkPermission.isLocalHost("fe80::1"));
        assertTrue(LocalNetworkPermission.isLocalHost("nas.local"));
        assertTrue(LocalNetworkPermission.isLocalHost("router"));
    }

    @Test
    public void publicHostsDoNotAskForPermission() {
        assertFalse(LocalNetworkPermission.isLocalHost("api.deepseek.com"));
        assertFalse(LocalNetworkPermission.isLocalHost("8.8.8.8"));
        assertFalse(LocalNetworkPermission.isLocalHost("172.32.0.1"));
        assertFalse(LocalNetworkPermission.isLocalHost("192.169.1.1"));
        assertFalse(LocalNetworkPermission.isLocalHost(""));
        assertFalse(LocalNetworkPermission.isLocalHost(null));
    }
}
