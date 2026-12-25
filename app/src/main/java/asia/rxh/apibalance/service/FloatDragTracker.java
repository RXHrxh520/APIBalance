/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

package asia.rxh.apibalance.service;

/**
 * 悬浮球拖拽的纯数学状态机：不依赖 Android，方便单测。
 * 规则：移动距离未超过系统 touch slop 不视为拖动；越过阈值时把锚点放在刚好 slop 的位置，
 * 这样起拖那一帧从 0 平移连续增长，不跳、不弹。
 */
final class FloatDragTracker {
    private float downX, downY;
    private float anchorX, anchorY;
    private int startX, startY;
    private int targetX, targetY;
    private boolean dragging;

    void begin(float rawX, float rawY, int currentX, int currentY) {
        downX = rawX;
        downY = rawY;
        anchorX = rawX;
        anchorY = rawY;
        startX = currentX;
        startY = currentY;
        targetX = currentX;
        targetY = currentY;
        dragging = false;
    }

    boolean isDragging() {
        return dragging;
    }

    /** 返回 true 表示已经进入/处于拖拽状态，可读取 target 位置。 */
    boolean move(float rawX, float rawY, int touchSlop) {
        float dx = rawX - downX;
        float dy = rawY - downY;
        if (!dragging) {
            double dist = Math.hypot(dx, dy);
            if (dist < Math.max(1, touchSlop)) return false;
            dragging = true;
            // 刚好越过 slop 的点作为跟手锚点，避免阈值触发瞬间跳一段距离。
            float k = (float) (Math.max(1, touchSlop) / dist);
            anchorX = downX + dx * k;
            anchorY = downY + dy * k;
            // 以刚好越过 slop 的点作为锚点，第一帧位移从 0 连续增长。
            targetX = Math.round(startX + (rawX - anchorX));
            targetY = Math.round(startY + (rawY - anchorY));
            return true;
        }
        targetX = Math.round(startX + (rawX - anchorX));
        targetY = Math.round(startY + (rawY - anchorY));
        return true;
    }

    int targetX() {
        return targetX;
    }

    int targetY() {
        return targetY;
    }

    static int clamp(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
