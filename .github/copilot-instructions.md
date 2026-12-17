# AI Coding Rules for Akira

## Component & Theme Rules
- Use `AkiraLogoGradientBrush` for brand headings and primary buttons.
- Use `AkiraInputField` for form fields and `AkiraButton` for main CTA buttons.
- Maintain `[Feature]Screen` (stateless) and `Akira[Feature]Screen` (stateful) pairing.
- Provide both Light and Dark mode `@Preview` composables for screen files.
- Place `modifier: Modifier = Modifier` as the first optional parameter in composables.
