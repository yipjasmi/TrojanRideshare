package com.trojanrideshare.app.service.payment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.trojanrideshare.app.model.Payment;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** White-box tests for the overdue-payment check that blocks new rides (SRS 6.1 d, step 8). */
public class OverduePaymentGateTest {
    private static final String RIDER = "rider";
    private static final String ORGANIZER = "organizer";
    private static final long NOW = 1_800_000_000_000L;
    private static final long DAY = TimeUnit.DAYS.toMillis(1);

    @Test
    public void overdueShares_includesAnUnpaidShareAtExactlyTheApprovalPeriod() {
        Payment share = share(RIDER, ORGANIZER, 12.5, false, NOW - 7 * DAY);

        List<Payment> overdue =
                OverduePaymentGate.overdueShares(Collections.singletonList(share), RIDER, NOW);

        assertEquals(1, overdue.size());
    }

    @Test
    public void overdueShares_skipsAShareStillInsideTheApprovalPeriod() {
        Payment share = share(RIDER, ORGANIZER, 12.5, false, NOW - 7 * DAY + 1);

        assertTrue(OverduePaymentGate
                .overdueShares(Collections.singletonList(share), RIDER, NOW).isEmpty());
    }

    @Test
    public void overdueShares_skipsPaidSharesTheOrganizersOwnShareAndOtherUsers() {
        List<Payment> shares = Arrays.asList(
                share(RIDER, ORGANIZER, 10, true, NOW - 30 * DAY),
                share(ORGANIZER, ORGANIZER, 10, false, NOW - 30 * DAY),
                share("someone-else", ORGANIZER, 10, false, NOW - 30 * DAY),
                null
        );

        assertTrue(OverduePaymentGate.overdueShares(shares, RIDER, NOW).isEmpty());
        assertTrue(OverduePaymentGate.overdueShares(shares, ORGANIZER, NOW).isEmpty());
    }

    @Test
    public void overdueShares_handlesNullInputsAndAMissingAssignedTime() {
        assertTrue(OverduePaymentGate.overdueShares(null, RIDER, NOW).isEmpty());
        assertTrue(OverduePaymentGate.overdueShares(Collections.emptyList(), null, NOW).isEmpty());
        Payment unassigned = share(RIDER, ORGANIZER, 10, false, NOW);
        unassigned.assignedAt = null;
        assertTrue(OverduePaymentGate
                .overdueShares(Collections.singletonList(unassigned), RIDER, NOW).isEmpty());
    }

    @Test
    public void blockedMessage_namesTheRideForOneShare() {
        Payment share = share(RIDER, ORGANIZER, 12.5, false, NOW - 8 * DAY);
        share.rideTitle = "LAX run";

        assertEquals(
                "You owe $12.50 for your share of \"LAX run\". Pay it and mark it paid in"
                        + " Payments before you create or join another ride.",
                OverduePaymentGate.blockedMessage(Collections.singletonList(share))
        );
    }

    @Test
    public void blockedMessage_totalsSeveralSharesAndFallsBackForBlankTitles() {
        Payment first = share(RIDER, ORGANIZER, 10, false, NOW - 8 * DAY);
        Payment second = share(RIDER, ORGANIZER, 5.25, false, NOW - 9 * DAY);
        assertEquals(
                "You owe $15.25 for 2 overdue shares. Pay it and mark it paid in Payments"
                        + " before you create or join another ride.",
                OverduePaymentGate.blockedMessage(Arrays.asList(first, second))
        );

        first.rideTitle = "   ";
        assertTrue(OverduePaymentGate.blockedMessage(Collections.singletonList(first))
                .contains("\"Untitled ride\""));
    }

    @Test
    public void check_clearsABlankUserWithoutLoading() {
        GateResult result = new GateResult();

        new OverduePaymentGate(null).check("  ", result);

        assertTrue(result.cleared);
        assertNull(result.blocked);
    }

    private static Payment share(
            String userId,
            String organizerId,
            double amount,
            boolean paid,
            long assignedMillis
    ) {
        Payment share = new Payment();
        share.rideId = "ride-1";
        share.userId = userId;
        share.organizerId = organizerId;
        share.amount = amount;
        share.paid = paid;
        share.assignedAt = new Timestamp(new Date(assignedMillis));
        return share;
    }

    private static final class GateResult implements OverduePaymentGate.Callback {
        private boolean cleared;
        private String blocked;

        @Override
        public void onClear() {
            cleared = true;
        }

        @Override
        public void onBlocked(String message) {
            blocked = message;
        }
    }
}
