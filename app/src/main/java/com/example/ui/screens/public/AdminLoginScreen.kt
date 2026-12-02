package com.example.ui.screens.public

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.firebase.AdminRepository
import com.example.data.firebase.AdminVerificationResult
import com.example.data.firebase.signOutUser
import com.example.data.model.UniLinkSpace
import com.example.security.InputValidators
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.UniLinkLogoBadge
import com.example.ui.theme.DangerRed
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminLoginScreen(
    adminRepository: AdminRepository,
    onBack: () -> Unit,
    onAdminAuthorizedWithSpace: (UniLinkSpace) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isChecking by remember { mutableStateOf(false) }
    var verification by remember { mutableStateOf<AdminVerificationResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Provisioning state for authorized Admins without a space yet
    var usernameInput by remember { mutableStateOf("") }
    var spaceNameInput by remember { mutableStateOf("") }
    var descriptionInput by remember { mutableStateOf("") }
    var isProvisioning by remember { mutableStateOf(false) }

    fun checkAuthorization() {
        isChecking = true
        errorMessage = null
        scope.launch {
            adminRepository.verifyAdminAccessAndLoadSpace()
                .onSuccess { res ->
                    isChecking = false
                    verification = res
                    if (res.authorized && res.space != null) {
                        onAdminAuthorizedWithSpace(res.space)
                    }
                }
                .onFailure { err ->
                    isChecking = false
                    errorMessage = err.localizedMessage ?: "Failed to verify Admin authorization."
                }
        }
    }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            checkAuthorization()
        } else {
            verification = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Environment") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_login_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home")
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
                UniLinkLogoBadge()

                errorMessage?.let {
                    ErrorBanner(message = it, onDismiss = { errorMessage = null })
                }

                when {
                    currentUser == null -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Admin Google Sign-In",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Only authorized and provisioned Admins can own a UNI-LINK space. Sign in with your verified Google account to continue.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                GoogleSignInButton(
                                    label = "Sign in with Google",
                                    testTag = "admin_google_signin_button",
                                    onAuthSuccess = { user -> currentUser = user },
                                    onAuthError = { msg -> errorMessage = msg }
                                )
                            }
                        }
                    }

                    isChecking -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text("Verifying Admin authorization with Firestore...")
                            }
                        }
                    }

                    verification?.authorized == false -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GppBad,
                                    contentDescription = "Access denied",
                                    tint = DangerRed,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Administrative Access Denied",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = DangerRed
                                )
                                Text(
                                    text = "Google account (${currentUser?.email ?: "unknown"}) is not registered as an authorized UNI-LINK Admin. Arbitrary Google users cannot self-register as Admins.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                OutlinedButton(
                                    onClick = {
                                        signOutUser(credentialManager, scope) {
                                            currentUser = null
                                            verification = null
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_denied_signout_button")
                                ) {
                                    Text("Sign Out & Switch Account")
                                }
                            }
                        }
                    }

                    verification?.authorized == true && verification?.space == null -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Claim Your UNI-LINK Space",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Signed in as ${currentUser?.email}. Create your unique Admin username (e.g., james). Members will use this username to find your space.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = usernameInput,
                                    onValueChange = { usernameInput = it },
                                    label = { Text("Unique Admin Username (e.g. james)") },
                                    supportingText = { Text("3–30 lowercase letters, numbers, or underscores") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("provision_username_input")
                                )

                                OutlinedTextField(
                                    value = spaceNameInput,
                                    onValueChange = { spaceNameInput = it },
                                    label = { Text("Space Title (e.g. Dr. James Physics Hub)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("provision_space_name_input")
                                )

                                OutlinedTextField(
                                    value = descriptionInput,
                                    onValueChange = { descriptionInput = it },
                                    label = { Text("Description (optional)") },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = {
                                        if (!InputValidators.isValidAdminUsername(usernameInput)) {
                                            errorMessage = "Username must be 3–30 lowercase alphanumeric/underscore characters."
                                            return@Button
                                        }
                                        isProvisioning = true
                                        errorMessage = null
                                        scope.launch {
                                            adminRepository.provisionAdminSpace(
                                                rawUsername = usernameInput,
                                                spaceName = spaceNameInput,
                                                description = descriptionInput
                                            ).onSuccess { space ->
                                                isProvisioning = false
                                                onAdminAuthorizedWithSpace(space)
                                            }.onFailure { err ->
                                                isProvisioning = false
                                                errorMessage = err.localizedMessage ?: "Failed to provision space."
                                            }
                                        }
                                    },
                                    enabled = !isProvisioning,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("provision_space_button")
                                ) {
                                    if (isProvisioning) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Create UNI-LINK Space")
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        signOutUser(credentialManager, scope) {
                                            currentUser = null
                                            verification = null
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Sign Out")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
