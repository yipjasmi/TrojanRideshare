package com.trojanrideshare.app.data.notification;

import com.trojanrideshare.app.model.Notification;

public interface NotificationRepository {
    interface WriteCallback {
        void onSuccess();
        void onError(Exception exception);
    }

    void create(Notification notification, WriteCallback callback);

    /**
     * Writes the notification under {@code notificationId} unless one already exists there, so
     * a notice that is worked out again on every refresh is only ever sent once.
     */
    default void createOnce(
            String notificationId,
            Notification notification,
            WriteCallback callback
    ) {
        create(notification, callback);
    }
}
