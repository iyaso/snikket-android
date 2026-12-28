package eu.siacs.conversations.ui;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import eu.siacs.conversations.Config;
import eu.siacs.conversations.R;
import eu.siacs.conversations.data.AppPreferencesStore;
import eu.siacs.conversations.entities.Account;
import eu.siacs.conversations.ui.compose.SnikketMainActivity;
import eu.siacs.conversations.ui.compose.invite.InviteFriendActions;
import eu.siacs.conversations.ui.compose.invite.InviteFriendHost;
import eu.siacs.conversations.ui.compose.invite.InviteFriendUiState;
import eu.siacs.conversations.utils.EasyOnboardingInvite;
import eu.siacs.conversations.xmpp.Jid;
import eu.siacs.conversations.xmpp.manager.EasyOnboardingManager;
import java.util.concurrent.TimeoutException;
import kotlinx.coroutines.flow.MutableStateFlow;
import kotlinx.coroutines.flow.StateFlowKt;

public class EasyOnboardingInviteActivity extends XmppActivity {

    private EasyOnboardingInvite easyOnboardingInvite;
    private String fallbackLink = null;

    private final MutableStateFlow<InviteFriendUiState> uiState =
            StateFlowKt.MutableStateFlow(new InviteFriendUiState());

    private final ActivityResultLauncher<Intent> scanQrLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                            final String scanned =
                                    result.getData().getStringExtra(ScanActivity.INTENT_EXTRA_RESULT);
                            if (scanned != null && !scanned.isBlank()) {
                                final Intent mainIntent =
                                        new Intent(this, SnikketMainActivity.class);
                                mainIntent.putExtra(SnikketMainActivity.EXTRA_INVITE_URI, scanned);
                                mainIntent.addFlags(
                                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                                                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                startActivity(mainIntent);
                                finish();
                            }
                        }
                    });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (Boolean.TRUE.equals(granted)) {
                            scanQrLauncher.launch(new Intent(this, ScanActivity.class));
                        } else {
                            Toast.makeText(
                                            this,
                                            R.string.qr_code_scanner_needs_access_to_camera,
                                            Toast.LENGTH_SHORT)
                                    .show();
                        }
                    });

    private void launchQrScanner() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            scanQrLauncher.launch(new Intent(this, ScanActivity.class));
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    @Override
    public void onCreate(final Bundle bundle) {
        EdgeToEdge.enable(this);
        super.onCreate(bundle);
        AppPreferencesStore.INSTANCE.init(this);

        final ComposeView composeView = new ComposeView(this);
        setContentView(composeView);
        InviteFriendHost.attach(
                composeView,
                uiState,
                new InviteFriendActions() {
                    @Override
                    public void onBack() {
                        finish();
                    }

                    @Override
                    public void onShare() {
                        share();
                    }

                    @Override
                    public void onRetry() {
                        requestInvite();
                    }

                    @Override
                    public void onScanQrCode() {
                        launchQrScanner();
                    }
                });

        if (bundle != null && bundle.containsKey("invite")) {
            this.easyOnboardingInvite = bundle.getParcelable("invite");
            if (this.easyOnboardingInvite != null) {
                showInvite(this.easyOnboardingInvite);
                return;
            }
        }
        showLoading();
    }

    private void share() {
        final String shareText;
        if (easyOnboardingInvite != null) {
            shareText =
                    getString(
                            R.string.easy_invite_share_text,
                            easyOnboardingInvite.getDomain(),
                            easyOnboardingInvite.getShareableLink());
        } else if (fallbackLink != null) {
            shareText = "Chat with me on Snikket: " + fallbackLink;
        } else {
            return;
        }
        final Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        sendIntent.setType("text/plain");
        startActivity(Intent.createChooser(sendIntent, getString(R.string.share_invite_with)));
    }

    @Override
    protected void refreshUiReal() {
        if (easyOnboardingInvite != null) {
            showInvite(easyOnboardingInvite);
        }
    }

    private void showLoading() {
        uiState.setValue(
                new InviteFriendUiState(
                        true, "Invite a Friend", "", "", "", "", false, null));
    }

    private void showInvite(final EasyOnboardingInvite invite) {
        uiState.setValue(
                new InviteFriendUiState(
                        false,
                        "Invite a Friend",
                        getString(R.string.tap_share_button_send_invite, invite.getDomain()),
                        invite.getDomain(),
                        invite.getShareableLink(),
                        invite.getUri(),
                        false,
                        null));
    }

    private void showFallbackContactQr(final Account account) {
        final String bare = account.getJid().asBareJid().toString();
        final String domain = account.getJid().getDomain().toString();
        this.fallbackLink = "xmpp:" + bare + "?roster;ibr=y";
        uiState.setValue(
                new InviteFriendUiState(
                        false,
                        "Share Your Contact",
                        "Have your friend scan this QR code or open your link to join "
                                + domain
                                + " and chat with you.",
                        domain,
                        this.fallbackLink,
                        this.fallbackLink,
                        true,
                        null));
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle bundle) {
        super.onSaveInstanceState(bundle);
        if (easyOnboardingInvite != null) {
            bundle.putParcelable("invite", easyOnboardingInvite);
        }
    }

    @Override
    protected void onBackendConnected() {
        if (easyOnboardingInvite != null) {
            return;
        }
        requestInvite();
    }

    private void requestInvite() {
        if (xmppConnectionService == null) {
            return;
        }
        final Intent launchIntent = getIntent();
        final String accountExtra = launchIntent.getStringExtra(EXTRA_ACCOUNT);
        final Jid jid = accountExtra == null ? null : Jid.of(accountExtra);
        if (jid == null) {
            return;
        }
        final Account account = xmppConnectionService.findAccountByJid(jid);
        if (account == null || account.getXmppConnection() == null) {
            uiState.setValue(
                    new InviteFriendUiState(
                            false,
                            "Invite a Friend",
                            "",
                            "",
                            "",
                            "",
                            false,
                            "You're offline right now. Connect and try again."));
            return;
        }
        showLoading();
        final var future =
                account.getXmppConnection().getManager(EasyOnboardingManager.class).get();
        Futures.addCallback(
                future,
                new FutureCallback<>() {
                    @Override
                    public void onSuccess(EasyOnboardingInvite invite) {
                        EasyOnboardingInviteActivity.this.easyOnboardingInvite = invite;
                        Log.d(Config.LOGTAG, "invite requested");
                        showInvite(invite);
                    }

                    @Override
                    public void onFailure(@NonNull Throwable t) {
                        Log.d(Config.LOGTAG, "could not get invite", t);
                        if (t instanceof UnsupportedOperationException) {
                            // Gracefully fall back to sharing the user's own contact QR
                            showFallbackContactQr(account);
                        } else if (t instanceof TimeoutException) {
                            uiState.setValue(
                                    new InviteFriendUiState(
                                            false,
                                            "Invite a Friend",
                                            "",
                                            "",
                                            "",
                                            "",
                                            false,
                                            getString(R.string.remote_server_timeout)));
                        } else {
                            uiState.setValue(
                                    new InviteFriendUiState(
                                            false,
                                            "Invite a Friend",
                                            "",
                                            "",
                                            "",
                                            "",
                                            false,
                                            getString(R.string.unable_to_parse_invite)));
                        }
                    }
                },
                ContextCompat.getMainExecutor(this));
    }

    public static void launch(final Account account, final Context context) {
        final Intent intent = new Intent(context, EasyOnboardingInviteActivity.class);
        intent.putExtra(EXTRA_ACCOUNT, account.getJid().asBareJid().toString());
        context.startActivity(intent);
    }
}
