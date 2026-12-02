package com.trojanrideshare.app.service.payment;

import com.google.firebase.Timestamp;
import com.trojanrideshare.app.model.Notification;
import com.trojanrideshare.app.model.OrganizerRideSummary;
import com.trojanrideshare.app.model.Payment;
import com.trojanrideshare.app.model.Ride;
import com.trojanrideshare.app.util.DisplayText;
import com.trojanrideshare.app.util.Money;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class PaymentNotifications {
    // Same text as search_untitled_ride, which the payment screens show, so change both.
    static final String UNTITLED_RIDE = "Untitled ride";

    private PaymentNotifications() {}

    static List<Notification> shareAssigned(
            Ride before,
            List<String> participants,
            long[] shares,
            Map<String, String> names
    ) {
        // Only saving a split sets finalCost, so a ride that already had one is being re-split.
        String change = before.finalCost == null ? " is " : " was updated to ";
        String organizer = nameOf(names, before.organizerId, "the organizer");
        List<Notification> notifications = new ArrayList<>();
        for (int index = 0; index < shares.length; index++) {
            String userId = participants.get(index);
            if (Objects.equals(userId, before.organizerId) || shares[index] <= 0) {
                continue;
            }
            notifications.add(notification(
                    userId,
                    Notification.TYPE_SHARE_ASSIGNED,
                    before.id,
                    "Your share of " + quoted(before.title) + change + Money.format(shares[index])
                            + ". Pay " + organizer + " and mark it paid."
            ));
        }
        return notifications;
    }

    static List<Notification> sharePaid(Payment before, Map<String, String> names) {
        if (before.paid || Objects.equals(before.userId, before.organizerId)) {
            return Collections.emptyList();
        }
        return Collections.singletonList(notification(
                before.organizerId,
                Notification.TYPE_SHARE_PAID,
                before.rideId,
                nameOf(names, before.userId, "A rider") + " marked their "
                        + Money.format(Money.toCents(before.amount)) + " share of "
                        + quoted(before.rideTitle) + " as paid."
        ));
    }

    static List<Notification> shareFlagged(Payment before, Map<String, String> names) {
        if (before.flagged || Objects.equals(before.userId, before.organizerId)) {
            return Collections.emptyList();
        }
        return Collections.singletonList(notification(
                before.userId,
                Notification.TYPE_SHARE_FLAGGED,
                before.rideId,
                nameOf(names, before.organizerId, "The organizer") + " flagged your unpaid "
                        + Money.format(Money.toCents(before.amount)) + " share of "
                        + quoted(before.rideTitle) + "."
        ));
    }

    static final String ALL_PAID_ID_PREFIX = "allPaid_";

    /** The fixed id that keeps a ride's "everyone paid" notice from being sent twice. */
    static String allPaidId(String rideId) {
        return ALL_PAID_ID_PREFIX + rideId;
    }

    /**
     * SRS 6.1 d, end situation: tells the organizer once every rider on a ride has paid. Rides
     * with no riders, or no final cost yet, have nothing to settle.
     */
    static List<Notification> allPaid(List<OrganizerRideSummary> summaries) {
        if (summaries == null) {
            return Collections.emptyList();
        }
        List<Notification> notifications = new ArrayList<>();
        for (OrganizerRideSummary summary : summaries) {
            if (summary == null
                    || summary.ride == null
                    || summary.ride.id == null
                    || summary.needsFinalCost
                    || summary.riders == 0
                    || summary.ridersPaid < summary.riders) {
                continue;
            }
            String riders = summary.riders == 1
                    ? "Your rider has"
                    : "All " + summary.riders + " riders have";
            notifications.add(notification(
                    summary.ride.organizerId,
                    Notification.TYPE_ALL_PAID,
                    summary.ride.id,
                    riders + " paid their share of " + quoted(summary.ride.title)
                            + ". You're fully reimbursed."
            ));
        }
        return notifications;
    }

    private static Notification notification(
            String userId,
            String type,
            String rideId,
            String message
    ) {
        Notification notification = new Notification();
        notification.userId = userId;
        notification.type = type;
        notification.rideId = rideId;
        notification.message = message;
        notification.read = false;
        notification.createdAt = Timestamp.now();
        return notification;
    }

    // Titles and names are written by other students, so line breaks, direction marks and
    // runaway lengths could make a notification read like something it isn't.
    static final int MAX_TITLE_LENGTH = 60;
    static final int MAX_NAME_LENGTH = 40;

    private static String quoted(String title) {
        String cleaned = DisplayText.clean(title, MAX_TITLE_LENGTH);
        return "\"" + (cleaned.isEmpty() ? UNTITLED_RIDE : cleaned) + "\"";
    }

    private static String nameOf(Map<String, String> names, String userId, String fallback) {
        String name = DisplayText.clean(names.get(userId), MAX_NAME_LENGTH);
        return name.isEmpty() ? fallback : name;
    }
}
