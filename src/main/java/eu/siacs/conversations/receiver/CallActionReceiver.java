package eu.siacs.conversations.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import androidx.core.content.ContextCompat;
import eu.siacs.conversations.Config;
import eu.siacs.conversations.services.NotificationService;
import eu.siacs.conversations.services.XmppConnectionService;
import eu.siacs.conversations.ui.RtpSessionActivity;

/**
 * Handles call notification actions (Decline / Hang Up) via BroadcastReceiver so they work
 * reliably on Android 12–16 without hitting background service start restrictions.
 */
public class CallActionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(final Context context, final Intent intent) {
        if (intent == null) {
            return;
        }
        final String action = intent.getAction();
        final String sessionId = intent.getStringExtra(RtpSessionActivity.EXTRA_SESSION_ID);
        Log.d(Config.LOGTAG, "CallActionReceiver.onReceive(action=" + action + ", sid=" + sessionId + ")");
        if (XmppConnectionService.ACTION_DISMISS_CALL.equals(action)) {
            NotificationService.cancelIncomingCallNotification(context);
        }
        if (XmppConnectionService.handleCallAction(action, sessionId)) {
            return;
        }
        if (action == null) {
            return;
        }
        final Intent serviceIntent = new Intent(context, XmppConnectionService.class);
        serviceIntent.setAction(action);
        if (sessionId != null) {
            serviceIntent.putExtra(RtpSessionActivity.EXTRA_SESSION_ID, sessionId);
        }
        serviceIntent.putExtra(SystemEventReceiver.EXTRA_NEEDS_FOREGROUND_SERVICE, true);
        try {
            ContextCompat.startForegroundService(context, serviceIntent);
        } catch (final RuntimeException e) {
            Log.w(Config.LOGTAG, "CallActionReceiver could not start XmppConnectionService", e);
        }
    }
}
