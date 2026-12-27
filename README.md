# IME Guard

**Context-aware input method control for Minecraft on Windows**  
**Windows 平台 Minecraft 的上下文感知输入法控制**

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-5FA55A?style=flat-square)
![NeoForge 21.1.268](https://img.shields.io/badge/NeoForge-21.1.268-E86D17?style=flat-square)
[![Version 1.0.0](https://img.shields.io/badge/version-1.0.0-3B82F6?style=flat-square)](../../releases/latest)
[![License Apache 2.0](https://img.shields.io/badge/license-Apache--2.0-blue?style=flat-square)](LICENSE)

IME Guard is a client-side mod for **Minecraft 1.21.1 / NeoForge** that keeps Microsoft Pinyin from interfering with normal gameplay, then activates it automatically when a text field is focused. Pre-edit text and candidates are rendered inside Minecraft, so they remain readable in windowed, borderless, and exclusive fullscreen modes.

IME Guard 是面向 **Minecraft 1.21.1 / NeoForge** 的客户端输入法辅助模组：正常游玩时阻止微软拼音干扰操作，聚焦文字输入框时自动启用输入法，并在游戏内绘制预编辑文本与候选栏；窗口、无边框全屏和独占全屏下都能清晰使用。

| Current release / 当前正式版 | Authors / 作者 | License / 许可证 |
|---|---|---|
| **v1.0.0** | q19724, DeepSeek Harness | [Apache License 2.0](LICENSE) |

> **Ports welcome!** Anyone is welcome to port IME Guard to other Minecraft versions or other mod loaders.  
> **欢迎移植！** 欢迎任何人将此模组迁移到其他 Minecraft 版本或其他模组加载器。

## Screenshots / 界面预览

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/config-preview.png" alt="IME Guard configuration screen and live position preview" width="100%"><br>
      <sub>Configuration and live position preview / 配置界面与实时位置预览</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/mods-screen.png" alt="IME Guard 1.0.0 in the NeoForge Mods screen" width="100%"><br>
      <sub>Mods screen metadata / Mods 列表中的版本、作者与双语说明</sub>
    </td>
  </tr>
</table>

## Features / 功能

- **Automatic IME gating.** Suspends Minecraft's Windows input-method context during normal gameplay and restores it when a text field is focused. There is no need to install a second keyboard layout or to change Microsoft Pinyin's own Shift behavior.  
  **输入法上下文自动切换。** 非文字输入时暂挂 Minecraft 窗口的输入法上下文，聚焦文字输入时自动恢复；不需要额外安装英文键盘布局，也不需要改变微软拼音自己的 Shift 中英文切换。

- **In-game composition and candidates.** The system composition popup is hidden; pre-edit text and candidates are drawn at the input position by Minecraft itself. Because the overlay is part of the game image, it does not depend on OS window z-order.  
  **游戏内绘制组字与候选栏。** 隐藏系统候选窗，由 Minecraft 在输入位置附近自行绘制预编辑文本和候选栏；不依赖系统窗口置顶，全屏下同样可见。

- **Broad vanilla text-field coverage.** Chat and commands, signs and hanging signs, books and quills, anvils, creative-mode search, server addresses, regular `EditBox` controls, and vanilla multiline boxes.  
  **覆盖常见原版文字输入位置。** 聊天与命令、告示牌与悬挂告示牌、书与笔、铁砧、创造模式搜索、服务器地址、通用 `EditBox` 和多行输入框。

- **Readable mode badge.** Shows `中文` / `英文` while typing, with `A` added when Caps Lock is on. Supports six placements: above or below the caret, combined with left, center, or right alignment.  
  **清晰的状态徽标。** 输入时显示 `中文` / `英文`，Caps Lock 开启时追加 `A`；支持光标上方/下方与左/中/右对齐共六种位置。

- **Choice of candidate navigation.** Use `LEFT_RIGHT` to select candidates with the left/right arrow keys while composing, or `UP_DOWN` for Microsoft Pinyin's native candidate navigation.  
  **候选方向键可选。** 使用 `LEFT_RIGHT` 时，组字且有候选期间用左右键选词；使用 `UP_DOWN` 时沿用微软拼音原生上下选词。

- **Customizable appearance.** Eleven configurable colors, five presets, per-color reset, WCAG contrast hints, and three font-shadow modes (`AUTO`, `ON`, `OFF`).  
  **外观可定制。** 11 项可配置颜色、5 套预设、单项恢复默认、WCAG 对比度提示，以及 `AUTO` / `ON` / `OFF` 三种字体阴影模式。

- **Diagnostics and recovery.** A runtime status page, clipboard diagnostic copy, manual attach retry, automatic retry when the game window regains focus, and a confirmed "restore all defaults" action.  
  **诊断与恢复。** 运行状态页、复制诊断、手动重试挂接、窗口重新聚焦时自动重试，以及带确认的“恢复全部默认”。

Everything runs locally: the mod makes no network requests, collects no telemetry, and adds no server-side code. It does not change the Windows default input method, language list, Microsoft Pinyin settings, or registry.  
所有功能都在本机运行：模组不发网络请求、不收集遥测，也没有服务端代码；不会修改 Windows 默认输入法、语言列表、微软拼音设置或注册表。

## Requirements / 运行要求

| Component / 组件 | Requirement / 要求 |
|---|---|
| Minecraft | 1.21.1 |
| Mod loader / 模组加载器 | NeoForge 21.1.268 |
| Java | 21 |
| Operating system / 操作系统 | Windows 10/11 x64 |
| Input method / 输入法 | Microsoft Pinyin（微软拼音） |
| Side / 安装端 | Client only（仅客户端） |

## Installation / 安装

1. Install **Minecraft 1.21.1** with **NeoForge 21.1.268**.  
   **安装** Minecraft 1.21.1 与 NeoForge 21.1.268。
2. Download the JAR from [GitHub Releases](../../releases/latest). Place one `imeguard-1.0.0-mc1.21.1-neoforge.jar` in the instance's `mods` folder. Remove any older IME Guard JAR first. Do not install it on a server.  
   从 [GitHub Releases](../../releases/latest) 下载 JAR，将**一个** `imeguard-1.0.0-mc1.21.1-neoforge.jar` 放入实例的 `mods` 文件夹。先移除旧的 IME Guard JAR；不要安装到服务端。
3. Make **Microsoft Pinyin** the active input method before launching the game.  
   启动游戏前，把 **微软拼音** 设为当前输入法。
4. Launch the game. Optionally open **Mods → IME Guard → Config** to adjust settings.  
   启动游戏。可选：打开 **模组 → IME Guard → 配置** 调整设置。

If the Mods screen still shows an older IME Guard version, another copy of the JAR is still in the `mods` folder.  
如果 Mods 列表仍显示旧的 IME Guard 版本，说明 `mods` 文件夹里还留有另一份旧 JAR。

## Configuration / 配置

Settings are stored in `config/imeguard-client.toml` and can also be changed from **Mods → IME Guard → Config** in-game. Changes apply immediately. The dedicated configuration screen is currently labeled in Chinese.

配置保存在 `config/imeguard-client.toml`，也可以在游戏内通过 **模组 → IME Guard → 配置** 修改，保存后立即生效。专用配置界面的按钮文字目前为中文。

| Option / 配置项 | Values / 可选值 | Description / 说明 |
|---|---|---|
| `candidateNavigation` | `LEFT_RIGHT` (default), `UP_DOWN` | `LEFT_RIGHT`: while composing with candidates, left/right select the previous/next candidate and up/down do not select. `UP_DOWN`: Microsoft Pinyin's native candidate navigation.<br>`LEFT_RIGHT`：组字且有候选时，左右键选择上一个/下一个候选，上下键不选词。`UP_DOWN`：使用微软拼音原生上下选词。 |
| `badgePosition` | `ABOVE_LEFT`, `ABOVE_CENTER`, `ABOVE_RIGHT` (default), `BELOW_LEFT`, `BELOW_CENTER`, `BELOW_RIGHT` | Places the badge above or below the text line. Left alignment aligns the badge's visible left border (including its 1 px outline) with the caret's left edge; right alignment aligns their visible right borders. Center alignment centers the badge on the caret. Left/right describe which edges are aligned, not which side of the caret the badge is on.<br>徽标只在文字行上方或下方。左对齐使徽标可见左边界（含 1 px 描边）与光标左边界重合；右对齐使两者的可见右边界重合；居中使徽标中心与光标中心对齐。左/右描述对齐的是哪条边界，不是徽标位于光标哪一侧。 |
| `fontShadow` | `AUTO` (default), `ON`, `OFF` | `AUTO`: draws text shadows unless the contrast between the text and its shadow is below 3:1. `ON`: always use Minecraft's text shadow. `OFF`: never use it.<br>`AUTO`：文字与其阴影亮度对比低于 3:1 时自动关闭阴影，否则保留。`ON`：始终绘制阴影。`OFF`：始终不绘制。 |

The Colors screen exposes eleven `[colors]` entries (`#AARRGGBB`), per-color reset, five presets, and non-blocking contrast hints. The full configuration reference, color table, and diagnostics details are in [DEVELOPMENT.md](DEVELOPMENT.md).

配色界面提供 11 项 `[colors]` 颜色（`#AARRGGBB`）、单项恢复默认、5 套预设和非阻断的对比度提示。完整配置参考、颜色表和诊断说明见 [DEVELOPMENT.md](DEVELOPMENT.md)。

## Building from source / 从源码构建

You need **JDK 21**. The Gradle wrapper is included in the repository.

需要 **JDK 21**；仓库已包含 Gradle wrapper。

```powershell
# Windows PowerShell
.\gradlew.bat build

# Optional: native parser checks (Windows, MinGW-w64 GCC)
.\gradlew.bat nativeLogicTest
```

```bash
# Linux / macOS
./gradlew build
```

The regular build writes the mod JAR to `build/libs/`. The prebuilt Windows x64 native DLL is already included, so a C compiler is only needed when rebuilding the DLL with `buildNativeWindows`. The repository's GitHub Actions workflow runs `./gradlew build` on Ubuntu for pushes and pull requests.

普通构建会把模组 JAR 输出到 `build/libs/`。Windows x64 原生 DLL 已随仓库提供，只有使用 `buildNativeWindows` 重新编译 DLL 时才需要 C 编译器。仓库的 GitHub Actions 工作流会在 Ubuntu 上对推送和拉取请求执行 `./gradlew build`。

## Verification / 验证

- **Java logic checks:** `OverlayLayoutTest` passes 177 checks in the v1.0.0 build.
- **Native parser checks:** 39 C checks pass with `nativeLogicTest` on Windows.
- **Client checks:** the v1.0.0 build and Mods-screen metadata were verified in an isolated development client. Microsoft Pinyin behavior and the manual regression checklist are documented in the project's test records.

- **Java 逻辑检查：** v1.0.0 构建中 `OverlayLayoutTest` 的 177 项检查全部通过。
- **原生解析检查：** Windows 下 `nativeLogicTest` 的 39 项 C 检查全部通过。
- **客户端检查：** v1.0.0 构建与 Mods 界面元数据已在隔离开发客户端中验证；微软拼音行为与手动回归清单见项目测试记录。

Regression checklists: [docs/QUICK_TEST.md](docs/QUICK_TEST.md) and [docs/MANUAL_TEST.md](docs/MANUAL_TEST.md).

回归清单见 [docs/QUICK_TEST.md](docs/QUICK_TEST.md) 与 [docs/MANUAL_TEST.md](docs/MANUAL_TEST.md)。

## Compatibility and limitations / 兼容范围与已知限制

- **Windows only, Microsoft Pinyin only.** The current release targets Windows 10/11 x64 and Microsoft Pinyin. Other input methods, including TSF-only or self-drawn candidate windows, are not guaranteed to work. Development and verification were performed on Windows 11.  
  **仅支持 Windows 与微软拼音。** 当前版本面向 Windows 10/11 x64 和微软拼音；其他输入法（尤其是只实现 TSF 或自绘候选窗的输入法）不保证可用。开发与验证主要在 Windows 11 上进行。

- **Minecraft 1.21.1 / NeoForge only.** Other Minecraft versions and other mod loaders are not supported by this repository; community ports are welcome.  
  **仅面向 Minecraft 1.21.1 / NeoForge。** 本仓库不提供其他 Minecraft 版本或其他加载器的支持，欢迎社区移植。

- **Vanilla text inputs only.** Recognized vanilla text fields are supported automatically; custom text widgets from other mods are not detected.  
  **仅自动适配原版文字输入位置。** 其他模组的自定义文本框不会被自动识别。

- **Display-only candidate list.** Candidates cannot be clicked with the mouse; number keys, Space, paging keys, and Enter continue to be handled by Microsoft Pinyin.  
  **候选栏仅用于显示。** 不支持鼠标点选候选；数字键、空格、翻页键和回车仍交给微软拼音处理。

- **No `/` auto-switch.** Automatically switching to English inside commands is not implemented.  
  **不实现 `/` 自动切换英文。** 在聊天或命令中不会自动切换输入法。

## License and porting / 许可证与移植

- **License:** [Apache License 2.0](LICENSE) (`Apache-2.0`). The full license text and attribution notices are also included in the JAR as `META-INF/LICENSE` and `META-INF/NOTICE`.
- **Authors:** q19724, DeepSeek Harness.
- **Porting:** You are welcome to port IME Guard to other Minecraft versions and other mod loaders; you do not need to ask for permission first. Keep the license and attribution notices, and mark files you modify. A link back is appreciated but not required.

- **许可证：** [Apache License 2.0](LICENSE)（`Apache-2.0`）。完整许可证正文与归属声明同时打包在 JAR 的 `META-INF/LICENSE` 和 `META-INF/NOTICE`。
- **作者：** q19724、DeepSeek Harness。
- **移植：** 欢迎将 IME Guard 迁移到其他 Minecraft 版本或其他模组加载器，无需事先取得作者同意。请保留许可证及归属声明，并在修改过的文件中注明更改。欢迎注明来源，但不强制。

IME Guard is an independent project and is not affiliated with Mojang Studios, Microsoft, or NeoForged.  
IME Guard 是独立项目，与 Mojang Studios、Microsoft、NeoForged 没有隶属关系。

## Development docs / 开发文档

- [DEVELOPMENT.md](DEVELOPMENT.md) — detailed feature guide, configuration reference, implementation notes, and test procedures.
- [docs/QUICK_TEST.md](docs/QUICK_TEST.md) — short regression checklist.
- [docs/MANUAL_TEST.md](docs/MANUAL_TEST.md) — full manual test checklist.
