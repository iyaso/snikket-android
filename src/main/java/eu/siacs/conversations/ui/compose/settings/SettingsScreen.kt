package eu.siacs.conversations.ui.compose.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.BuildConfig
import eu.siacs.conversations.data.AccountUi
import eu.siacs.conversations.data.AppPreferencesState
import eu.siacs.conversations.data.AppPreferencesStore
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.data.ThemeMode
import eu.siacs.conversations.entities.Account
import eu.siacs.conversations.ui.compose.components.SnikketAvatar
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import eu.siacs.conversations.update.AppUpdateController
import eu.siacs.conversations.update.AppUpdateState

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onInviteFriend: () -> Unit,
    onOpenLegacyAdvancedSettings: () -> Unit,
    onOpenManageAccounts: () -> Unit,
    onOpenBackupImport: () -> Unit,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs by AppPreferencesStore.state.collectAsStateWithLifecycle()
    val accounts by SnikketRepository.accountsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val updateState by AppUpdateController.state.collectAsStateWithLifecycle()
    val primaryAccount = accounts.firstOrNull { it.isOnline } ?: accounts.firstOrNull()

    SettingsScreenContent(
        account = primaryAccount,
        prefs = prefs,
        isCheckingUpdates = updateState is AppUpdateState.Checking,
        onBack = onBack,
        onInviteFriend = onInviteFriend,
        onUpdateDisplayName = { SnikketRepository.updateDisplayName(it) },
        onThemeModeChanged = { AppPreferencesStore.setThemeMode(context, it) },
        onDynamicColorsChanged = { AppPreferencesStore.setDynamicColors(context, it) },
        onReadReceiptsChanged = { AppPreferencesStore.setReadReceipts(context, it) },
        onTypingIndicatorsChanged = { AppPreferencesStore.setTypingIndicators(context, it) },
        onVibrateChanged = { AppPreferencesStore.setNotificationsVibrate(context, it) },
        onEnterIsSendChanged = { AppPreferencesStore.setEnterIsSend(context, it) },
        onAdvancedModeChanged = { AppPreferencesStore.setAdvancedMode(context, it) },
        onUseTorChanged = { AppPreferencesStore.setUseTor(context, it) },
        onRequireTls13Changed = { AppPreferencesStore.setRequireTls13(context, it) },
        onOpenLegacyAdvancedSettings = onOpenLegacyAdvancedSettings,
        onOpenManageAccounts = onOpenManageAccounts,
        onOpenBackupImport = onOpenBackupImport,
        onCheckForUpdates = { AppUpdateController.checkForUpdates(context, manual = true) },
        onSignOut = {
            SnikketRepository.signOutCurrentAccount()
            onSignedOut()
        },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreenContent(
    account: AccountUi?,
    prefs: AppPreferencesState,
    isCheckingUpdates: Boolean = false,
    onBack: () -> Unit,
    onInviteFriend: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onDynamicColorsChanged: (Boolean) -> Unit,
    onReadReceiptsChanged: (Boolean) -> Unit,
    onTypingIndicatorsChanged: (Boolean) -> Unit,
    onVibrateChanged: (Boolean) -> Unit,
    onEnterIsSendChanged: (Boolean) -> Unit,
    onAdvancedModeChanged: (Boolean) -> Unit,
    onUseTorChanged: (Boolean) -> Unit,
    onRequireTls13Changed: (Boolean) -> Unit,
    onOpenLegacyAdvancedSettings: () -> Unit,
    onOpenManageAccounts: () -> Unit,
    onOpenBackupImport: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editNameText by remember(account?.displayName) { mutableStateOf(account?.displayName.orEmpty()) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Profile Card
            if (account != null) {
                item(key = "profile_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SnikketAvatar(
                                name = account.displayName,
                                seed = account.jid,
                                size = 58.dp,
                                isOnline = account.isOnline,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "@${account.username} · ${account.server}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { showEditNameDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit display name")
                            }
                            IconButton(onClick = onInviteFriend) {
                                Icon(Icons.Rounded.QrCode2, contentDescription = "Invite friend")
                            }
                        }
                    }
                }
            }

            // Appearance Section
            item(key = "appearance") {
                SettingsSectionCard(title = "Appearance") {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text("Theme", style = MaterialTheme.typography.bodyLarge)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { idx, mode ->
                                val label = when (mode) {
                                    ThemeMode.SYSTEM -> "System"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.DARK -> "Dark"
                                }
                                SegmentedButton(
                                    selected = prefs.themeMode == mode,
                                    onClick = { onThemeModeChanged(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ToggleSettingRow(
                            icon = Icons.Rounded.ColorLens,
                            title = "Dynamic colors",
                            subtitle = "Match your phone wallpaper colors",
                            checked = prefs.dynamicColors,
                            onCheckedChange = onDynamicColorsChanged,
                        )
                    }
                }
            }

            // Everyday Privacy & Chat Section
            item(key = "privacy_and_chat") {
                SettingsSectionCard(title = "Chat & Privacy") {
                    ToggleSettingRow(
                        icon = Icons.Rounded.DoneAll,
                        title = "Read receipts",
                        subtitle = "Show others when you've read their messages",
                        checked = prefs.readReceipts,
                        onCheckedChange = onReadReceiptsChanged,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ToggleSettingRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Typing indicators",
                        subtitle = "Show when you are typing a message",
                        checked = prefs.typingIndicators,
                        onCheckedChange = onTypingIndicatorsChanged,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ToggleSettingRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Vibrate on notification",
                        subtitle = "Subtle vibration for incoming messages",
                        checked = prefs.notificationsVibrate,
                        onCheckedChange = onVibrateChanged,
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ToggleSettingRow(
                        icon = Icons.Rounded.Keyboard,
                        title = "Enter key sends",
                        subtitle = "Press Enter on keyboard to send immediately",
                        checked = prefs.enterIsSend,
                        onCheckedChange = onEnterIsSendChanged,
                    )
                }
            }

            // Account & Backup
            item(key = "account_backup") {
                SettingsSectionCard(title = "Account") {
                    ListItem(
                        headlineContent = { Text("Restore from backup") },
                        supportingContent = { Text("Import an encrypted backup file") },
                        leadingContent = {
                            Icon(Icons.Rounded.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        modifier = Modifier.clickable(onClick = onOpenBackupImport),
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ListItem(
                        headlineContent = {
                            Text("Sign out", color = MaterialTheme.colorScheme.error)
                        },
                        supportingContent = { Text("Remove this account from this device") },
                        leadingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        modifier = Modifier.clickable { showSignOutConfirm = true },
                    )
                }
            }

            // Opt-in Advanced Section (Hidden by default for everyday simplicity!)
            item(key = "advanced_section") {
                SettingsSectionCard(title = "Advanced") {
                    ToggleSettingRow(
                        icon = Icons.Rounded.Tune,
                        title = "Show advanced options",
                        subtitle = "Power-user encryption keys, Tor, and server settings",
                        checked = prefs.advancedModeEnabled,
                        onCheckedChange = onAdvancedModeChanged,
                    )
                    AnimatedVisibility(visible = prefs.advancedModeEnabled) {
                        Column {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            ToggleSettingRow(
                                icon = Icons.Rounded.VpnLock,
                                title = "Connect via Tor (Orbot)",
                                subtitle = "Route server connections through Tor",
                                checked = prefs.useTor,
                                onCheckedChange = onUseTorChanged,
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            ToggleSettingRow(
                                icon = Icons.Rounded.Lock,
                                title = "Require TLS 1.3",
                                subtitle = "Enforce strong transport encryption",
                                checked = prefs.requireTls13,
                                onCheckedChange = onRequireTls13Changed,
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            ListItem(
                                headlineContent = { Text("Manage all accounts") },
                                supportingContent = { Text("Add multiple accounts or inspect server info") },
                                leadingContent = { Icon(Icons.Rounded.Security, contentDescription = null) },
                                modifier = Modifier.clickable(onClick = onOpenManageAccounts),
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            ListItem(
                                headlineContent = { Text("All XMPP & OMEMO settings") },
                                supportingContent = { Text("Certificates, UnifiedPush, and legacy preferences") },
                                leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
                                modifier = Modifier.clickable(onClick = onOpenLegacyAdvancedSettings),
                            )
                        }
                    }
                }
            }

            // App Updates
            item(key = "updates") {
                SettingsSectionCard(title = "App Updates") {
                    ListItem(
                        headlineContent = { Text("Check for updates") },
                        supportingContent = {
                            Text(
                                if (isCheckingUpdates) {
                                    "Checking for new releases..."
                                } else {
                                    "Current version: ${BuildConfig.VERSION_NAME}"
                                },
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        modifier = Modifier.clickable(enabled = !isCheckingUpdates, onClick = onCheckForUpdates),
                    )
                }
            }

            // Subtle Footer
            item(key = "about_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "${BuildConfig.APP_NAME} ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "End-to-end encrypted automatically with OMEMO",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit display name") },
            text = {
                OutlinedTextField(
                    value = editNameText,
                    onValueChange = { editNameText = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (editNameText.isNotBlank()) {
                        onUpdateDisplayName(editNameText)
                    }
                    showEditNameDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign out?") },
            text = {
                Text("This will remove your account from this device. Make sure you remember your password or have a backup before signing out.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        },
        modifier = Modifier.clickable { onCheckedChange(!checked) },
    )
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    SnikketTheme(darkTheme = false) {
        SettingsScreenContent(
            account = AccountUi(
                uuid = "1",
                jid = "alex@chat.example.org",
                username = "alex",
                server = "chat.example.org",
                displayName = "Alex Rivera",
                status = Account.State.ONLINE,
                isOnline = true,
                isConnecting = false,
                isError = false,
                isEnabled = true,
                shareableUri = "xmpp:alex@chat.example.org",
                ownFingerprint = null,
            ),
            prefs = AppPreferencesState(),
            onBack = {},
            onInviteFriend = {},
            onUpdateDisplayName = {},
            onThemeModeChanged = {},
            onDynamicColorsChanged = {},
            onReadReceiptsChanged = {},
            onTypingIndicatorsChanged = {},
            onVibrateChanged = {},
            onEnterIsSendChanged = {},
            onAdvancedModeChanged = {},
            onUseTorChanged = {},
            onRequireTls13Changed = {},
            onOpenLegacyAdvancedSettings = {},
            onOpenManageAccounts = {},
            onOpenBackupImport = {},
            onSignOut = {},
        )
    }
}
