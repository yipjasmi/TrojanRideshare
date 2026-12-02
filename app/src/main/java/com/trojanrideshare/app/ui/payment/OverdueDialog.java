package com.trojanrideshare.app.ui.payment;

import android.app.Activity;
import android.content.Intent;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.trojanrideshare.app.R;

/** Explains why creating or joining a ride was blocked and offers a way to pay. */
public final class OverdueDialog {
    private OverdueDialog() {}

    public static void show(Activity activity, String message) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.overdue_blocked_title)
                .setMessage(message)
                .setPositiveButton(R.string.overdue_blocked_open_payments, (dialog, which) ->
                        activity.startActivity(new Intent(activity, PaymentsActivity.class)))
                .setNegativeButton(R.string.overdue_blocked_dismiss, null)
                .show();
    }
}
