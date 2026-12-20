/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.net;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;

/** 取消信号必须同步停掉正在进行的请求与后续重试。 */
public class RequestCancelTest {

    private static Call newCall() {
        return new OkHttpClient().newCall(new Request.Builder().url("https://example.com/").build());
    }

    @Test
    public void cancelCancelsRegisteredCallAndRejectsNewOnes() {
        RequestCancel signal = new RequestCancel();
        Call first = newCall();
        assertTrue(signal.register(first));
        signal.cancel();
        assertTrue(signal.isCancelled());
        assertTrue(first.isCanceled());

        Call second = newCall();
        assertFalse(signal.register(second));
        assertTrue(second.isCanceled());
    }

    @Test
    public void throwIfCancelledThrowsCanceledException() throws Exception {
        RequestCancel signal = new RequestCancel();
        signal.throwIfCancelled();
        signal.cancel();
        try {
            RequestCancel.throwIfCancelled(signal);
            fail("expected CanceledException");
        } catch (RequestCancel.CanceledException expected) {
            assertTrue(RequestCancel.isCanceled(expected));
        }
    }

    @Test
    public void sleepStopsImmediatelyWhenAlreadyCancelled() throws Exception {
        RequestCancel signal = new RequestCancel();
        signal.cancel();
        try {
            RequestPolicy.sleep(5000, signal);
            fail("expected CanceledException");
        } catch (RequestCancel.CanceledException expected) {
            assertTrue(RequestCancel.isCanceled(expected));
        }
    }

    @Test
    public void canceledExceptionIsRecognizedFromOkHttpStyleMessage() {
        assertTrue(RequestCancel.isCanceled(new java.io.IOException("Canceled")));
        assertTrue(RequestCancel.isCanceled(new java.io.IOException("canceled")));
        assertFalse(RequestCancel.isCanceled(new java.io.IOException("timeout")));
    }
}
