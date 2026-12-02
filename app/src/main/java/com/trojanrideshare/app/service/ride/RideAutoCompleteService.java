package com.trojanrideshare.app.service.ride;

import com.google.firebase.Timestamp;
import com.trojanrideshare.app.model.Ride;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * SRS 6.1 b, step 12: after a ride takes place the system moves it from upcoming to completed.
 * An active ride whose (possibly delayed) departure was at least {@link #GRACE_HOURS} hours ago
 * is completed the next time its organizer's rides load. Only the organizer may change a ride's
 * status (firestore.rules), so riders' devices never try; the organizer can still complete it by
 * hand earlier, as before.
 */
public class RideAutoCompleteService {
    public static final int GRACE_HOURS = 3;
    private static final long GRACE_MILLIS = TimeUnit.HOURS.toMillis(GRACE_HOURS);

    public interface Callback {
        /** Every due ride was tried. {@code completed} holds the ones that are now Completed. */
        void onDone(List<Ride> completed);
    }

    private final EditRideService editRideService;

    public RideAutoCompleteService() {
        this(new EditRideService());
    }

    RideAutoCompleteService(EditRideService editRideService) {
        this.editRideService = editRideService;
    }

    /** Active rides organized by {@code userId} whose departure was at least the grace ago. */
    public static List<Ride> dueRides(List<Ride> rides, String userId, Timestamp now) {
        if (rides == null || userId == null || now == null) {
            return Collections.emptyList();
        }
        List<Ride> due = new ArrayList<>();
        for (Ride ride : rides) {
            if (ride == null
                    || ride.id == null
                    || !ride.isActive()
                    || ride.departureTime == null
                    || !Objects.equals(ride.organizerId, userId)) {
                continue;
            }
            long sinceDeparture =
                    now.toDate().getTime() - ride.departureTime.toDate().getTime();
            if (sinceDeparture >= GRACE_MILLIS) {
                due.add(ride);
            }
        }
        return due;
    }

    /**
     * Completes the due rides in {@code rides}. On success each ride's status is updated in
     * place too, so the caller can show it as completed without reloading.
     */
    public void completeDue(List<Ride> rides, String userId, Callback callback) {
        List<Ride> due = dueRides(rides, userId, Timestamp.now());
        if (due.isEmpty()) {
            callback.onDone(Collections.emptyList());
            return;
        }
        List<Ride> completed = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger remaining = new AtomicInteger(due.size());
        for (Ride ride : due) {
            editRideService.completeRide(ride, userId, new EditRideService.Callback() {
                @Override
                public void onSuccess() {
                    ride.status = Ride.STATUS_COMPLETED;
                    completed.add(ride);
                    finishOne();
                }

                @Override
                public void onDenied(String reason) {
                    finishOne();
                }

                @Override
                public void onError(String message) {
                    finishOne();
                }

                private void finishOne() {
                    if (remaining.decrementAndGet() == 0) {
                        callback.onDone(new ArrayList<>(completed));
                    }
                }
            });
        }
    }
}
