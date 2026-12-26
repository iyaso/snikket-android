package eu.siacs.conversations.ui.compose

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import eu.siacs.conversations.Conversations
import eu.siacs.conversations.data.AppPreferencesStore
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.data.XmppServiceConnector
import eu.siacs.conversations.entities.Account
import eu.siacs.conversations.ui.ContactDetailsActivity
import eu.siacs.conversations.ui.ConversationsActivity
import eu.siacs.conversations.ui.EasyOnboardingInviteActivity
import eu.siacs.conversations.ui.ImportBackupActivity
import eu.siacs.conversations.ui.ManageAccountActivity
import eu.siacs.conversations.ui.ScanActivity
import eu.siacs.conversations.ui.StartConversationActivity
import eu.siacs.conversations.ui.activity.SettingsActivity
import eu.siacs.conversations.update.AppUpdateController

/**
 * Single-activity Jetpack Compose entry point for Snikket, hosting Navigation 3
 * and binding cleanly to [eu.siacs.conversations.services.XmppConnectionService].
 */
class SnikketMainActivity : ComponentActivity() {

    private var initialConversationUuid by mutableStateOf<String?>(null)
    private var incomingInviteUri by mutableStateOf<String?>(null)
    private var pendingShareText by mutableStateOf<String?>(null)
    private var pendingShareUris by mutableStateOf<List<Uri>>(emptyList())
    private var pendingShareMimeType by mutableStateOf<String?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Best-effort notification permission on Android 13+ */ }

    private val scanQrLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanned = result.data?.getStringExtra(ScanActivity.INTENT_EXTRA_RESULT)
            if (!scanned.isNullOrBlank()) {
                incomingInviteUri = scanned
            }
        }
    }

    private val cameraPermissionForScanLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scanQrLauncher.launch(Intent(this, ScanActivity::class.java))
        } else {
            Toast.makeText(this, "Camera permission is needed to scan QR codes", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppPreferencesStore.init(this)
        handleIncomingIntent(intent)

        val accounts = Conversations.getInstance(this).accounts
        val isLoggedIn = accounts.any { it.isOptionSet(Account.OPTION_LOGGED_IN_SUCCESSFULLY) }

        if (isLoggedIn) {
            requestNotificationsIfNeeded()
        }

        setContent {
            SnikketNavApp(
                isLoggedIn = isLoggedIn,
                initialConversationUuid = initialConversationUuid,
                incomingInviteUri = incomingInviteUri,
                pendingShareText = pendingShareText,
                pendingShareUris = pendingShareUris,
                pendingShareMimeType = pendingShareMimeType,
                onConsumePendingShare = {
                    pendingShareText = null
                    pendingShareUris = emptyList()
                    pendingShareMimeType = null
                },
                onScanQrCode = { launchQrScanner() },
                onRestoreBackup = {
                    startActivity(Intent(this, ImportBackupActivity::class.java))
                },
                onInviteFriend = {
                    val primary = SnikketRepository.getPrimaryAccount()
                    if (primary != null) {
                        EasyOnboardingInviteActivity.launch(primary, this)
                    } else {
                        Toast.makeText(this, "Sign in first to invite friends", Toast.LENGTH_SHORT).show()
                    }
                },
                onOpenLegacyAdvancedSettings = {
                    startActivity(Intent(this, SettingsActivity::class.java))
                },
                onOpenManageAccounts = {
                    startActivity(Intent(this, ManageAccountActivity::class.java))
                },
                onOpenAdvancedKeys = { conversationUuid ->
                    val conv = SnikketRepository.getRawConversation(conversationUuid)
                    val contact = conv?.contact
                    if (contact != null) {
                        val detailsIntent = Intent(this, ContactDetailsActivity::class.java).apply {
                            action = ContactDetailsActivity.ACTION_VIEW_CONTACT
                            putExtra(ContactDetailsActivity.EXTRA_ACCOUNT, contact.account.jid.asBareJid().toString())
                            putExtra("contact", contact.address.asBareJid().toString())
                        }
                        startActivity(detailsIntent)
                    }
                },
            )
        }
    }

    private fun launchQrScanner() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            scanQrLauncher.launch(Intent(this, ScanActivity::class.java))
        } else {
            cameraPermissionForScanLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    override fun onStart() {
        super.onStart()
        XmppServiceConnector.bind(this)
    }

    override fun onResume() {
        super.onResume()
        AppUpdateController.onAppResumed(this)
    }

    override fun onStop() {
        super.onStop()
        XmppServiceConnector.unbind(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val convUuid = intent.getStringExtra(ConversationsActivity.EXTRA_CONVERSATION)
        if (!convUuid.isNullOrBlank()) {
            initialConversationUuid = convUuid
        }
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        if (!sharedText.isNullOrBlank()) {
            val asQuote = intent.getBooleanExtra(ConversationsActivity.EXTRA_AS_QUOTE, false)
            pendingShareText = if (asQuote) {
                sharedText.lines().joinToString("\n") { "> $it" } + "\n"
            } else {
                sharedText
            }
        }
        val sharedUris: List<Uri> = when (intent.action) {
            Intent.ACTION_SEND_MULTIPLE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                } else {
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                }
            }
            Intent.ACTION_SEND -> {
                val single = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(single)
            }
            else -> emptyList()
        }
        if (sharedUris.isNotEmpty()) {
            pendingShareUris = sharedUris
            pendingShareMimeType = intent.getStringExtra(ConversationsActivity.EXTRA_TYPE) ?: intent.type
        }
        val inviteExtra = intent.getStringExtra(StartConversationActivity.EXTRA_INVITE_URI)
            ?: intent.dataString
        if (!inviteExtra.isNullOrBlank()) {
            incomingInviteUri = inviteExtra
        }
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    companion object {
        const val EXTRA_INVITE_URI = StartConversationActivity.EXTRA_INVITE_URI
    }
}
