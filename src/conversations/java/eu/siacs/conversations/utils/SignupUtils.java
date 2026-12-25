package eu.siacs.conversations.utils;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import com.google.common.collect.Iterables;
import eu.siacs.conversations.Config;
import eu.siacs.conversations.Conversations;
import eu.siacs.conversations.entities.Account;
import eu.siacs.conversations.persistance.DatabaseBackend;
import eu.siacs.conversations.ui.StartConversationActivity;
import eu.siacs.conversations.ui.compose.SnikketMainActivity;
import eu.siacs.conversations.xmpp.Jid;
import java.util.Collection;

public class SignupUtils {

    public static boolean isSupportTokenRegistry() {
        return true;
    }

    public static Intent getTokenRegistrationIntent(
            final Activity activity, Jid jid, String preAuth) {
        final Intent intent = new Intent(activity, SnikketMainActivity.class);
        final StringBuilder uri = new StringBuilder("xmpp:");
        uri.append(jid.asBareJid().toString());
        uri.append("?register");
        if (preAuth != null && !preAuth.isEmpty()) {
            uri.append(";preauth=").append(preAuth);
        }
        intent.putExtra(StartConversationActivity.EXTRA_INVITE_URI, uri.toString());
        return intent;
    }

    public static Intent getSignUpIntent(final Activity activity) {
        return getSignUpIntent(activity, false);
    }

    public static Intent getSignUpIntent(final Activity activity, final boolean toServerChooser) {
        return new Intent(activity, SnikketMainActivity.class);
    }

    public static Intent getRedirectionIntent(final Context context) {
        final var state = getSetupState(Conversations.getInstance(context).getAccounts());
        Log.d(Config.LOGTAG, "setup state: " + state);
        final Intent intent = new Intent(context, SnikketMainActivity.class);
        intent.putExtra("init", true);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return intent;
    }

    private static SetupState getSetupState(
            final Collection<DatabaseBackend.AccountWithOptions> accounts) {
        if (accounts.isEmpty()) {
            return new None();
        }
        final var pending =
                Iterables.all(accounts, a -> !a.isOptionSet(Account.OPTION_LOGGED_IN_SUCCESSFULLY));
        if (pending) {
            return new Pending(Iterables.getFirst(accounts, null));
        }
        return new Done();
    }

    public sealed interface SetupState permits None, Pending, Done {}

    public record None() implements SetupState {}

    public record Pending(DatabaseBackend.AccountWithOptions account) implements SetupState {}

    public record Done() implements SetupState {}
}
