package eu.siacs.conversations.ui.compose.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.ui.compose.theme.SnikketTheme

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onScanQrCode: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOnboardingComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.completed) {
        if (state.completed) {
            onOnboardingComplete()
        }
    }

    OnboardingContent(
        state = state,
        onGetStarted = { viewModel.openServerPicker(AuthMode.SIGN_UP) },
        onSignIn = { viewModel.openServerPicker(AuthMode.SIGN_IN) },
        onOpenServerPicker = { viewModel.openServerPicker() },
        onBackToWelcome = viewModel::backToWelcome,
        onScanQrCode = onScanQrCode,
        onRestoreBackup = onRestoreBackup,
        onServerInputChanged = viewModel::onServerInputChanged,
        onConfirmServerInput = { viewModel.confirmServerInput(context) },
        onAuthModeChanged = viewModel::setAuthMode,
        onUsernameChanged = viewModel::onUsernameChanged,
        onDisplayNameChanged = viewModel::onDisplayNameChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onAutoGeneratePasswordChanged = viewModel::onAutoGeneratePasswordChanged,
        onInviteCodeChanged = { viewModel.onInviteCodeChanged(context, it) },
        onSubmitAuth = viewModel::submitAuth,
        onCaptchaAnswerChanged = viewModel::onCaptchaAnswerChanged,
        onSubmitCaptcha = viewModel::submitCaptcha,
        onDismissCaptcha = viewModel::dismissCaptcha,
        modifier = modifier,
    )
}

@Composable
fun OnboardingContent(
    state: OnboardingUiState,
    onGetStarted: () -> Unit,
    onSignIn: () -> Unit,
    onOpenServerPicker: () -> Unit,
    onBackToWelcome: () -> Unit,
    onScanQrCode: () -> Unit,
    onRestoreBackup: () -> Unit,
    onServerInputChanged: (String) -> Unit,
    onConfirmServerInput: () -> Unit,
    onAuthModeChanged: (AuthMode) -> Unit,
    onUsernameChanged: (String) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onAutoGeneratePasswordChanged: (Boolean) -> Unit,
    onInviteCodeChanged: (String) -> Unit,
    onSubmitAuth: () -> Unit,
    onCaptchaAnswerChanged: (String) -> Unit,
    onSubmitCaptcha: () -> Unit,
    onDismissCaptcha: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        AnimatedContent(
            targetState = state.step,
            transitionSpec = {
                (fadeIn() + slideInHorizontally { it / 6 }) togetherWith
                    (fadeOut() + slideOutHorizontally { -it / 6 })
            },
            label = "onboarding_step",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) { step ->
            when (step) {
                OnboardingStep.WELCOME -> WelcomeStep(
                    isResolvingInvite = state.isResolvingInvite,
                    onGetStarted = onGetStarted,
                    onSignIn = onSignIn,
                    onScanQrCode = onScanQrCode,
                    onRestoreBackup = onRestoreBackup,
                )
                OnboardingStep.SERVER_PICKER -> ServerPickerStep(
                    input = state.serverInputText,
                    authMode = state.authMode,
                    isResolvingInvite = state.isResolvingInvite,
                    errorMessage = state.errorMessage,
                    onInputChange = onServerInputChanged,
                    onContinue = onConfirmServerInput,
                    onScanQrCode = onScanQrCode,
                    onBack = onBackToWelcome,
                )
                OnboardingStep.AUTH -> AuthStep(
                    state = state,
                    onBack = onBackToWelcome,
                    onChangeServer = onOpenServerPicker,
                    onScanQrCode = onScanQrCode,
                    onAuthModeChanged = onAuthModeChanged,
                    onUsernameChanged = onUsernameChanged,
                    onDisplayNameChanged = onDisplayNameChanged,
                    onPasswordChanged = onPasswordChanged,
                    onAutoGeneratePasswordChanged = onAutoGeneratePasswordChanged,
                    onInviteCodeChanged = onInviteCodeChanged,
                    onSubmit = onSubmitAuth,
                )
            }
        }
    }

    if (state.captcha != null) {
        AlertDialog(
            onDismissRequest = onDismissCaptcha,
            title = { Text("Quick verification") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Enter the characters shown below to finish creating your account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Image(
                        bitmap = state.captcha.bitmap.asImageBitmap(),
                        contentDescription = "Verification image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    OutlinedTextField(
                        value = state.captchaAnswer,
                        onValueChange = onCaptchaAnswerChanged,
                        label = { Text("Verification text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
            },
            confirmButton = {
                Button(onClick = onSubmitCaptcha) {
                    Text("Verify")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCaptcha) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun WelcomeStep(
    isResolvingInvite: Boolean,
    onGetStarted: () -> Unit,
    onSignIn: () -> Unit,
    onScanQrCode: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.ChatBubble,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(46.dp),
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Snikket",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Fast, simple, private messaging.\nEnd-to-end encrypted automatically.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (isResolvingInvite) {
            Spacer(modifier = Modifier.height(20.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "Reading invite link…",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(56.dp))

        Button(
            onClick = onGetStarted,
            enabled = !isResolvingInvite,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(
                text = "Get Started",
                style = MaterialTheme.typography.titleSmall,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        FilledTonalButton(
            onClick = onSignIn,
            enabled = !isResolvingInvite,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(
                text = "Sign In",
                style = MaterialTheme.typography.titleSmall,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onScanQrCode, enabled = !isResolvingInvite) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Scan Invite QR")
            }
            Text(
                text = "·",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            TextButton(onClick = onRestoreBackup, enabled = !isResolvingInvite) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Restore Backup",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ServerPickerStep(
    input: String,
    authMode: AuthMode,
    isResolvingInvite: Boolean,
    errorMessage: String?,
    onInputChange: (String) -> Unit,
    onContinue: () -> Unit,
    onScanQrCode: () -> Unit,
    onBack: () -> Unit,
) {
    val isSignIn = authMode == AuthMode.SIGN_IN

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        IconButton(onClick = onBack, enabled = !isResolvingInvite) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (isSignIn) "Sign in to your server" else "Connect to your server",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (isSignIn) {
                "Enter your server address or full account (for example, alex@chat.example.org)."
            } else {
                "Enter your server address, paste an invite link from a friend, or scan their invite QR code."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            enabled = !isResolvingInvite,
            label = {
                Text(
                    if (isSignIn) "Server address or account" else "Server address or invite link",
                )
            },
            placeholder = { Text("chat.example.org") },
            leadingIcon = { Icon(Icons.Rounded.Cloud, contentDescription = null) },
            singleLine = true,
            isError = errorMessage != null,
            supportingText = {
                if (errorMessage != null) {
                    Text(errorMessage)
                } else {
                    Text("You can enter a domain, handle, or paste a full invite link")
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onContinue() }),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onContinue,
            enabled = !isResolvingInvite,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            if (isResolvingInvite) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Reading invite link…", style = MaterialTheme.typography.titleSmall)
            } else {
                Text("Continue", style = MaterialTheme.typography.titleSmall)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        FilledTonalButton(
            onClick = onScanQrCode,
            enabled = !isResolvingInvite,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Scan Invite QR Code", style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun AuthStep(
    state: OnboardingUiState,
    onBack: () -> Unit,
    onChangeServer: () -> Unit,
    onScanQrCode: () -> Unit,
    onAuthModeChanged: (AuthMode) -> Unit,
    onUsernameChanged: (String) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onAutoGeneratePasswordChanged: (Boolean) -> Unit,
    onInviteCodeChanged: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var showInviteField by remember(state.inviteCode) { mutableStateOf(state.inviteCode.isNotBlank()) }
    val isSignUp = state.authMode == AuthMode.SIGN_UP
    val hasInvite = state.inviteContactJid != null || state.inviteCode.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack, enabled = !state.isConnecting) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }

            // Clean server chip — tappable to switch without technical jargon
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = !state.isConnecting, onClick = onChangeServer),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cloud,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = state.serverDomain,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            IconButton(onClick = onScanQrCode, enabled = !state.isConnecting) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan invite QR")
            }
        }

        if (hasInvite) {
            Spacer(modifier = Modifier.height(10.dp))
            val inviterName = state.inviteContactJid?.substringBefore("@")
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (!inviterName.isNullOrBlank()) {
                            "Invited by $inviterName — server set to ${state.serverDomain}"
                        } else {
                            "Invite ready — server set to ${state.serverDomain}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isSignUp) "Create your account" else "Welcome back",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isSignUp) {
                "Pick a username to start chatting privately on ${state.serverDomain}."
            } else {
                "Sign in to your account on ${state.serverDomain}."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(20.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = isSignUp,
                onClick = { onAuthModeChanged(AuthMode.SIGN_UP) },
                enabled = !state.isConnecting,
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                label = { Text("Create Account") },
            )
            SegmentedButton(
                selected = !isSignUp,
                onClick = { onAuthModeChanged(AuthMode.SIGN_IN) },
                enabled = !state.isConnecting,
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                label = { Text("Sign In") },
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = state.username,
            onValueChange = onUsernameChanged,
            enabled = !state.isConnecting && !state.fixedUsername,
            label = { Text("Username") },
            placeholder = { Text("alex") },
            leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
            singleLine = true,
            supportingText = {
                if (state.username.isNotBlank()) {
                    Text("Your address: ${state.username.trim().lowercase()}@${state.serverDomain}")
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        AnimatedVisibility(visible = isSignUp) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.displayName,
                    onValueChange = onDisplayNameChanged,
                    enabled = !state.isConnecting,
                    label = { Text("Your name (optional)") },
                    placeholder = { Text("Alex Rivera") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isSignUp) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = "Auto-generate secure password",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Fastest setup — saved securely on this phone",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = state.autoGeneratePassword,
                        onCheckedChange = onAutoGeneratePasswordChanged,
                        enabled = !state.isConnecting,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        AnimatedVisibility(visible = !isSignUp || !state.autoGeneratePassword) {
            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChanged,
                enabled = !state.isConnecting,
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (isSignUp) {
            Spacer(modifier = Modifier.height(8.dp))
            if (!showInviteField) {
                TextButton(
                    onClick = { showInviteField = true },
                    enabled = !state.isConnecting,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ConfirmationNumber,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Have an invite code?")
                }
            } else {
                OutlinedTextField(
                    value = state.inviteCode,
                    onValueChange = onInviteCodeChanged,
                    enabled = !state.isConnecting,
                    label = { Text("Invite code or link (optional)") },
                    leadingIcon = { Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        AnimatedVisibility(visible = state.errorMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            ) {
                Text(
                    text = state.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = onSubmit,
            enabled = !state.isConnecting,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = ButtonDefaults.ContentPadding,
        ) {
            if (state.isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = state.statusText ?: "Connecting…",
                    style = MaterialTheme.typography.titleSmall,
                )
            } else {
                Text(
                    text = if (isSignUp) "Create Account & Start" else "Sign In",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Messages are end-to-end encrypted automatically — no extra setup needed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WelcomePreviewLight() {
    SnikketTheme(darkTheme = false) {
        OnboardingContent(
            state = OnboardingUiState(step = OnboardingStep.WELCOME),
            onGetStarted = {},
            onSignIn = {},
            onOpenServerPicker = {},
            onBackToWelcome = {},
            onScanQrCode = {},
            onRestoreBackup = {},
            onServerInputChanged = {},
            onConfirmServerInput = {},
            onAuthModeChanged = {},
            onUsernameChanged = {},
            onDisplayNameChanged = {},
            onPasswordChanged = {},
            onAutoGeneratePasswordChanged = {},
            onInviteCodeChanged = {},
            onSubmitAuth = {},
            onCaptchaAnswerChanged = {},
            onSubmitCaptcha = {},
            onDismissCaptcha = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AuthPreviewDark() {
    SnikketTheme(darkTheme = true) {
        OnboardingContent(
            state = OnboardingUiState(
                step = OnboardingStep.AUTH,
                authMode = AuthMode.SIGN_UP,
                serverDomain = "chat.example.org",
                inviteContactJid = "maya@chat.example.org",
                username = "alex",
                displayName = "Alex Rivera",
            ),
            onGetStarted = {},
            onSignIn = {},
            onOpenServerPicker = {},
            onBackToWelcome = {},
            onScanQrCode = {},
            onRestoreBackup = {},
            onServerInputChanged = {},
            onConfirmServerInput = {},
            onAuthModeChanged = {},
            onUsernameChanged = {},
            onDisplayNameChanged = {},
            onPasswordChanged = {},
            onAutoGeneratePasswordChanged = {},
            onInviteCodeChanged = {},
            onSubmitAuth = {},
            onCaptchaAnswerChanged = {},
            onSubmitCaptcha = {},
            onDismissCaptcha = {},
        )
    }
}
