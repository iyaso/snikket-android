package eu.siacs.conversations.ui.compose.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.data.ContactUi
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.ui.compose.components.SnikketAvatar
import eu.siacs.conversations.ui.compose.theme.OnlineGreen
import eu.siacs.conversations.ui.compose.theme.SnikketGlassIconButton
import eu.siacs.conversations.ui.compose.theme.SnikketGlassTopBar
import eu.siacs.conversations.ui.compose.theme.SnikketGroupedCard
import eu.siacs.conversations.ui.compose.theme.SnikketPrimaryGlassButton
import eu.siacs.conversations.ui.compose.theme.rememberSnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.snikketGlassBackdropSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsTabScreen(
    onOpenChat: (String) -> Unit,
    onInviteFriend: () -> Unit,
    onScanQrCode: () -> Unit,
    bottomBarClearance: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val contacts by SnikketRepository.contactsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val accounts by SnikketRepository.accountsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val currentServer = accounts.firstOrNull()?.server.orEmpty()

    var query by remember { mutableStateOf("") }
    var showAddContactDialog by remember { mutableStateOf(false) }
    var newContactInput by remember { mutableStateOf("") }
    var addContactError by remember { mutableStateOf<String?>(null) }

    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("") }
    val selectedMembers = remember { mutableStateListOf<String>() }

    val filtered = remember(contacts, query) {
        if (query.isBlank()) {
            contacts
        } else {
            val q = query.trim()
            contacts.filter {
                it.displayName.contains(q, ignoreCase = true) ||
                    it.username.contains(q, ignoreCase = true) ||
                    it.jid.contains(q, ignoreCase = true)
            }
        }
    }
    val onlineContacts = remember(filtered) { filtered.filter { it.isOnline } }

    val listBackdrop = rememberSnikketGlassBackdropState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .snikketGlassBackdropSource(listBackdrop)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                top = 72.dp,
                start = 16.dp,
                end = 16.dp,
                bottom = bottomBarClearance + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Flat rounded search capsule matching Chats screen
            item(key = "search_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search contacts",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { query = "" },
                        )
                    }
                }
            }

            // Quick Actions inset-grouped card
            item(key = "quick_actions") {
                SnikketGroupedCard(modifier = Modifier.fillMaxWidth()) {
                    ContactActionRow(
                        icon = Icons.Rounded.QrCode2,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Invite a Friend",
                        subtitle = "Share an easy invite link or QR code",
                        onClick = onInviteFriend,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    ContactActionRow(
                        icon = Icons.Rounded.PersonAdd,
                        tint = OnlineGreen,
                        title = "Add Contact by Address",
                        subtitle = if (currentServer.isNotBlank()) {
                            "Username on $currentServer or full address"
                        } else {
                            "Start chatting by username or address"
                        },
                        onClick = {
                            newContactInput = query.trim()
                            addContactError = null
                            showAddContactDialog = true
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    ContactActionRow(
                        icon = Icons.Rounded.GroupAdd,
                        tint = Color(0xFF8B5CF6),
                        title = "New Group Chat",
                        subtitle = "Create a private encrypted group",
                        onClick = {
                            groupName = ""
                            selectedMembers.clear()
                            showCreateGroupSheet = true
                        },
                    )
                }
            }

            // Online Section
            if (onlineContacts.isNotEmpty()) {
                item(key = "online_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ONLINE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                        SnikketGroupedCard(modifier = Modifier.fillMaxWidth()) {
                            onlineContacts.forEachIndexed { idx, contact ->
                                ContactListRow(
                                    contact = contact,
                                    onClick = {
                                        val uuid = SnikketRepository.startOrOpenChat(contact.jid)
                                        if (uuid != null) onOpenChat(uuid)
                                    },
                                )
                                if (idx < onlineContacts.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // All Contacts Section
            item(key = "all_contacts_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ALL CONTACTS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                    if (filtered.isEmpty()) {
                        SnikketGroupedCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PeopleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = if (query.isBlank()) "No Contacts Yet" else "No Matches",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (query.isBlank()) {
                                        "Invite a friend or add someone by their address."
                                    } else {
                                        "Try a different name or address."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        SnikketGroupedCard(modifier = Modifier.fillMaxWidth()) {
                            filtered.forEachIndexed { idx, contact ->
                                ContactListRow(
                                    contact = contact,
                                    onClick = {
                                        val uuid = SnikketRepository.startOrOpenChat(contact.jid)
                                        if (uuid != null) onOpenChat(uuid)
                                    },
                                )
                                if (idx < filtered.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Translucent frosted glass top bar
        SnikketGlassTopBar(
            backdropState = listBackdrop,
            fadeColor = MaterialTheme.colorScheme.background,
            centerTitle = true,
            title = {
                Text(
                    text = "Contacts",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            actions = {
                SnikketGlassIconButton(
                    onClick = onScanQrCode,
                    backdropState = listBackdrop,
                    size = 42.dp,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = "Scan QR Code",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    if (showAddContactDialog) {
        AlertDialog(
            onDismissRequest = { showAddContactDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Add contact", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (currentServer.isNotBlank()) {
                            "Enter their username (we'll use @$currentServer automatically) or full address like alex@other.org."
                        } else {
                            "Enter their full address like alex@chat.example.org."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = newContactInput,
                        onValueChange = {
                            newContactInput = it
                            addContactError = null
                        },
                        label = { Text("Username or address") },
                        placeholder = {
                            Text(if (currentServer.isNotBlank()) "maya or maya@$currentServer" else "maya@server.org")
                        },
                        isError = addContactError != null,
                        supportingText = addContactError?.let { err -> { Text(err) } },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                SnikketPrimaryGlassButton(
                    onClick = {
                        val uuid = SnikketRepository.startOrOpenChat(newContactInput)
                        if (uuid != null) {
                            showAddContactDialog = false
                            onOpenChat(uuid)
                        } else {
                            addContactError = "Please enter a valid username or address."
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Text("Start Chat", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddContactDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showCreateGroupSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreateGroupSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "New Private Group",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Group name") },
                    placeholder = { Text("Family, Weekend Trip…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (contacts.isNotEmpty()) {
                    Text(
                        text = "Add members (${selectedMembers.size} selected)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(contacts, key = { it.jid }) { contact ->
                            val selected = selectedMembers.contains(contact.jid)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (selected) selectedMembers.remove(contact.jid)
                                        else selectedMembers.add(contact.jid)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SnikketAvatar(
                                    name = contact.displayName,
                                    seed = contact.jid,
                                    size = 40.dp,
                                    isOnline = contact.isOnline,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = contact.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                SnikketPrimaryGlassButton(
                    onClick = {
                        if (groupName.isNotBlank()) {
                            SnikketRepository.createPrivateGroup(groupName, selectedMembers.toList()) { uuid ->
                                showCreateGroupSheet = false
                                if (uuid != null) onOpenChat(uuid)
                            }
                        }
                    },
                    enabled = groupName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Create Group", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun ContactActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ContactListRow(
    contact: ContactUi,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SnikketAvatar(
            name = contact.displayName,
            seed = contact.jid,
            size = 44.dp,
            isOnline = contact.isOnline,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = contact.presenceSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (contact.isOnline) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
