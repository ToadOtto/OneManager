# OneManager Project Rules & Guidelines

## 1. Build & Environment
- **Java Home**: Always use JDK 21 located at:
  `C:\Users\bobik\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2`
- **Build Command**:
  `cmd.exe /c "set JAVA_HOME=C:\Users\bobik\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2&& gradlew.bat test jar --daemon"`
- **External Directory**: Never modify files in `oneshop/`.
- **Jar Distribution**: After building `build/libs/OneManager-1.0.0.jar`, copy it to `build/libs/OneManager.jar`.
- **VCS**: Always commit working changes and push to `origin main`.

## 2. UI Development Guidelines (owo-ui)
- **Universal Scaling (Standard = GUI Scale 3)**:
  - All hub UI scaling must be based on GUI scale 3 as standard (`BASE_GUI_SCALE = 3.0`, `BASE_UI_SCALE = 0.70f`).
  - Calculate dynamic scale using:
    `float scale = (float) (0.70f * (3.0 / Minecraft.getInstance().getWindow().getGuiScale()));`
  - Ensure adapter dimensions and mouse interactions divide coordinates by this dynamic scale so UI is independent of player's GUI scale setting.
- **Text Wrapping**:
  - Always enforce `maxWidth(...)` on text labels inside cards, modal windows, and table rows to prevent text overflowing container bounds.
- **Tooltip & Scissor Safety**:
  - Never call `tooltip((Component) null)`—use explicit `shouldDrawTooltip()` checks or remove listeners to prevent scissor stack corruptions.
  - When rendering tooltips over modal dialogs or graph overlays, disable depth test and elevate Z-index (`Z >= 800`) to prevent modals from drawing over them.
- **No Bold Font**:
  - Never use `ChatFormatting.BOLD` (or bold font styles) anywhere in UI labels, headers, buttons, cards, or chat/system notifications. For visual hierarchy, use `ScaledLabelComponent`, color contrast, or `ChatFormatting.ITALIC` instead.
- **Button Click Audio Feedback (Standard Minecraft Button Click)**:
  - All primary navigation tab buttons in the left list, category switching buttons (such as in the professions tab), sub-tabs, interactive cards, and action buttons MUST play the standard Minecraft button click sound from settings:
    `UiSoundHelper.playButtonClick();` (invoking `Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));`).
  - Since custom owo-ui container components (`FlowLayout`, `StackLayout`) used as buttons do not play sound automatically, always ensure this sound is explicitly called in `mouseDown()` / click handlers when `button == 0`.
- **Spotlight Hover Effect (3-Pass Tinted Dim & Pop-Out)**:
  - When building interactive boards or dashboards with spotlight focus on hover, use `SpotlightHoverEffect` and a 3-pass draw pipeline:
    1. **Pass 1**: Set `skipNormalDraw = true` on spotlighted children/segments, call `super.draw(...)`, then `context.flush()`, then reset flags.
    2. **Pass 2**: Draw the subtle color-tinted dark scrim via `SpotlightHoverEffect.drawTintedScrim(...)` (defaults to ~13% tint of the hovered faction/element RGB or any custom caller RGB) — this flushes automatically.
    3. **Pass 3**: Draw the popped-out/scaled/lifted elements (and direct `Tesselator` geometry) above the scrim, then call `context.flush()`.
  - Full implementation details and edge cases are documented in `PROJECT_CONTEXT.md` (Section 8).

## 3. Project Knowledge Base
- **Full Architecture & Features**: Always refer to `PROJECT_CONTEXT.md` for complete documentation on all existing systems (Treasury, Chests, Graph, Characters, Laws, Notes, GUI tabs, Networking, Data storage). Update `PROJECT_CONTEXT.md` upon user request when new features are added.
