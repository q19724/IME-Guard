package com.imeguard.client.gui;

import com.imeguard.client.ImeGuardConfig;
import com.imeguard.client.TextTarget;
import com.imeguard.client.overlay.BadgePosition;
import com.imeguard.client.overlay.FontShadowMode;
import com.imeguard.client.overlay.ImeOverlayRenderer;
import com.imeguard.client.overlay.OverlayTheme;
import com.imeguard.client.overlay.ThemePreset;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Dedicated configuration screen for IME Guard's settings. Enum-like values
 * use cycle buttons (never free-text fields); colours open a dedicated live
 * palette editor. The position preview uses the same badge geometry, colours
 * and font-shadow policy as the actual in-game overlay.
 */
public final class ImeGuardConfigScreen extends Screen {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int HINT = 0xFFA8B0BA;
    private final Screen parent;

    public ImeGuardConfigScreen(Screen parent) {
        super(Component.literal("IME Guard 配置"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        int buttonWidth = Math.min(160, Math.max(100, panelWidth - 100));
        int buttonX = left + panelWidth - buttonWidth;
        int firstRowY = Math.max(24, this.height / 2 - 108);
        int secondRowY = firstRowY + 28;
        int thirdRowY = secondRowY + 28;
        int fourthRowY = thirdRowY + 28;

        if (this.width >= 300) {
            this.addRenderableWidget(Button.builder(Component.literal("恢复全部默认…"),
                            button -> this.openResetAllConfirm())
                    .bounds(left, 4, 84, 18)
                    .build());
            this.addRenderableWidget(Button.builder(Component.literal("运行状态…"),
                            button -> this.openDiagnosticsScreen())
                    .bounds(left + panelWidth - 64, 4, 64, 18)
                    .build());
        }

        CycleButton<BadgePosition> badgeButton = CycleButton.<BadgePosition>builder(ImeGuardConfigScreen::badgeLabel)
                .withValues(BadgePosition.values())
                .withInitialValue(ImeGuardConfig.badgePosition())
                .displayOnlyValue()
                .create(buttonX, firstRowY, buttonWidth, 20, Component.literal("状态徽标位置"),
                        (button, value) -> saveBadgePosition(value));
        this.addRenderableWidget(badgeButton);

        CycleButton<ImeGuardConfig.CandidateNavigation> navigationButton = CycleButton
                .<ImeGuardConfig.CandidateNavigation>builder(ImeGuardConfigScreen::navigationLabel)
                .withValues(ImeGuardConfig.CandidateNavigation.values())
                .withInitialValue(ImeGuardConfig.candidateNavigation())
                .displayOnlyValue()
                .create(buttonX, secondRowY, buttonWidth, 20, Component.literal("候选方向键"),
                        (button, value) -> saveNavigation(value));
        this.addRenderableWidget(navigationButton);

        ThemePreset activePreset = ThemePreset.match(ImeGuardConfig.theme()).orElse(null);
        Component colorsLabel = Component.literal("编辑配色…（"
                + (activePreset == null ? "自定义" : activePreset.label()) + "）");
        this.addRenderableWidget(Button.builder(colorsLabel, button -> this.openColorsScreen())
                .bounds(buttonX, thirdRowY, buttonWidth, 20)
                .build());

        CycleButton<FontShadowMode> shadowButton = CycleButton
                .<FontShadowMode>builder(mode -> Component.literal("字体阴影：" + mode.label()))
                .withValues(FontShadowMode.values())
                .withInitialValue(ImeGuardConfig.fontShadowMode())
                .displayOnlyValue()
                .create(left, fourthRowY, panelWidth, 20, Component.literal("字体阴影"),
                        (button, value) -> saveFontShadow(value));
        shadowButton.setTooltip(Tooltip.create(fontShadowTooltip()));
        this.addRenderableWidget(shadowButton);

        this.addRenderableWidget(Button.builder(Component.literal("完成"), button -> this.onClose())
                .bounds(this.width / 2 - 60, this.height - 30, 120, 20)
                .build());
    }

    private static Component fontShadowTooltip() {
        StringBuilder text = new StringBuilder("字体阴影\n");
        for (FontShadowMode mode : FontShadowMode.values()) {
            text.append(mode.description()).append('\n');
        }
        text.append("点击按钮循环切换；效果会立即显示在实时预览和游戏中。");
        return Component.literal(text.toString());
    }

    private void openColorsScreen() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ImeGuardColorsScreen(this));
        }
    }

    private void openDiagnosticsScreen() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ImeGuardDiagnosticsScreen(this));
        }
    }

    private void openResetAllConfirm() {
        if (this.minecraft == null) {
            return;
        }
        this.minecraft.setScreen(new ConfirmScreen(this::confirmResetAll,
                Component.literal("恢复全部默认设置？"),
                Component.literal("候选方向键、状态徽标位置、字体阴影和 11 项界面配色都会恢复为初始默认值。\n不会删除存档、日志或配置文件。"),
                Component.literal("恢复默认"), Component.literal("取消")));
    }

    private void confirmResetAll(boolean confirmed) {
        if (confirmed) {
            ImeGuardConfig.resetAllSettings();
        }
        if (this.minecraft != null) {
            this.minecraft.setScreen(this);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        int firstRowY = Math.max(24, this.height / 2 - 108);
        int secondRowY = firstRowY + 28;
        int thirdRowY = secondRowY + 28;
        int fourthRowY = thirdRowY + 28;

        graphics.drawCenteredString(this.font, this.title, this.width / 2, 10, WHITE);
        graphics.drawString(this.font, "状态徽标位置", left, firstRowY + 6, WHITE, false);
        graphics.drawString(this.font, "候选方向键", left, secondRowY + 6, WHITE, false);
        graphics.drawString(this.font, "界面配色", left, thirdRowY + 6, WHITE, false);

        boolean showPreview = this.height >= 238 && this.width >= 300;
        if (showPreview) {
            renderPositionPreview(graphics, left, panelWidth, fourthRowY + 24);
        }
        graphics.drawCenteredString(this.font, "点击按钮切换；实时预览会显示配色与字体阴影效果。",
                this.width / 2, this.height - 44, HINT);
    }

    private void renderPositionPreview(GuiGraphics graphics, int left, int panelWidth, int top) {
        int height = 52;
        OverlayTheme theme = ImeGuardConfig.theme();
        FontShadowMode shadowMode = ImeGuardConfig.fontShadowMode();
        int textColor = theme.candidateText();
        graphics.fill(left - 1, top - 1, left + panelWidth + 1, top + height + 1, theme.panelBorder());
        graphics.fill(left, top, left + panelWidth, top + height, theme.panelBackground());
        graphics.drawString(this.font, "位置预览", left + 8, top + 4, textColor, false);

        String sample = "nihao";
        int textY = top + 24;
        int textX = left + panelWidth / 2 - this.font.width(sample) / 2;
        graphics.drawString(this.font, sample, textX, textY, textColor, shadowMode.useShadow(textColor));
        int caretX = textX + this.font.width(sample) + 1;
        // Vanilla EditBox cursors extend one pixel above and below the glyph
        // line; match that span so gap comparisons with the real overlay and
        // this preview agree.
        graphics.fill(caretX, textY - 1, caretX + 1, textY + this.font.lineHeight + 1, textColor);

        // Reuse the real in-game badge geometry, renderer and theme so the
        // preview cannot drift from actual placement or colour behaviour.
        TextTarget target = new TextTarget(caretX, textY, TextTarget.Kind.EDIT_BOX);
        ImeOverlayRenderer.renderModeBadgePreview(graphics, this.font, this.width, this.height,
                target, true, false, ImeGuardConfig.badgePosition(), null, theme);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private static void saveBadgePosition(BadgePosition value) {
        ImeGuardConfig.BADGE_POSITION.set(value.name());
        ImeGuardConfig.BADGE_POSITION.save();
    }

    private static void saveNavigation(ImeGuardConfig.CandidateNavigation value) {
        ImeGuardConfig.CANDIDATE_NAVIGATION.set(value.name());
        ImeGuardConfig.CANDIDATE_NAVIGATION.save();
    }

    private static void saveFontShadow(FontShadowMode value) {
        ImeGuardConfig.FONT_SHADOW.set(value.name());
        ImeGuardConfig.FONT_SHADOW.save();
    }

    private static Component badgeLabel(BadgePosition position) {
        return switch (position) {
            case ABOVE_LEFT -> Component.literal("上方 · 左对齐");
            case ABOVE_CENTER -> Component.literal("上方 · 居中");
            case ABOVE_RIGHT -> Component.literal("上方 · 右对齐");
            case BELOW_LEFT -> Component.literal("下方 · 左对齐");
            case BELOW_CENTER -> Component.literal("下方 · 居中");
            case BELOW_RIGHT -> Component.literal("下方 · 右对齐");
        };
    }

    private static Component navigationLabel(ImeGuardConfig.CandidateNavigation navigation) {
        return switch (navigation) {
            case LEFT_RIGHT -> Component.literal("左右键选词");
            case UP_DOWN -> Component.literal("上下键选词（原生）");
        };
    }
}
