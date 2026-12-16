package asia.rxh.apibalance.util;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** 全局后台线程池（v1.5 架构升级）：替代散落各处的 new Thread，统一线程命名、统一守护线程、避免无上限创建线程导致的调度与内存问题。 */
public final class AppExecutors {

    private static final AtomicInteger SEQ = new AtomicInteger(1);

    /** IO 池按核心数扩到 4~8 个线程：原来固定 4 个，多账号并发刷新时后提交的任务只能干等。 */
    private static final int IO_THREADS = Math.max(4, Math.min(8, Runtime.getRuntime().availableProcessors()));

    private static final ExecutorService IO = new ThreadPoolExecutor(
            IO_THREADS, IO_THREADS, 30L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(), r -> {
                Thread t = new Thread(r, "rxh-io-" + SEQ.getAndIncrement());
                t.setDaemon(true);
                return t;
            });

    static {
        // 空闲时允许回收核心线程，低端机/省电模式下不常驻 8 个线程。
        ((ThreadPoolExecutor) IO).allowCoreThreadTimeOut(true);
    }

    private AppExecutors() {
    }

    /** 网络/文件等阻塞型任务统一提交到这里。 */
    public static ExecutorService io() {
        return IO;
    }
}
