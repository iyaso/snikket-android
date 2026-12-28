package eu.siacs.conversations.ui.compose.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.BuildConfig
import eu.siacs.conversations.data.AccountUi
import eu.siacs.conversations.data.AppPreferencesState
import eu.siacs.conversations.data.AppPreferencesStore
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.data.ThemeMode
import eu.siacs.conversations.entities.Account
import eu.siacs.conversations.ui.compose.components.SnikketAvatar
import eu.siacs.conversations.ui.compose.permissions.AppPermissionId
import eu.siacs.conversations.ui.compose.permissions.AppPermissions
import eu.siacs.conversations.ui.compose.theme.AwayAmber
import eu.siacs.conversations.ui.compose.theme.BusyRed
import eu.siacs.conversations.ui.compose.theme.DarkSurfaceContainerHigh
import eu.siacs.conversations.ui.compose.theme.OnlineGreen
import eu.siacs.conversations.ui.compose.theme.SnikketBlue
import eu.siacs.conversations.ui.compose.theme.SnikketGlassIconButton
import eu.siacs.conversations.ui.compose.theme.SnikketGlassTopBar
import eu.siacs.conversations.ui.compose.theme.SnikketGroupedCard
import eu.siacs.conversations.ui.compose.theme.SnikketPrimaryGlassButton
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import eu.siacs.conversations.ui.compose.theme.rememberSnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.snikketGlassBackdropSource
import eu.siacs.conversations.ui.compose.theme.snikketGlassSurface
import eu.siacs.conversations.update.AppUpdateController
import eu.siacs.conversations.update.AppUpdateState

@Composable
fun SettingsScreen(
    onBack: (() -> Unit)?,
    onInviteFriend: () -> Unit,
    onOpenLegacyAdvancedSettings: () -> Unit,
    onOpenManageAccounts: () -> Unit,
    onOpenBackupImport: () -> Unit,
    onSignedOut: () -> Unit,
    bottomBarClearance: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs by AppPreferencesStore.state.collectAsStateWithLifecycle()
    val accounts by SnikketRepository.accountsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val updateState by AppUpdateController.state.collectAsStateWithLifecycle()
    val primaryAccount = accounts.firstOrNull { it.isOnline } ?: accounts.firstOrNull()
    var needsFullScreenCallPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                !AppPermissions.canUseFullScreenIntent(context),
        )
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        needsFullScreenCallPermission =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                !AppPermissions.canUseFullScreenIntent(context)
    }

    SettingsScreenContent(
        account = primaryAccount,
        prefs = prefs,
        isCheckingUpdates = updateState is AppUpdateState.Checking,
        needsFullScreenCallPermission = needsFullScreenCallPermission,
        onOpenFullScreenCallPermission = {
            context.startActivity(
                AppPermissions.createSpecialPermissionIntent(
                    context,
                    AppPermissionId.FULL_SCREEN_CALLS,
                ),
            )
        },
        onBack = onBack,
        onInviteFriend = onInviteFriend,
        onUpdateDisplayName = { SnikketRepository.updateDisplayName(it) },
        onThemeModeChanged = { AppPreferencesStore.setThemeMode(context, it) },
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
        bottomBarClearance = bottomBarClearance,
        modifier = modifier,
    )
}

@Composable
fun SettingsScreenContent(
    account: AccountUi?,
    prefs: AppPreferencesState,
    isCheckingUpdates: Boolean = false,
    needsFullScreenCallPermission: Boolean = false,
    onOpenFullScreenCallPermission: () -> Unit = {},
    onBack: (() -> Unit)?,
    onInviteFriend: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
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
    bottomBarClearance: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editNameText by remember(account?.displayName) { mutableStateOf(account?.displayName.orEmpty()) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val listBackdrop = rememberSnikketGlassBackdropState()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .snikketGlassBackdropSource(listBackdrop),
            contentPadding = PaddingValues(
                top = statusTop + 62.dp,
                start = 16.dp,
                end = 16.dp,
                bottom = navBottom + bottomBarClearance + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Centered Profile Hero matching right Dark screenshot!
            if (account != null) {
                item(key = "profile_hero") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SnikketAvatar(
                            name = account.displayName,
                            seed = account.jid,
                            size = 86.dp,
                            isOnline = account.isOnline,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = account.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "@${account.username} · ${account.server}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Appearance Card (Consistent Liquid Glass Theme — System / Light / Dark)
            item(key = "appearance") {
                SnikketGroupedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ColoredIconBadge(Icons.Rounded.DarkMode, Color(0xFF7C3AED))
                            Text(
                                text = "Appearance",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        ThemeModeSegmentedControl(
                            selectedMode = prefs.themeMode,
                            onSelect = onThemeModeChanged,
                        )
                    }
                }
            }

            // Chat & Privacy Card with vibrant iOS/Telegram colored circular icon badges
            item(key = "privacy_and_chat") {
                SnikketGroupedCard(modifier = Modifier.fillMaxWidth()) {
                    SettingsToggleRow(
                        icon = Icons.Rounded.DoneAll,
                        badgeColor = SnikketBlue,
                        title = "Read receipts",
                        subtitle = "Show when you've read messages",
                        checked = prefs.readReceipts,
                        onCheckedChange = onReadReceiptsChanged,
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        icon = Icons.Rounded.Notifications,
                        badgeColor = OnlineGreen,
                        title = "Typing indicators",
                        subtitle = "Show when you are typing",
                        checked = prefs.typingIndicators,
                        onCheckedChange = onTypingIndicatorsChanged,
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        icon = Icons.Rounded.Notifications,
                        badgeColor = Color(0xFFEC4899),
                        title = "Vibrate on notification",
                        subtitle = "Subtle vibration for incoming messages",
                        checked = prefs.notificationsVibrate,
                        onCheckedChange = onVibrateChanged,
                    )
                    SettingsRowDivider()
                    SettingsToggleRow(
                        icon = Icons.Rounded.Keyboard,
                        badgeColor = AwayAmber,
                        title = "Enter key sends",
                        subtitle = "Press Enter to send immediately",
                        checked = prefs.enterIsSend,
                        onCheckedChange = onEnterIsSendChanged,
                    )
                    if (needsFullScreenCallPermission) {
                        SettingsRowDivider()
                        SettingsNavRow(
                            icon = Icons.Rounded.PhoneInTalk,
                            badgeColor = OnlineGreen,
                            title = "Full-screen incoming calls",
                            subtitle = "Allow calls to appear when screen is locked",
                            onClick = onOpenFullScreenCallPermission,
                        )
                    }
                }
            }

            // Account & Backup Card
            item(key = "account_backup") {
                SnikketGroupedCard(modifier = Modifier.fillMaxWidth()) {
                    SettingsNavRow(
                        icon = Icons.Rounded.Backup,
                        badgeColor = Color(0xFF06B6D4),
                        title = "Restore from Backup",
                        subtitle = "Import an encrypted backup file",
                        onClick = onOpenBackupImport,
                    )
                    SettingsRowDivider()
                    SettingsNavRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        badgeColor = BusyRed,
                        title = "Sign Out",
                        titleColor = MaterialTheme.colorScheme.error,
                        subtitle = "Remove this account from this device",
                        onClick = { showSignOutConfirm = true },
                    )
                }
            }

            // Advanced Card
            item(key = "advanced_section") {
                SnikketGroupedCard(modifier = Modifier.fillMaxWidth()) {
                    SettingsToggleRow(
                        icon = Icons.Rounded.Tune,
                        badgeColor = Color(0xFF6366F1),
                        title = "Advanced Options",
                        subtitle = "Encryption keys, Tor, and server settings",
                        checked = prefs.advancedModeEnabled,
                        onCheckedChange = onAdvancedModeChanged,
                    )
                    AnimatedVisibility(visible = prefs.advancedModeEnabled) {
                        Column {
                            SettingsRowDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.VpnLock,
                                badgeColor = Color(0xFF8B5CF6),
                                title = "Connect via Tor (Orbot)",
                                subtitle = "Route server traffic through Tor",
                                checked = prefs.useTor,
                                onCheckedChange = onUseTorChanged,
                            )
                            SettingsRowDivider()
                            SettingsToggleRow(
                                icon = Icons.Rounded.Lock,
                                badgeColor = OnlineGreen,
                                title = "Require TLS 1.3",
                                subtitle = "Enforce strong transport encryption",
                                checked = prefs.requireTls13,
                                onCheckedChange = onRequireTls13Changed,
                            )
                            SettingsRowDivider()
                            SettingsNavRow(
                                icon = Icons.Rounded.Security,
                                badgeColor = SnikketBlue,
                                title = "Manage All Accounts",
                                subtitle = "Multiple accounts & server info",
                                onClick = onOpenManageAccounts,
                            )
                            SettingsRowDivider()
                            SettingsNavRow(
                                icon = Icons.Rounded.Code,
                                badgeColor = Color(0xFF64748B),
                                title = "All XMPP & OMEMO Settings",
                                subtitle = "Certificates, UnifiedPush & legacy prefs",
                                onClick = onOpenLegacyAdvancedSettings,
                            )
                        }
                    }
                }
            }

            // App Updates Card
            item(key = "updates") {
                SnikketGroupedCard(modifier = Modifier.fillMaxWidth()) {
                    SettingsNavRow(
                        icon = Icons.Rounded.SystemUpdate,
                        badgeColor = Color(0xFF14B8A6),
                        title = "Check for Updates",
                        subtitle = if (isCheckingUpdates) {
                            "Checking for new releases…"
                        } else {
                            "Version ${BuildConfig.VERSION_NAME}"
                        },
                        enabled = !isCheckingUpdates,
                        onClick = onCheckForUpdates,
                    )
                }
            }

            // Footer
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
                        text = "End-to-end encryption is managed automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                }
            }
        }

        // Detached Floating Top Pills: QR circle on left + "Edit" capsule on right (matches reference!)
        SnikketGlassTopBar(
            backdropState = listBackdrop,
            fadeColor = MaterialTheme.colorScheme.background,
            centerTitle = true,
            navigationIcon = {
                if (onBack != null) {
                    SnikketGlassIconButton(
                        onClick = onBack,
                        backdropState = listBackdrop,
                        size = 42.dp,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    SnikketGlassIconButton(
                        onClick = onInviteFriend,
                        backdropState = listBackdrop,
                        size = 42.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = "QR Code",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            },
            title = {
                if (account == null) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
            actions = {
                if (account != null) {
                    Box(
                        modifier = Modifier
                            .snikketGlassSurface(
                                shape = CircleShape,
                                backdropState = listBackdrop,
                                blurRadius = 22.dp,
                                shadowElevation = 2.dp,
                            )
                            .clickable { showEditNameDialog = true }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Edit display name", fontWeight = FontWeight.SemiBold) },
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
                SnikketPrimaryGlassButton(
                    onClick = {
                        if (editNameText.isNotBlank()) {
                            onUpdateDisplayName(editNameText)
                        }
                        showEditNameDialog = false
                    },
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text("Save", style = MaterialTheme.typography.labelLarge)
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
            shape = RoundedCornerShape(24.dp),
            title = { Text("Sign out?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text("This will remove your account from this device. Make sure you remember your password or have a backup before signing out.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = CircleShape,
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
private fun ThemeModeSegmentedControl(
    selectedMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val isDark = SnikketThemeDefaults.isDarkTheme
    val entries = ThemeMode.entries
    val selectedIndex = entries.indexOf(selectedMode).coerceAtLeast(0)
    val indicatorColor = if (isDark) DarkSurfaceContainerHigh else MaterialTheme.colorScheme.surface
    val indicatorBorder = if (isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(3.dp),
    ) {
        val segmentWidth = maxWidth / entries.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
            label = "theme_segment_offset",
        )

        // Flat sliding pill indicator
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(indicatorColor)
                .border(0.5.dp, indicatorBorder, CircleShape),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            entries.forEach { mode ->
                val selected = mode == selectedMode
                val label = when (mode) {
                    ThemeMode.SYSTEM -> "System"
                    ThemeMode.LIGHT -> "Light"
                    ThemeMode.DARK -> "Dark"
                }
                val textColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "theme_segment_text",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(mode) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 62.dp, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
    )
}

@Composable
private fun ColoredIconBadge(
    icon: ImageVector,
    color: Color,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColoredIconBadge(icon = icon, color = badgeColor)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColoredIconBadge(icon = icon, color = badgeColor)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenDarkPreview() {
    SnikketTheme(darkTheme = true) {
        SettingsScreenContent(
            account = AccountUi(
                uuid = "1",
                jid = "alex@chat.example.org",
                username = "alex",
                server = "chat.example.org",
                displayName = "Alex Johnson",
                status = Account.State.ONLINE,
                isOnline = true,
                isConnecting = false,
                isError = false,
                isEnabled = true,
                shareableUri = "xmpp:alex@chat.example.org",
                ownFingerprint = null,
            ),
            prefs = AppPreferencesState(),
            onBack = null,
            onInviteFriend = {},
            onUpdateDisplayName = {},
            onThemeModeChanged = {},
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
