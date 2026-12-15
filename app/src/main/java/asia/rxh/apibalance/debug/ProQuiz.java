package asia.rxh.apibalance.debug;

import asia.rxh.apibalance.R;
import asia.rxh.apibalance.util.Diag;
import asia.rxh.apibalance.ui.UiDialog;

/*
 * Copyright (c) 2026, 软小寒
 * SPDX-License-Identifier: BSD-3-Clause
 */

import android.app.Activity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** 开启专业模式前的安全小测验。 */
public final class ProQuiz {

    private static final int TOTAL = 3;

    /** 题库资源：{题干, 选项A, 选项B, 选项C}，正确项固定为 B。 */
    private static final int[] Q_IDS = {
            R.string.quiz_q1, R.string.quiz_q2, R.string.quiz_q3,
            R.string.quiz_q4, R.string.quiz_q5};
    private static final int[][] OPT_IDS = {
            {R.string.quiz_1_a, R.string.quiz_1_b, R.string.quiz_1_c},
            {R.string.quiz_2_a, R.string.quiz_2_b, R.string.quiz_2_c},
            {R.string.quiz_3_a, R.string.quiz_3_b, R.string.quiz_3_c},
            {R.string.quiz_4_a, R.string.quiz_4_b, R.string.quiz_4_c},
            {R.string.quiz_5_a, R.string.quiz_5_b, R.string.quiz_5_c}};

    private ProQuiz() {
    }

    private static String[][] pool(Activity act) {
        String[][] out = new String[Q_IDS.length][5];
        for (int i = 0; i < Q_IDS.length; i++) {
            out[i][0] = act.getString(Q_IDS[i]);
            out[i][1] = act.getString(OPT_IDS[i][0]);
            out[i][2] = act.getString(OPT_IDS[i][1]);
            out[i][3] = act.getString(OPT_IDS[i][2]);
            out[i][4] = "1";
        }
        return out;
    }

    public static void start(final Activity act, final Runnable onPass) {
        start(act, onPass, null);
    }

    /** onFinish 无论答对答错都会走一次。 */
    public static void start(final Activity act, final Runnable onPass, final Runnable onFinish) {
        if (act == null) return;
        String[][] pool = pool(act);
        List<Integer> idx = new ArrayList<Integer>();
        for (int i = 0; i < pool.length; i++) idx.add(i);
        Collections.shuffle(idx, new Random(System.nanoTime()));
        int[] picked = new int[Math.min(TOTAL, idx.size())];
        for (int i = 0; i < picked.length; i++) picked[i] = idx.get(i);
        ask(act, pool, picked, 0, 0, onPass, onFinish);
    }

    private static void ask(final Activity act, final String[][] pool, final int[] picked,
                            final int step, final int score, final Runnable onPass,
                            final Runnable onFinish) {
        if (step >= picked.length) {
            if (score >= picked.length) {
                UiDialog.showConfirm(act, act.getString(R.string.quiz_pass),
                        act.getString(R.string.quiz_pass_desc),
                        act.getString(R.string.h_004), null,
                        () -> {
                            if (onPass != null) onPass.run();
                            if (onFinish != null) onFinish.run();
                        }, null);
            } else {
                UiDialog.showConfirm(act, act.getString(R.string.quiz_fail),
                        act.getString(R.string.quiz_fail_desc),
                        act.getString(R.string.h_004), null,
                        () -> {
                            if (onFinish != null) onFinish.run();
                        }, null);
            }
            return;
        }
        String[] q = pool[picked[step]];
        final int correct = Integer.parseInt(q[4]);
        // 选项每次重新打乱
        List<Integer> order = new ArrayList<Integer>();
        for (int i = 1; i <= 3; i++) order.add(i);
        Collections.shuffle(order, new Random(System.nanoTime() + step));
        final String[] shown = new String[]{
                q[order.get(0)], q[order.get(1)], q[order.get(2)]};
        final int correctShown = order.indexOf(correct + 1);
        final int no = step + 1;
        UiDialog.showPicker(act, no + "/" + picked.length + "  " + q[0], shown, -1, which -> {
            if (which == correctShown) {
                ask(act, pool, picked, step + 1, score + 1, onPass, onFinish);
            } else {
                UiDialog.showConfirm(act, act.getString(R.string.quiz_wrong),
                        act.getString(R.string.quiz_wrong_desc),
                        act.getString(R.string.h_004), null, null, null);
            }
        });
    }
}

