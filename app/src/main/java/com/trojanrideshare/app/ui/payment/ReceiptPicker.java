package com.trojanrideshare.app.ui.payment;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.trojanrideshare.app.R;
import com.trojanrideshare.app.data.payment.ReceiptDataAccess;
import com.trojanrideshare.app.util.ReceiptImage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Picks a receipt photo with the system photo picker (no storage permission needed) and shrinks
 * it off the main thread. Create it in the activity's field initializers or onCreate.
 */
final class ReceiptPicker {
    interface Listener {
        void onReceiptPicked(byte[] jpeg);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private final ComponentActivity activity;
    private final ActivityResultLauncher<PickVisualMediaRequest> launcher;

    ReceiptPicker(ComponentActivity activity, Listener listener) {
        this.activity = activity;
        this.launcher = activity.registerForActivityResult(
                new ActivityResultContracts.PickVisualMedia(),
                uri -> {
                    if (uri != null) {
                        compress(uri, listener);
                    }
                }
        );
    }

    void pick() {
        launcher.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void compress(Uri uri, Listener listener) {
        EXECUTOR.execute(() -> {
            byte[] jpeg;
            try {
                jpeg = ReceiptImage.compress(
                        activity.getContentResolver(),
                        uri,
                        ReceiptDataAccess.MAX_IMAGE_BYTES
                );
            } catch (Exception exception) {
                jpeg = null;
            }
            byte[] result = jpeg;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                if (result == null) {
                    Toast.makeText(activity, R.string.receipt_read_error, Toast.LENGTH_LONG).show();
                } else {
                    listener.onReceiptPicked(result);
                }
            });
        });
    }

    static Bitmap toBitmap(byte[] jpeg) {
        return jpeg == null ? null : BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
    }

    static void showReceipt(ComponentActivity activity, byte[] jpeg) {
        Bitmap bitmap = toBitmap(jpeg);
        if (bitmap == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        ImageView image = new ImageView(activity);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setContentDescription(activity.getString(R.string.receipt_preview_description));
        image.setImageBitmap(bitmap);
        int padding = Math.round(16 * activity.getResources().getDisplayMetrics().density);
        image.setPadding(padding, padding, padding, 0);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.receipt_preview_description)
                .setView(image)
                .setPositiveButton(R.string.receipt_close, null)
                .show();
    }
}
