/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FloatDragTrackerTest {

    @Test
    public void belowSlopDoesNotStartDrag() {
        FloatDragTracker t = new FloatDragTracker();
        t.begin(500f, 800f, 300, 400);
        assertFalse(t.move(505f, 803f, 24));
        assertFalse(t.isDragging());
        assertEquals(300, t.targetX());
        assertEquals(400, t.targetY());
    }

    @Test
    public void crossingSlopStartsContinuouslyWithoutJump() {
        FloatDragTracker t = new FloatDragTracker();
        t.begin(500f, 800f, 300, 400);
        // 水平移动 25px，slop=24px：起拖第一帧理论位移只有 1px，不应整段跳 25px。
        assertTrue(t.move(525f, 800f, 24));
        assertTrue(t.isDragging());
        assertEquals(301, t.targetX());
        assertEquals(400, t.targetY());
    }

    @Test
    public void followsOneToOneAfterDragStarts() {
        FloatDragTracker t = new FloatDragTracker();
        t.begin(500f, 800f, 300, 400);
        t.move(524f, 800f, 24);
        t.move(624f, 900f, 24);
        assertEquals(400, t.targetX());
        assertEquals(500, t.targetY());
    }

    @Test
    public void diagonalDragKeepsDirection() {
        FloatDragTracker t = new FloatDragTracker();
        t.begin(100f, 100f, 0, 0);
        // 3-4-5 方向，距离 50，slop 25：锚点正好在中点，位移 25 → 分量 (15, 20)
        assertTrue(t.move(130f, 140f, 25));
        assertEquals(15, t.targetX());
        assertEquals(20, t.targetY());
    }

    @Test
    public void clampKeepsWindowInsideScreen() {
        assertEquals(0, FloatDragTracker.clamp(-90, 0, 720));
        assertEquals(720, FloatDragTracker.clamp(999, 0, 720));
        assertEquals(320, FloatDragTracker.clamp(320, 0, 720));
    }
}
