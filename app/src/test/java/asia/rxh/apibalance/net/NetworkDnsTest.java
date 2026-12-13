package asia.rxh.apibalance.net;

import asia.rxh.apibalance.net.NetworkDns;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;

/** DNS/双栈策略的纯 JVM 回归测试，不依赖 Android Context。 */
public class NetworkDnsTest {

    private static InetAddress v4(String s) throws Exception {
        return InetAddress.getByName(s);
    }

    private static InetAddress v6(String s) throws Exception {
        return InetAddress.getByName(s);
    }

    @Test
    public void normalizesDohUrls() {
        assertEquals("https://dns.example.com/dns-query",
                NetworkDns.normalizeDohUrl("dns.example.com"));
        assertEquals("https://dns.google/dns-query",
                NetworkDns.normalizeDohUrl("https://dns.google/dns-query"));
        assertEquals("https://dns.example.com/dns-query",
                NetworkDns.normalizeDohUrl("https://dns.example.com/"));
        assertTrue(NetworkDns.isValidDohUrl("https://dns.example.com/dns-query"));
    }

    @Test
    public void rejectsUnsafeDohUrls() {
        assertNull(NetworkDns.normalizeDohUrl("http://dns.example.com/dns-query"));
        assertNull(NetworkDns.normalizeDohUrl("https://user:pass@dns.example.com/dns-query"));
        assertNull(NetworkDns.normalizeDohUrl(""));
        assertNull(NetworkDns.normalizeDohUrl("   "));
        assertNull(NetworkDns.normalizeDohUrl("ftp://dns.example.com/dns-query"));
    }

    @Test
    public void strictFamilyFiltersOtherFamily() throws Exception {
        List<InetAddress> all = Arrays.asList(v4("1.1.1.1"), v6("2606:4700:4700::1111"));
        List<InetAddress> only4 = NetworkDns.order(all, NetworkDns.IP_V4_ONLY);
        assertEquals(1, only4.size());
        assertTrue(only4.get(0) instanceof Inet4Address);

        List<InetAddress> only6 = NetworkDns.order(all, NetworkDns.IP_V6_ONLY);
        assertEquals(1, only6.size());
        assertTrue(only6.get(0) instanceof Inet6Address);
    }

    @Test
    public void preferencePutsSelectedFamilyFirst() throws Exception {
        List<InetAddress> all = Arrays.asList(v6("2606:4700:4700::1111"), v4("1.1.1.1"));
        List<InetAddress> prefer4 = NetworkDns.order(all, NetworkDns.IP_V4_FIRST);
        assertTrue(prefer4.get(0) instanceof Inet4Address);

        List<InetAddress> prefer6 = NetworkDns.order(all, NetworkDns.IP_V6_FIRST);
        assertTrue(prefer6.get(0) instanceof Inet6Address);
    }

    @Test(expected = UnknownHostException.class)
    public void strictFamilyWithoutMatchingRecordFailsClearly() throws Exception {
        NetworkDns.order(Arrays.asList(v4("1.1.1.1")), NetworkDns.IP_V6_ONLY);
    }

    @Test
    public void preferModesUseSingleFamilyThenFallback() {
        assertEquals(NetworkDns.IP_V4_ONLY, NetworkDns.initialMode(NetworkDns.IP_V4_FIRST));
        assertEquals(NetworkDns.IP_V6_ONLY, NetworkDns.initialMode(NetworkDns.IP_V6_FIRST));
        assertEquals(NetworkDns.IP_V6_ONLY, NetworkDns.fallbackMode(NetworkDns.IP_V4_FIRST));
        assertEquals(NetworkDns.IP_V4_ONLY, NetworkDns.fallbackMode(NetworkDns.IP_V6_FIRST));
        assertEquals(-1, NetworkDns.fallbackMode(NetworkDns.IP_AUTO));
        assertEquals(NetworkDns.IP_AUTO, NetworkDns.initialMode(NetworkDns.IP_AUTO));
        assertEquals(NetworkDns.IP_V4_ONLY, NetworkDns.initialMode(NetworkDns.IP_V4_ONLY));
    }
}
