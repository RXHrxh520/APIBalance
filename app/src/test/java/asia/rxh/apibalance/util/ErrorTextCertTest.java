package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.security.cert.CertPathValidatorException;
import java.security.cert.CertificateExpiredException;

import javax.net.ssl.SSLHandshakeException;

import org.junit.Test;

/** 证书类失败的识别：只认证书特征，别把普通网络错误也算进去。 */
public class ErrorTextCertTest {

    @Test
    public void expiredCertificateIsDetected() {
        assertTrue(ErrorText.isCertificateFailure(new CertificateExpiredException()));
    }

    @Test
    public void certificateBuriedInCauseChainIsDetected() {
        IOException cause = new IOException(
                new CertPathValidatorException("certificate has expired"));
        assertTrue(ErrorText.isCertificateFailure(new SSLHandshakeException("handshake failed").initCause(cause)));
    }

    @Test
    public void handshakeMessageMentioningCertificateIsDetected() {
        SSLHandshakeException e = new SSLHandshakeException(
                "Trust anchor for certification path not found.");
        assertTrue(ErrorText.isCertificateFailure(e));
    }

    @Test
    public void plainNetworkErrorsAreNotCertificates() {
        assertFalse(ErrorText.isCertificateFailure(new SocketTimeoutException("timeout")));
        assertFalse(ErrorText.isCertificateFailure(new UnknownHostException("api.example.com")));
        assertFalse(ErrorText.isCertificateFailure(new IOException("connection reset")));
        assertFalse(ErrorText.isCertificateFailure(null));
    }

    @Test
    public void unrelatedHandshakeFailureIsNotReportedAsCertificate() {
        assertFalse(ErrorText.isCertificateFailure(new SSLHandshakeException("protocol version")));
        assertFalse(ErrorText.isCertificateFailure(new SSLHandshakeException(
                "SSL handshake aborted: ssl=0x1234: Failure in SSL library")));
        assertTrue(ErrorText.isTlsHandshakeFailure(new SSLHandshakeException("protocol version")));
    }

    @Test
    public void selfReferencingCauseDoesNotLoop() {
        // initCause 禁止自引用，只能靠覆盖 getCause 造出这种异常链。
        Throwable loop = new IOException("loop") {
            @Override
            public synchronized Throwable getCause() {
                return this;
            }
        };
        assertFalse(ErrorText.isCertificateFailure(loop));
    }
}
