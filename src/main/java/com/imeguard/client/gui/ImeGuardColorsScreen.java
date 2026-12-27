package com.imeguard.client.gui;

import com.imeguard.client.ImeGuardConfig;
import com.imeguard.client.overlay.ImeOverlayRenderer;
import com.imeguard.client.overlay.OverlayColor;
import com.imeguard.client.overlay.OverlayTheme;
import com.imeguard.client.overlay.ThemeContrast;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Palette overview: a live preview, eleven colour entries grouped into the
 * candidate panel and mode badge columns, a reset button that restores the
 * original dark palette, and a Done button back to the main config screen.
 */
public final class ImeGuardColorsScreen extends Screen {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int HINT = 0xFFA8B0BA;
    private static final int WARN = 0xFFFFC66D;
    private static final int PREVIEW_TOP = 30;
    private static final int PREVIEW_HEIGHT = 60;
    private static final int COLUMN_GAP = 8;
    private static final int ROW_PITCH = 20;
    private static final int ROW_HEIGHT = 18;

    private final Screen parent;
    private final Map<OverlayColor, Button> colorButtons = new EnumMap<>(OverlayColor.class);
    private String notice = "";
    private long noticeUntil;

    public ImeGuardColorsScreen(Screen parent) {
        super(Component.literal("IME Guard 界面配色"));
        this.parent = parent;
    }

    private boolean showPreview() {
        return this.width >= 300 && this.height >= 232;
    }

    private int gridTop() {
        return showPreview() ? PREVIEW_TOP + PREVIEW_HEIGHT + 14 : 39;
    }

    private int headingTop() {
        return showPreview() ? PREVIEW_TOP + PREVIEW_HEIGHT + 2 : 27;
    }

    @Override
    protected void init() {
        this.colorButtons.clear();
        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        int resetWidth = 96;
        int doneWidth = 48;
        int presetWidth = 58;
        int doneX = left + panelWidth - doneWidth;
        int resetX = doneX - 4 - resetWidth;
        int presetX = resetX - 4 - presetWidth;

        this.addRenderableWidget(Button.builder(Component.literal("预设…"), button -> this.openPresets())
                .bounds(presetX, 6, presetWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("恢复深色默认"), button -> this.restoreDefaults())
                .bounds(resetX, 6, resetWidth, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("完成"), button -> this.onClose())
                .bounds(doneX, 6, doneWidth, 20)
                .build());

        int columnWidth = (panelWidth - COLUMN_GAP) / 2;
        int candidateCount = 0;
        for (OverlayColor color : OverlayColor.values()) {
            if (color.group() == OverlayColor.Group.CANDIDATE) {
                candidateCount++;
            }
        }
        for (OverlayColor color : OverlayColor.values()) {
            boolean candidateGroup = color.group() == OverlayColor.Group.CANDIDATE;
            int column = candidateGroup ? 0 : 1;
            int row = candidateGroup ? color.ordinal() : color.ordinal() - candidateCount;
            int x = left + column * (columnWidth + COLUMN_GAP);
            int y = this.gridTop() + row * ROW_PITCH;
            Button button = Button.builder(Component.literal(color.label()), pressed -> this.openColor(color))
                    .bounds(x, y, columnWidth, ROW_HEIGHT)
                    .build();
            this.addRenderableWidget(button);
            this.colorButtons.put(color, button);
        }
    }

    private void openColor(OverlayColor color) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ImeGuardColorEditScreen(this, color));
        }
    }

    private void openPresets() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ImeGuardPresetsScreen(this));
        }
    }

    private void restoreDefaults() {
        ImeGuardConfig.resetAllColors();
        this.notice = "已恢复深色默认配色。";
        this.noticeUntil = System.currentTimeMillis() + 3000L;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        graphics.drawString(this.font, this.width >= 360 ? "IME Guard 配色" : "配色", left, 12, WHITE, false);

        OverlayTheme theme = ImeGuardConfig.theme();
        List<ThemeContrast.Issue> contrastIssues = ThemeContrast.issues(theme);
        if (showPreview()) {
            ImeOverlayRenderer.renderPalettePreview(graphics, this.font, left, PREVIEW_TOP, panelWidth, theme,
                    ImeGuardConfig.fontShadowMode());
            if (!contrastIssues.isEmpty()) {
                drawContrastTag(graphics, left, panelWidth, PREVIEW_TOP);
            }
        }

        int columnWidth = (panelWidth - COLUMN_GAP) / 2;
        graphics.drawString(this.font, OverlayColor.Group.CANDIDATE.label(), left, this.headingTop(), HINT, false);
        graphics.drawString(this.font, OverlayColor.Group.BADGE.label(), left + columnWidth + COLUMN_GAP,
                this.headingTop(), HINT, false);

        for (Map.Entry<OverlayColor, Button> entry : this.colorButtons.entrySet()) {
            Button button = entry.getValue();
            int x = button.getX() + 4;
            int y = button.getY() + (button.getHeight() - 8) / 2;
            graphics.fill(x - 1, y - 1, x + 9, y + 9, 0xFFFFFFFF);
            graphics.fill(x, y, x + 8, y + 8, 0xFF10141B);
            graphics.fill(x, y, x + 8, y + 8, ImeGuardConfig.colorArgb(entry.getKey()));
        }

        int gridBottom = this.gridTop() + 5 * ROW_PITCH + ROW_HEIGHT;
        if (this.height - 16 >= gridBottom + 2) {
            String text;
            int color = HINT;
            if (System.currentTimeMillis() < this.noticeUntil && !this.notice.isEmpty()) {
                text = this.notice;
            } else if (!contrastIssues.isEmpty()) {
                text = this.contrastSummary(contrastIssues, panelWidth);
                color = WARN;
            } else {
                text = "点击颜色项打开滑条；改动立即生效并自动保存。";
            }
            graphics.drawCenteredString(this.font, text, this.width / 2, this.height - 16, color);
        }
    }

    private void drawContrastTag(GuiGraphics graphics, int left, int panelWidth, int top) {
        String warning = "对比度偏低";
        graphics.drawString(this.font, warning,
                left + panelWidth - 8 - this.font.width(warning), top + 4, WARN, false);
    }

    private String contrastSummary(List<ThemeContrast.Issue> issues, int panelWidth) {
        StringBuilder labels = new StringBuilder();
        for (ThemeContrast.Issue issue : issues) {
            if (!labels.isEmpty()) {
                labels.append('、');
            }
            labels.append(issue.label());
        }
        String full = "对比度偏低：" + labels + "（仍可保存）";
        if (this.font.width(full) <= panelWidth) {
            return full;
        }
        String labelsOnly = "对比度偏低：" + labels;
        return this.font.width(labelsOnly) <= panelWidth ? labelsOnly : "对比度偏低（仍可保存）";
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
