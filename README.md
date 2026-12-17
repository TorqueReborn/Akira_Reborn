# Akira (Android)

**Akira** is an anime watching and tracking application for Android, built with Kotlin, Jetpack Compose, and Material 3.

---

## 🏗️ Architecture & Project Structure

The project follows modern Android development best practices using declarative Jetpack Compose UI and unidirectional data flow (State/Events).

```
app/src/main/java/com/ghostreborn/akira/
├── MainActivity.kt                # Root activity & screen navigation host
├── ui/
│   ├── components/                # Reusable design system UI components
│   │   ├── AkiraBranding.kt       # Brand title & tagline (Gradient masked)
│   │   ├── AkiraButton.kt         # Signature 3-color gradient action button
│   │   └── AkiraInputField.kt     # Animated single-border input field
│   ├── login/                     # Authentication feature
│   │   ├── LoginScreen.kt         # Compose UI & preview definitions
│   │   └── LoginUiState.kt        # UI State data holder
│   └── theme/                     # Design system & theme tokens
│       ├── Color.kt               # Akira brand colors & gradient brushes
│       ├── Theme.kt               # Light/Dark Material 3 color schemes
│       └── Type.kt                # Typography scale
```

---

## 🎨 Design System Guidelines (For Developers & AI Agents)

When adding new screens or UI features to Akira, adhere to the following design tokens and patterns:

### 1. Color Palette & Gradients
- **Primary Accent**: Electric Violet (`AkiraPrimary` `#7C3AED`, `AkiraPrimaryLight` `#8B5CF6`).
- **Signature 3-Color Gradient**: Blue (`#3B82F6`) $\rightarrow$ Purple (`#8B5CF6`) $\rightarrow$ Pink (`#EC4899`). Available via `AkiraLogoGradientBrush` in `Color.kt`.
- **Surfaces**: Sleek dark background (`AkiraDarkBackground` `#0F0F14`, surface `#171720`).

### 2. Standard Components
- **Brand Title**: Use `AkiraBranding` for headers needing the gradient title and tagline.
- **Text Inputs**: Use `AkiraInputField` for text inputs to maintain consistent border animations and single-border styling.
- **Action Buttons**: Use `AkiraButton` for primary calls to action with the signature gradient.

### 3. Screen Structure Pattern
- **Stateless Composable**: Named `[Feature]Screen(state: [Feature]UiState, onEvent...)`.
- **Stateful Wrapper**: Named `Akira[Feature]Screen(modifier: Modifier...)` managing state or ViewModel interaction.
- **Previews**: Include both Light and Dark mode `@Preview` annotations (`[Feature]ScreenLightPreview` & `[Feature]ScreenDarkPreview`).

---

## 🚀 Building the Project

Run Gradle build from Android Studio or command line:

```bash
./gradlew assembleDebug
```
