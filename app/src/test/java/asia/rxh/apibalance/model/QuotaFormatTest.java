package asia.rxh.apibalance.model;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 配额重置时间是各服务商 JSON 里常见的 ISO-8601 字符串，不能依赖 API 24+ 的 X 日期模式。 */
public class QuotaFormatTest {

    @Test
    public void parsesRfc3339UtcAndOffset() {
        long z = QuotaFormat.parseMillis("2026-12-31T23:59:59Z");
        long off = QuotaFormat.parseMillis("2027-01-01T07:59:59+08:00");
        assertEquals(z, off);
        assertTrue(z > 0);
    }

    @Test
    public void parsesFractionalSecondsAndNegativeOffset() {
        long a = QuotaFormat.parseMillis("2026-12-31T23:59:59.123456Z");
        long b = QuotaFormat.parseMillis("2026-12-31T23:59:59.123Z");
        assertEquals(b, a);
        long local = QuotaFormat.parseMillis("2026-12-31T18:59:59.123-05:00");
        assertEquals(b, local);
    }

    @Test
    public void parsesUnixSecondsAndMillis() {
        assertEquals(1798761599000L, QuotaFormat.parseMillis("1798761599"));
        assertEquals(1798761599000L, QuotaFormat.parseMillis("1798761599000"));
    }

    @Test
    public void handlesLowercaseAndCompactOffset() {
        long a = QuotaFormat.parseMillis("2026-12-31t23:59:59.123456z");
        long b = QuotaFormat.parseMillis("2026-12-31T23:59:59.123Z");
        assertEquals(b, a);
        long c = QuotaFormat.parseMillis("2027-01-01T07:59:59.123+0800");
        assertEquals(b, c);
    }

    @Test
    public void rejectsOverlongUntrustedInput() {
        StringBuilder sb = new StringBuilder("2026-12-31T23:59:59.");
        for (int i = 0; i < 5000; i++) sb.append('9');
        sb.append('Z');
        assertEquals(-1L, QuotaFormat.parseMillis(sb.toString()));
        assertEquals(-1L, QuotaFormat.parseMillis("2026-12-31T23:59:59.123+08:0"));
    }
}
