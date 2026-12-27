package com.imeguard.client.gui;

import com.imeguard.client.ImeGuardConfig;
import com.imeguard.client.overlay.ImeOverlayRenderer;
import com.imeguard.client.overlay.OverlayColor;
import com.imeguard.client.overlay.OverlayTheme;
import com.imeguard.client.overlay.ThemeContrast;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Editor for one colour: four 0-255 channel sliders, a live preview, a
 * per-colour default reset, and a Done button back to the palette list.
 */
public final class ImeGuardColorEditScreen extends Screen {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int HINT = 0xFFA8B0BA;
    private static final int WARN = 0xFFFFC66D;
    private static final int PREVIEW_TOP = 30;

    private final Screen parent;
    private final OverlayColor color;
    private int currentArgb;
    private boolean dirty;

    public ImeGuardColorEditScreen(Screen parent, OverlayColor color) {
        super(Component.literal("IME Guard 配色 · " + color.label()));
        this.parent = parent;
        this.color = color;
    }

    private boolean showPreview() {
        return this.width >= 300 && this.height >= 232;
    }

    private int infoTop() {
        return showPreview() ? PREVIEW_TOP + 60 + 4 : 30;
    }

    @Override
    protected void init() {
        this.currentArgb = ImeGuardConfig.colorArgb(this.color);
        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        int slidersTop = this.infoTop() + 14;
        this.addRenderableWidget(new ChannelSlider(left, slidersTop, panelWidth, "红 R", 16, channel(16)));
        this.addRenderableWidget(new ChannelSlider(left, slidersTop + 24, panelWidth, "绿 G", 8, channel(8)));
        this.addRenderableWidget(new ChannelSlider(left, slidersTop + 48, panelWidth, "蓝 B", 0, channel(0)));
        this.addRenderableWidget(new ChannelSlider(left, slidersTop + 72, panelWidth, "不透明度 A", 24, channel(24)));

        int buttonsY = this.height - 30;
        this.addRenderableWidget(Button.builder(Component.literal("恢复此色默认"), button -> this.restoreColorDefault())
                .bounds(left, buttonsY, Math.min(120, panelWidth - 70), 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("完成"), button -> this.onClose())
                .bounds(left + panelWidth - 60, buttonsY, 60, 20)
                .build());
    }

    private int channel(int shift) {
        return (this.currentArgb >>> shift) & 0xFF;
    }

    private void setChannel(int shift, int value) {
        int next = (this.currentArgb & ~(0xFF << shift)) | ((value & 0xFF) << shift);
        if (next == this.currentArgb) {
            return;
        }
        this.currentArgb = next;
        ImeGuardConfig.setColor(this.color, next);
        this.dirty = true;
    }

    private void flushIfDirty() {
        if (this.dirty) {
            ImeGuardConfig.saveColors();
            this.dirty = false;
        }
    }

    private void restoreColorDefault() {
        ImeGuardConfig.resetColor(this.color);
        this.dirty = false;
        this.rebuildWidgets();
    }

    @Override
    public void tick() {
        super.tick();
        this.flushIfDirty();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        graphics.drawString(this.font, "配色 · " + this.color.label(), left, 12, WHITE, false);

        OverlayTheme theme = ImeGuardConfig.theme();
        List<ThemeContrast.Issue> contrastIssues = ThemeContrast.issues(theme);
        if (showPreview()) {
            ImeOverlayRenderer.renderPalettePreview(graphics, this.font, left, PREVIEW_TOP, panelWidth, theme,
                    ImeGuardConfig.fontShadowMode());
            if (!contrastIssues.isEmpty()) {
                String warning = "对比度偏低";
                graphics.drawString(this.font, warning,
                        left + panelWidth - 8 - this.font.width(warning), PREVIEW_TOP + 4, WARN, false);
            }
        }
        String hexLabel = "当前颜色 " + OverlayColor.format(this.currentArgb);
        graphics.drawString(this.font, hexLabel, left, this.infoTop(), HINT, false);
        if (!contrastIssues.isEmpty()) {
            String warning = this.contrastLabel(contrastIssues, panelWidth
                    - this.font.width(hexLabel) - 10);
            if (warning != null) {
                graphics.drawString(this.font, warning,
                        left + panelWidth - this.font.width(warning), this.infoTop(), WARN, false);
            }
        }
    }

    private String contrastLabel(List<ThemeContrast.Issue> issues, int availableWidth) {
        StringBuilder labels = new StringBuilder();
        for (ThemeContrast.Issue issue : issues) {
            if (!labels.isEmpty()) {
                labels.append('、');
            }
            labels.append(issue.label());
        }
        String detailed = "对比度偏低：" + labels;
        if (this.font.width(detailed) <= availableWidth) {
            return detailed;
        }
        return this.font.width("对比度偏低") <= availableWidth ? "对比度偏低" : null;
    }

    @Override
    public void onClose() {
        this.flushIfDirty();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public void removed() {
        this.flushIfDirty();
        super.removed();
    }

    private final class ChannelSlider extends AbstractSliderButton {
        private final String label;
        private final int shift;

        private ChannelSlider(int x, int y, int width, String label, int shift, int initialValue) {
            super(x, y, width, 20, Component.empty(), initialValue / 255.0);
            this.label = label;
            this.shift = shift;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(this.label + "：" + Math.round(this.value * 255.0)));
        }

        @Override
        protected void applyValue() {
            ImeGuardColorEditScreen.this.setChannel(this.shift, (int)Math.round(this.value * 255.0));
        }
    }
}
