package com.trojanrideshare.app.service.payment;

import com.trojanrideshare.app.data.payment.PaymentDataAccess;
import com.trojanrideshare.app.data.payment.PaymentRepository;
import com.trojanrideshare.app.model.Payment;
import com.trojanrideshare.app.util.Money;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * SRS 6.1 d, step 8: a rider with a share that is past the approval period cannot create or join
 * another ride until they pay it. Organizers' own shares never count, since they paid the driver.
 */
public class OverduePaymentGate {
    public interface Callback {
        /** No overdue shares, or the check could not run. Go ahead. */
        void onClear();

        /** The user owes at least one overdue share. {@code message} says what to pay. */
        void onBlocked(String message);
    }

    private final PaymentRepository repository;

    public OverduePaymentGate() {
        this(new PaymentDataAccess());
    }

    /** Also lets tests in other packages stand in a gate with a fixed answer. */
    public OverduePaymentGate(PaymentRepository repository) {
        this.repository = repository;
    }

    public void check(String userId, Callback callback) {
        if (userId == null || userId.trim().isEmpty()) {
            callback.onClear();
            return;
        }
        repository.loadSharesFor(userId.trim(), new PaymentRepository.SharesCallback() {
            @Override
            public void onSuccess(List<Payment> shares) {
                List<Payment> overdue =
                        overdueShares(shares, userId.trim(), System.currentTimeMillis());
                if (overdue.isEmpty()) {
                    callback.onClear();
                } else {
                    callback.onBlocked(blockedMessage(overdue));
                }
            }

            // Failing open: the create or join that follows needs the network too, and will
            // report the real problem. A lookup hiccup should not lock out a rider who owes nothing.
            @Override
            public void onError(Exception exception) {
                callback.onClear();
            }
        });
    }

    /** The user's unpaid shares, as a rider, that are past the approval period. */
    public static List<Payment> overdueShares(List<Payment> shares, String userId, long nowMillis) {
        if (shares == null || userId == null) {
            return Collections.emptyList();
        }
        List<Payment> overdue = new ArrayList<>();
        for (Payment share : shares) {
            if (share == null
                    || !Objects.equals(share.userId, userId)
                    || Objects.equals(share.organizerId, userId)) {
                continue;
            }
            if (share.isOverdue(nowMillis)) {
                overdue.add(share);
            }
        }
        return overdue;
    }

    static String blockedMessage(List<Payment> overdue) {
        long totalCents = 0;
        for (Payment share : overdue) {
            totalCents += Money.toCents(share.amount);
        }
        String rides = overdue.size() == 1
                ? "your share of " + titleOf(overdue.get(0))
                : overdue.size() + " overdue shares";
        return "You owe " + Money.format(totalCents) + " for " + rides
                + ". Pay it and mark it paid in Payments before you create or join another ride.";
    }

    private static String titleOf(Payment share) {
        String title = share.rideTitle == null ? "" : share.rideTitle.trim();
        return "\"" + (title.isEmpty() ? PaymentNotifications.UNTITLED_RIDE : title) + "\"";
    }
}
