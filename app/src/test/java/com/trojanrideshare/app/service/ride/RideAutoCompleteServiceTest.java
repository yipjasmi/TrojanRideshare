package com.trojanrideshare.app.service.ride;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.trojanrideshare.app.model.Ride;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** White-box tests for completing rides once they have taken place (SRS 6.1 b, step 12). */
public class RideAutoCompleteServiceTest {
    private static final String ORGANIZER = "organizer";
    private static final long NOW = 1_800_000_000_000L;
    private static final long HOUR = TimeUnit.HOURS.toMillis(1);

    @Test
    public void dueRides_takesActiveRidesExactlyThreeHoursPastDeparture() {
        Ride onTime = ride("a", ORGANIZER, Ride.STATUS_ON_TIME, NOW - 3 * HOUR);
        Ride delayed = ride("b", ORGANIZER, Ride.STATUS_DELAYED, NOW - 10 * HOUR);

        List<Ride> due = RideAutoCompleteService.dueRides(
                Arrays.asList(onTime, delayed), ORGANIZER, at(NOW));

        assertEquals(Arrays.asList(onTime, delayed), due);
    }

    @Test
    public void dueRides_leavesRidesInsideTheGraceAndFutureRides() {
        List<Ride> rides = Arrays.asList(
                ride("a", ORGANIZER, Ride.STATUS_ON_TIME, NOW - 3 * HOUR + 1),
                ride("b", ORGANIZER, Ride.STATUS_ON_TIME, NOW + HOUR)
        );

        assertTrue(RideAutoCompleteService.dueRides(rides, ORGANIZER, at(NOW)).isEmpty());
    }

    @Test
    public void dueRides_skipsFinalRidesOtherOrganizersAndBrokenRows() {
        Ride noDeparture = ride("d", ORGANIZER, Ride.STATUS_ON_TIME, NOW);
        noDeparture.departureTime = null;
        Ride noId = ride(null, ORGANIZER, Ride.STATUS_ON_TIME, NOW - 5 * HOUR);
        List<Ride> rides = Arrays.asList(
                ride("a", ORGANIZER, Ride.STATUS_COMPLETED, NOW - 5 * HOUR),
                ride("b", ORGANIZER, Ride.STATUS_CANCELLED, NOW - 5 * HOUR),
                ride("c", "someone-else", Ride.STATUS_ON_TIME, NOW - 5 * HOUR),
                noDeparture,
                noId,
                null
        );

        assertTrue(RideAutoCompleteService.dueRides(rides, ORGANIZER, at(NOW)).isEmpty());
        assertTrue(RideAutoCompleteService.dueRides(null, ORGANIZER, at(NOW)).isEmpty());
        assertTrue(RideAutoCompleteService.dueRides(rides, null, at(NOW)).isEmpty());
    }

    @Test
    public void completeDue_marksSavedRidesCompletedAndReportsOnlyThose() {
        long now = System.currentTimeMillis();
        Ride saved = ride("saved", ORGANIZER, Ride.STATUS_ON_TIME, now - 5 * HOUR);
        Ride refused = ride("refused", ORGANIZER, Ride.STATUS_ON_TIME, now - 5 * HOUR);
        Ride offline = ride("offline", ORGANIZER, Ride.STATUS_DELAYED, now - 5 * HOUR);
        FakeEditRideService edits = new FakeEditRideService();
        List<List<Ride>> done = new ArrayList<>();

        new RideAutoCompleteService(edits).completeDue(
                Arrays.asList(saved, refused, offline), ORGANIZER, done::add);

        assertEquals(3, edits.calls);
        assertEquals(1, done.size());
        assertEquals(Collections.singletonList(saved), done.get(0));
        assertEquals(Ride.STATUS_COMPLETED, saved.status);
        assertEquals(Ride.STATUS_ON_TIME, refused.status);
        assertEquals(Ride.STATUS_DELAYED, offline.status);
    }

    @Test
    public void completeDue_reportsRightAwayWhenNothingIsDue() {
        FakeEditRideService edits = new FakeEditRideService();
        List<List<Ride>> done = new ArrayList<>();

        new RideAutoCompleteService(edits).completeDue(
                Collections.emptyList(), ORGANIZER, done::add);

        assertEquals(0, edits.calls);
        assertEquals(1, done.size());
        assertTrue(done.get(0).isEmpty());
    }

    private static Timestamp at(long millis) {
        return new Timestamp(new Date(millis));
    }

    private static Ride ride(String id, String organizerId, String status, long departureMillis) {
        Ride ride = new Ride();
        ride.id = id;
        ride.organizerId = organizerId;
        ride.status = status;
        ride.departureTime = at(departureMillis);
        return ride;
    }

    /** Answers by ride id: "saved" succeeds, "refused" is denied, anything else errors. */
    private static final class FakeEditRideService extends EditRideService {
        private int calls;

        FakeEditRideService() {
            super(null, null, null);
        }

        @Override
        public void completeRide(Ride existing, String actingUserId, Callback callback) {
            calls++;
            assertSame(ORGANIZER, actingUserId);
            if ("saved".equals(existing.id)) {
                callback.onSuccess();
            } else if ("refused".equals(existing.id)) {
                callback.onDenied(EditRideService.REASON_NOT_DEPARTED);
            } else {
                callback.onError("offline");
            }
        }
    }
}
