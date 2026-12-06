package tv.notch.nowplaying;

import android.service.notification.NotificationListenerService;

/** Present only so MediaSessionManager.getActiveSessions() is allowed. Ignores all notifications. */
public class NotchListener extends NotificationListenerService {
}
