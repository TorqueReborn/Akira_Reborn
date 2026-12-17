package com.ghostreborn.akira.ui.login

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val isVerificationDialogVisible: Boolean = false,
    val turnstileToken: String? = null,
    val errorMessage: String? = null,
    val responseDialogText: String? = null,
)
