package co.gustavo.fluidoled;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Escucha las notificaciones (con permiso del usuario) solo para que caiga una gota en el fondo.
 * No lee ni guarda el contenido: solo anota qué app avisó, para el color de la gota.
 */
public class GotaListener extends NotificationListenerService {
    static final String KEY_NOTIF = "notif";

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || getPackageName().equals(sbn.getPackageName())) return;
        Notification n = sbn.getNotification();
        if (sbn.isOngoing() || (n != null && (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0)) return;   // nada de avisos fijos ni resúmenes
        Store.prefs(this).edit().putString(KEY_NOTIF, System.currentTimeMillis() + "|" + sbn.getPackageName()).apply();
    }
}
