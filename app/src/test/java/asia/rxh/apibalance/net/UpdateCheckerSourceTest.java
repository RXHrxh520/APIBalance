package asia.rxh.apibalance.net;

import asia.rxh.apibalance.net.UpdateChecker;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 更新包下载的域名白名单：GitHub / Gitee 放行，仿冒域名必须拒绝。 */
public class UpdateCheckerSourceTest {

    @Test
    public void allowsGithubAndGiteeHosts() {
        assertTrue(UpdateChecker.isAllowedHostName("github.com"));
        assertTrue(UpdateChecker.isAllowedHostName("objects.githubusercontent.com"));
        assertTrue(UpdateChecker.isAllowedHostName("gh-proxy.com"));
        assertTrue(UpdateChecker.isAllowedHostName("gitee.com"));
        assertTrue(UpdateChecker.isAllowedHostName("foruda.gitee.com"));
        assertTrue(UpdateChecker.isAllowedHostName("FORUDA.GITEE.COM"));
    }

    @Test
    public void rejectsLookalikeHosts() {
        assertFalse(UpdateChecker.isAllowedHostName(null));
        assertFalse(UpdateChecker.isAllowedHostName("evil.com"));
        assertFalse(UpdateChecker.isAllowedHostName("evil-gitee.com"));
        assertFalse(UpdateChecker.isAllowedHostName("gitee.com.evil.com"));
        assertFalse(UpdateChecker.isAllowedHostName("github.com.cn"));
    }
}
