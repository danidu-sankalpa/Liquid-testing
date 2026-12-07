# Liquid-testing

Native Kotlin (Views, no Compose) Liquid Glass playground.

- `liquid/LiquidGlass.kt` – glass engine: `LiquidState` (source layer), `LiquidGlassView` (glass layer), AGSL lens shader
- `ArtDrawable.kt` – procedural fake images for testing
- Tap the ⚙ button in the app to tune frost / refraction / curve / dispersion / edge / saturation / contrast live
- Shader adapted from FletchMcKee/liquid (Apache-2.0), see NOTICE

Full lens effect needs Android 13+ (API 33). Android 12 gets blur + painted edges, older gets painted glass only.
