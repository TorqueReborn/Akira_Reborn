package com.ghostreborn.akira.ui.login

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ghostreborn.akira.ui.components.AkiraBranding
import com.ghostreborn.akira.ui.components.AkiraButton
import com.ghostreborn.akira.ui.components.AkiraInputField
import com.ghostreborn.akira.ui.theme.AkiraTheme

@Composable
fun LoginScreen(
    state: LoginUiState,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onVerificationTokenExtracted: (String) -> Unit,
    onDismissVerificationDialog: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissResponseDialog: () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            // Main Content Area
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 440.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(16.dp))

                    // Akira Branding Component
                    AkiraBranding()

                    Spacer(modifier = Modifier.height(36.dp))

                    // Email / Username Input
                    AkiraInputField(
                        value = state.email,
                        onValueChange = onEmailChanged,
                        hintText = "Email",
                        prefixIcon = Icons.Default.MailOutline,
                        isError = state.emailError != null,
                        errorMessage = state.emailError,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        ),
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Password Input
                    AkiraInputField(
                        value = state.password,
                        onValueChange = onPasswordChanged,
                        hintText = "Password",
                        prefixIcon = Icons.Default.Lock,
                        isPassword = true,
                        isError = state.passwordError != null,
                        errorMessage = state.passwordError,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                onSubmit()
                            },
                        ),
                    )

                    // Error Alert Banner
                    state.errorMessage?.let { error ->
                        if (error.isNotBlank()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Red.copy(alpha = 0.1f))
                                    .border(
                                        width = 1.dp,
                                        color = Color.Red.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // Primary Signature LOGIN Button
                    AkiraButton(
                        text = "LOGIN",
                        isLoading = state.isLoading,
                        enabled = !state.isLoading,
                        onClick = onSubmit,
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            // Cloudflare Turnstile Verification Modal Dialog
            if (state.isVerificationDialogVisible) {
                CloudflareVerificationDialog(
                    onTokenExtracted = onVerificationTokenExtracted,
                    onDismiss = onDismissVerificationDialog,
                )
            }

            // Temporary Response Dialog
            state.responseDialogText?.let { responseText ->
                AlertDialog(
                    onDismissRequest = onDismissResponseDialog,
                    title = {
                        Text(
                            text = "Login Response (Temporary)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    text = {
                        SelectionContainer {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                            ) {
                                Text(
                                    text = responseText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = onDismissResponseDialog) {
                            Text(
                                text = "OK",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                )
            }
        }
    }
}

@Composable
fun AkiraLoginScreen(
    modifier: Modifier = Modifier,
    onLoginSuccess: () -> Unit = {},
) {
    var state by remember { mutableStateOf(LoginUiState()) }
    val coroutineScope = rememberCoroutineScope()

    LoginScreen(
        state = state,
        onEmailChanged = { email -> state = state.copy(email = email, emailError = null) },
        onPasswordChanged = { password -> state = state.copy(password = password, passwordError = null) },
        onSubmit = {
            if (state.email.isBlank()) {
                state = state.copy(emailError = "Please enter your email or username.")
                return@LoginScreen
            }
            if (state.password.isBlank()) {
                state = state.copy(passwordError = "Please enter your password.")
                return@LoginScreen
            }
            // Trigger Turnstile verification dialog
            state = state.copy(isVerificationDialogVisible = true)
        },
        onVerificationTokenExtracted = { token ->
            state = state.copy(
                isVerificationDialogVisible = false,
                turnstileToken = token,
                isLoading = true,
            )
            coroutineScope.launch {
                val rawResponse = AuthRepository.authenticate(
                    usernameOrEmail = state.email,
                    rawPassword = state.password,
                    recaptchCode = token,
                )
                state = state.copy(
                    isLoading = false,
                    responseDialogText = rawResponse,
                )
            }
        },
        onDismissVerificationDialog = {
            state = state.copy(isVerificationDialogVisible = false)
        },
        onDismissResponseDialog = {
            state = state.copy(responseDialogText = null)
            onLoginSuccess()
        },
        modifier = modifier,
    )
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun LoginScreenLightPreview() {
    AkiraTheme(darkTheme = false) {
        AkiraLoginScreen()
    }
}

@Preview(name = "Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun LoginScreenDarkPreview() {
    AkiraTheme(darkTheme = true) {
        AkiraLoginScreen()
    }
}
