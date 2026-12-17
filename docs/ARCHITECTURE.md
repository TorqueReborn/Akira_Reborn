# Architecture Overview

Akira is built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

## Project Layout

```
app/src/main/java/com/ghostreborn/akira/
├── MainActivity.kt
└── ui/
    ├── components/
    │   ├── AkiraBranding.kt
    │   ├── AkiraButton.kt
    │   └── AkiraInputField.kt
    ├── login/
    │   ├── LoginScreen.kt
    │   └── LoginUiState.kt
    └── theme/
        ├── Color.kt
        ├── Theme.kt
        └── Type.kt
```

## Core Patterns

- **UI State & Screen Pairing**: Each screen features an immutable state data class (e.g., `LoginUiState`), a stateless composable (`LoginScreen`), and a stateful entry composable (`AkiraLoginScreen`).
- **Reusable UI Components**: Core UI elements are defined under `ui/components/`.
- **Previews**: All screens include Light and Dark mode Compose `@Preview` functions.
