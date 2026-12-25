package eu.siacs.conversations.ui.compose.contacts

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.Config
import eu.siacs.conversations.data.ContactUi
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.ui.compose.components.SnikketAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartChatScreen(
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onInviteFriend: () -> Unit,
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
            contacts.filter {
                it.displayName.contains(query, ignoreCase = true) ||
                    it.username.contains(query, ignoreCase = true) ||
                    it.jid.contains(query, ignoreCase = true)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("New Message", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search contacts or type username…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                item(key = "actions") {
                    Column {
                        ListItem(
                            headlineContent = { Text("New Group", fontWeight = FontWeight.Medium) },
                            supportingContent = { Text("Create a private encrypted group chat") },
                            leadingContent = {
                                Icon(
                                    Icons.Rounded.GroupAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            modifier = Modifier.clickable {
                                groupName = ""
                                selectedMembers.clear()
                                showCreateGroupSheet = true
                            },
                        )
                        ListItem(
                            headlineContent = { Text("Add Person by Username", fontWeight = FontWeight.Medium) },
                            supportingContent = { Text("Start chatting with someone on $currentServer or another server") },
                            leadingContent = {
                                Icon(
                                    Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            modifier = Modifier.clickable {
                                newContactInput = query.trim()
                                addContactError = null
                                showAddContactDialog = true
                            },
                        )
                        ListItem(
                            headlineContent = { Text("Invite a Friend", fontWeight = FontWeight.Medium) },
                            supportingContent = { Text("Share an easy invite link or QR code") },
                            leadingContent = {
                                Icon(
                                    Icons.Rounded.QrCode2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            modifier = Modifier.clickable(onClick = onInviteFriend),
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    }
                }

                if (query.isNotBlank() && filtered.isEmpty()) {
                    item(key = "direct_start") {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clickable {
                                    val uuid = SnikketRepository.startOrOpenChat(query)
                                    if (uuid != null) onOpenChat(uuid)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(
                                        text = "Message \"$query\"",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    val previewHandle = SnikketRepository.normalizeContactHandle(query, currentServer)
                                    if (previewHandle != null) {
                                        Text(
                                            text = previewHandle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (filtered.isNotEmpty()) {
                    item(key = "contacts_header") {
                        Text(
                            text = "Contacts",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(items = filtered, key = { it.jid }) { contact ->
                        ContactRow(
                            contact = contact,
                            onClick = {
                                val uuid = SnikketRepository.startOrOpenChat(contact.jid)
                                if (uuid != null) onOpenChat(uuid)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showAddContactDialog) {
        AlertDialog(
            onDismissRequest = { showAddContactDialog = false },
            title = { Text("Add contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter their username (we'll use @$currentServer automatically) or full address like alex@other.org.",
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
                        placeholder = { Text("maya or maya@$currentServer") },
                        isError = addContactError != null,
                        supportingText = addContactError?.let { err -> { Text(err) } },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uuid = SnikketRepository.startOrOpenChat(newContactInput)
                        if (uuid != null) {
                            showAddContactDialog = false
                            onOpenChat(uuid)
                        } else {
                            addContactError = "Please enter a valid username or address."
                        }
                    },
                ) {
                    Text("Start Chat")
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
        ModalBottomSheet(onDismissRequest = { showCreateGroupSheet = false }) {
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
                                    .clickable {
                                        if (selected) selectedMembers.remove(contact.jid)
                                        else selectedMembers.add(contact.jid)
                                    }
                                    .padding(vertical = 8.dp),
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
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (groupName.isNotBlank()) {
                            SnikketRepository.createPrivateGroup(groupName, selectedMembers.toList()) { uuid ->
                                showCreateGroupSheet = false
                                if (uuid != null) onOpenChat(uuid)
                            }
                        }
                    },
                    enabled = groupName.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Text("Create Group")
                }
            }
        }
    }
}

@Composable
private fun ContactRow(
    contact: ContactUi,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SnikketAvatar(
            name = contact.displayName,
            seed = contact.jid,
            size = 46.dp,
            isOnline = contact.isOnline,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = contact.presenceSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (contact.isOnline) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
