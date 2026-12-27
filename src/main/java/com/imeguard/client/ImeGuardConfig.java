package com.imeguard.client;

import com.imeguard.client.overlay.BadgePosition;
import com.imeguard.client.overlay.FontShadowMode;
import com.imeguard.client.overlay.OverlayColor;
import com.imeguard.client.overlay.OverlayTheme;
import com.imeguard.client.overlay.ThemePreset;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client-only settings, written to config/imeguard-client.toml by NeoForge.
 * The file is read live, so edits saved while the game is running apply on
 * the next tick/frame without restarting.
 */
public final class ImeGuardConfig {
    public enum CandidateNavigation {
        /** Default: Left/Right select candidates, Up/Down are ignored while candidates are shown. */
        LEFT_RIGHT,
        /** Microsoft Pinyin's native behavior: Up/Down select candidates, Left/Right move the composition caret. */
        UP_DOWN
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /*
     * String values with validators are used instead of EnumValue on purpose.
     * ModConfigSpec.EnumValue appends an automatic English "#Allowed Values: ..."
     * comment, which would leave the generated Chinese config file bilingual.
     */
    public static final ModConfigSpec.ConfigValue<String> CANDIDATE_NAVIGATION = BUILDER
            .comment("微软拼音组字时的候选选择方向键。",
                    "LEFT_RIGHT（默认）：用左右键选择上一个/下一个候选；候选项显示期间，上下键不再选词。",
                    "UP_DOWN：微软拼音原生方式，用上下键选择候选，左右键在拼音文字内移动光标。",
                    "可选值：LEFT_RIGHT、UP_DOWN（不区分大小写）。")
            .define("candidateNavigation", CandidateNavigation.LEFT_RIGHT.name(), ImeGuardConfig::isValidCandidateNavigation);

    public static final ModConfigSpec.ConfigValue<String> BADGE_POSITION = BUILDER
            .comment("中英文状态徽标相对文本光标的位置。",
                    "可选值：ABOVE_LEFT、ABOVE_CENTER、ABOVE_RIGHT、BELOW_LEFT、BELOW_CENTER、BELOW_RIGHT（不区分大小写）。",
                    "分别表示：光标上方/下方，以及徽标的左边界/中心/右边界与光标对应边界对齐。",
                    "左对齐：徽标左边界（含描边）对齐光标左边界；右对齐：徽标右边界（含描边）对齐光标右边界；居中：徽标中心对齐光标中心。",
                    "徽标始终位于文字行的上方或下方，不会与文字同排；优先的一侧放不下时，会自动换到另一侧。",
                    "若与候选栏位置冲突，徽标会贴到候选栏外侧，避免遮住候选词。")
            .define("badgePosition", BadgePosition.ABOVE_RIGHT.name(), ImeGuardConfig::isValidBadgePosition);

    public static final ModConfigSpec.ConfigValue<String> FONT_SHADOW = BUILDER
            .comment("候选栏文字的字体阴影。",
                    "AUTO（默认）：浅色文字保留 Minecraft 阴影；文字与其阴影的亮度对比低于 3:1 时自动关闭阴影，避免深色文字在浅色背景上的重影。",
                    "ON：始终绘制 Minecraft 默认字体阴影（深色文字在浅色背景上可能出现重影）。",
                    "OFF：始终不绘制字体阴影。",
                    "可选值：AUTO、ON、OFF（不区分大小写）。可在配置界面“字体阴影”按钮循环切换。")
            .define("fontShadow", FontShadowMode.AUTO.name(), ImeGuardConfig::isValidFontShadow);

    private static final Map<OverlayColor, ModConfigSpec.ConfigValue<String>> COLOR_VALUES;
    public static final ModConfigSpec SPEC;

    static {
        BUILDER.comment("界面配色。颜色格式为 #AARRGGBB（例如 #F3151A22），也支持 #RRGGBB（不透明）。",
                        "可在游戏内“IME Guard 配置 → 编辑配色…”中用滑杆调整，也可手动编辑本段。",
                        "所有颜色都可以通过“恢复深色默认”回到最初的预设配色。")
                .push("colors");
        EnumMap<OverlayColor, ModConfigSpec.ConfigValue<String>> colors = new EnumMap<>(OverlayColor.class);
        for (OverlayColor color : OverlayColor.values()) {
            colors.put(color, BUILDER.comment(color.label() + "。")
                    .define(color.configKey(), color.defaultHex(), ImeGuardConfig::isValidColor));
        }
        BUILDER.pop();
        COLOR_VALUES = Collections.unmodifiableMap(colors);
        SPEC = BUILDER.build();
    }

    private ImeGuardConfig() {
    }

    public static CandidateNavigation candidateNavigation() {
        String value = CANDIDATE_NAVIGATION.get();
        if (value != null) {
            try {
                return CandidateNavigation.valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // The validator should have corrected an invalid value already; fall back safely.
            }
        }
        return CandidateNavigation.LEFT_RIGHT;
    }

    public static BadgePosition badgePosition() {
        String value = BADGE_POSITION.get();
        if (value != null) {
            try {
                return BadgePosition.valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // The validator should have corrected an invalid value already; fall back safely.
            }
        }
        return BadgePosition.ABOVE_RIGHT;
    }

    public static FontShadowMode fontShadowMode() {
        return FontShadowMode.parse(FONT_SHADOW.get());
    }

    public static int colorArgb(OverlayColor color) {
        Integer parsed = OverlayColor.parse(COLOR_VALUES.get(color).get());
        return parsed != null ? parsed : color.defaultArgb();
    }

    public static OverlayTheme theme() {
        return OverlayTheme.from(ImeGuardConfig::colorArgb);
    }

    /** Updates the in-memory/cached value immediately; call {@link #saveColors()} to flush it. */
    public static void setColor(OverlayColor color, int argb) {
        COLOR_VALUES.get(color).set(OverlayColor.format(argb));
    }

    public static void saveColors() {
        SPEC.save();
    }

    public static void resetColor(OverlayColor color) {
        setColor(color, color.defaultArgb());
        saveColors();
    }

    /** Restores the original dark palette; candidate navigation and badge position are untouched. */
    public static void resetAllColors() {
        for (OverlayColor color : OverlayColor.values()) {
            setColor(color, color.defaultArgb());
        }
        saveColors();
    }

    public static boolean colorsAreDefault() {
        for (OverlayColor color : OverlayColor.values()) {
            if (colorArgb(color) != color.defaultArgb()) {
                return false;
            }
        }
        return true;
    }

    /** Applies all eleven colours of a preset and flushes them to the config file. */
    public static void applyPreset(ThemePreset preset) {
        applyTheme(preset.theme());
    }

    public static void applyTheme(OverlayTheme theme) {
        for (OverlayColor color : OverlayColor.values()) {
            setColor(color, theme.value(color));
        }
        saveColors();
    }

    /** Restores every IME Guard setting (navigation, badge position, shadow, all colours) to its default. */
    public static void resetAllSettings() {
        CANDIDATE_NAVIGATION.set(CANDIDATE_NAVIGATION.getDefault());
        BADGE_POSITION.set(BADGE_POSITION.getDefault());
        FONT_SHADOW.set(FONT_SHADOW.getDefault());
        for (OverlayColor color : OverlayColor.values()) {
            setColor(color, color.defaultArgb());
        }
        SPEC.save();
    }

    private static boolean isValidCandidateNavigation(Object value) {
        return value instanceof String text && matchesEnum(CandidateNavigation.values(), text);
    }

    private static boolean isValidBadgePosition(Object value) {
        return value instanceof String text && matchesEnum(BadgePosition.values(), text);
    }

    private static boolean isValidFontShadow(Object value) {
        return value instanceof String text && matchesEnum(FontShadowMode.values(), text);
    }

    private static boolean isValidColor(Object value) {
        return value instanceof String text && OverlayColor.parse(text) != null;
    }

    private static boolean matchesEnum(Enum<?>[] allowed, String text) {
        String candidate = text.trim();
        for (Enum<?> entry : allowed) {
            if (entry.name().equalsIgnoreCase(candidate)) {
                return true;
            }
        }
        return false;
    }
}
