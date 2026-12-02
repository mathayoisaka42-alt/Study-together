package com.example.ui.screens.privateworkspace

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PrivateSecurityNoticeBadge
import com.example.ui.components.SuccessBanner
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateVaultGateScreen(
    viewModel: PrivateWorkspaceViewModel,
    onBackToMemberDashboard: () -> Unit,
    unlockedContent: @Composable () -> Unit
) {
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    if (vaultState is VaultLockState.Unlocked) {
        unlockedContent()
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Private Workspace Vault") },
                navigationIcon = {
                    IconButton(onClick = onBackToMemberDashboard) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Member Dashboard")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_private_vault),
                    contentDescription = "Encrypted private workspace vault",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.Crop
                )

                PrivateSecurityNoticeBadge()

                actionMessage?.let { (ok, msg) ->
                    if (ok) SuccessBanner(msg, onDismiss = viewModel::clearMessage)
                    else ErrorBanner(msg, onDismiss = viewModel::clearMessage)
                }

                when (val state = vaultState) {
                    VaultLockState.Checking -> {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                Spacer(Modifier.size(12.dp))
                                Text("Checking private encryption metadata...")
                            }
                        }
                    }

                    is VaultLockState.Error -> {
                        ErrorBanner(state.message)
                        Button(onClick = viewModel::checkVaultStatus, modifier = Modifier.fillMaxWidth()) {
                            Text("Retry")
                        }
                    }

                    VaultLockState.NeedsSetup -> {
                        var passphrase by remember { mutableStateOf("") }
                        var confirmPassphrase by remember { mutableStateOf("") }
                        var showPass by remember { mutableStateOf(false) }
                        var localErr by remember { mutableStateOf<String?>(null) }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Create Your Personal Vault Key", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Choose a personal Vault Passphrase. Your notes and uploaded files are encrypted on your device before saving. The Admin never has your key and cannot reset or decrypt your content.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                localErr?.let { ErrorBanner(it, onDismiss = { localErr = null }) }

                                OutlinedTextField(
                                    value = passphrase,
                                    onValueChange = { passphrase = it },
                                    label = { Text("Vault Passphrase (min 6 chars)") },
                                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showPass = !showPass }) {
                                            Icon(if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = "Toggle visibility")
                                        }
                                    },
                                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vault_setup_passphrase_input")
                                )
                                OutlinedTextField(
                                    value = confirmPassphrase,
                                    onValueChange = { confirmPassphrase = it },
                                    label = { Text("Confirm Passphrase") },
                                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = {
                                        if (passphrase.length < 6) {
                                            localErr = "Passphrase must be at least 6 characters."
                                        } else if (passphrase != confirmPassphrase) {
                                            localErr = "Passphrases do not match."
                                        } else {
                                            localErr = null
                                            viewModel.createVault(passphrase)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("vault_setup_create_button")
                                ) {
                                    Text("Initialize Encrypted Private Workspace")
                                }
                            }
                        }
                    }

                    is VaultLockState.SetupRecoveryCreated -> {
                        var copied by remember { mutableStateOf(false) }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Save Your Recovery Key", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Back up this personal Recovery Key safely offline. If you forget your passphrase, only this Recovery Key can unlock your encrypted workspace. Neither the Admin nor UNI-LINK support can recover lost keys.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = NavyPrimary,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = state.recoveryKey,
                                            fontFamily = MonoFontFamily,
                                            color = GoldAccent,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = {
                                            clipboard.setText(AnnotatedString(state.recoveryKey))
                                            copied = true
                                        }) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy recovery key", tint = GoldAccent)
                                        }
                                    }
                                }
                                if (copied) {
                                    Text("Copied to clipboard.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Button(
                                    onClick = viewModel::acknowledgeRecoveryAndEnter,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("vault_enter_after_recovery_button")
                                ) {
                                    Text("I Have Backed Up My Key — Open Private Workspace")
                                }
                            }
                        }
                    }

                    is VaultLockState.Locked -> {
                        var secretInput by remember { mutableStateOf("") }
                        var useRecovery by remember { mutableStateOf(false) }
                        var showSecret by remember { mutableStateOf(false) }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = if (useRecovery) "Unlock with Recovery Key" else "Unlock Private Workspace",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedTextField(
                                    value = secretInput,
                                    onValueChange = { secretInput = it },
                                    label = { Text(if (useRecovery) "Recovery Key (XXXX-XXXX-...)" else "Vault Passphrase") },
                                    leadingIcon = { Icon(if (useRecovery) Icons.Filled.Key else Icons.Filled.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        if (!useRecovery) {
                                            IconButton(onClick = { showSecret = !showSecret }) {
                                                Icon(if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = "Toggle visibility")
                                            }
                                        }
                                    },
                                    visualTransformation = if (useRecovery || showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vault_unlock_input")
                                )
                                Button(
                                    onClick = {
                                        if (useRecovery) viewModel.unlockWithRecoveryKey(state.meta, secretInput)
                                        else viewModel.unlockWithPassphrase(state.meta, secretInput)
                                    },
                                    enabled = secretInput.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("vault_unlock_button")
                                ) {
                                    Text("Unlock Private Workspace")
                                }
                                TextButton(
                                    onClick = {
                                        useRecovery = !useRecovery
                                        secretInput = ""
                                    },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text(if (useRecovery) "Use Vault Passphrase instead" else "Forgot passphrase? Unlock with Recovery Key")
                                }
                            }
                        }
                    }

                    VaultLockState.Unlocked -> Unit
                }
            }
        }
    }
}
