package com.trojanrideshare.app.data.payment;

import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/**
 * The organizer's receipt photo for a completed ride (SRS 6.1 d, start: the final cost comes
 * "accompanied by a receipt (as proof)"). One document per ride, id {rideId}, holding a
 * compressed JPEG. Firestore caps a document at 1 MiB, so {@link #MAX_IMAGE_BYTES} leaves room.
 * Firebase Storage would need the paid plan, so the photo lives in Firestore instead.
 */
public class ReceiptDataAccess {
    public static final int MAX_IMAGE_BYTES = 700 * 1024;
    static final String RECEIPTS_COLLECTION = "receipts";

    public interface SaveCallback {
        void onSuccess();
        void onError(Exception exception);
    }

    public interface LoadCallback {
        /** {@code jpeg} is null when the organizer did not attach a receipt. */
        void onSuccess(byte[] jpeg);
        void onError(Exception exception);
    }

    private final FirebaseFirestore firestore;

    public ReceiptDataAccess() {
        this(FirebaseFirestore.getInstance());
    }

    ReceiptDataAccess(FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    public void save(String rideId, String organizerId, byte[] jpeg, SaveCallback callback) {
        if (jpeg == null || jpeg.length == 0 || jpeg.length > MAX_IMAGE_BYTES) {
            callback.onError(new IllegalArgumentException("Receipt image is empty or too large"));
            return;
        }
        Map<String, Object> receipt = new HashMap<>();
        receipt.put("rideId", rideId);
        receipt.put("organizerId", organizerId);
        receipt.put("image", Blob.fromBytes(jpeg));
        receipt.put("uploadedAt", FieldValue.serverTimestamp());
        firestore.collection(RECEIPTS_COLLECTION)
                .document(rideId)
                .set(receipt)
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(callback::onError);
    }

    public void load(String rideId, LoadCallback callback) {
        firestore.collection(RECEIPTS_COLLECTION)
                .document(rideId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    Blob image = snapshot.exists() ? snapshot.getBlob("image") : null;
                    callback.onSuccess(image == null ? null : image.toBytes());
                })
                .addOnFailureListener(callback::onError);
    }
}
