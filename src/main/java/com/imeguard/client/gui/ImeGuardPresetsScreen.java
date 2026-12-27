package com.imeguard.client.gui;

import com.imeguard.client.ImeGuardConfig;
import com.imeguard.client.overlay.ImeOverlayRenderer;
import com.imeguard.client.overlay.ThemePreset;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Built-in style picker. Clicking a preset only selects it; the preview at the
 * top shows that preset without changing the current configuration. "应用此预设"
 * overwrites all eleven colours (never the other settings), after which any
 * manually edited colour is reported as custom.
 */
public final class ImeGuardPresetsScreen extends Screen {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int HINT = 0xFFA8B0BA;
    private static final int PREVIEW_TOP = 30;

    private final Screen parent;
    private ThemePreset selected;

    public ImeGuardPresetsScreen(Screen parent) {
        super(Component.literal("IME Guard 预设配色"));
        this.parent = parent;
        this.selected = ThemePreset.match(ImeGuardConfig.theme()).orElse(ThemePreset.DARK_DEFAULT);
    }

    private boolean showPreview() {
        return this.width >= 300 && this.height >= 232;
    }

    private int presetRowY() {
        return showPreview() ? 96 : 30;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        ThemePreset[] presets = ThemePreset.values();
        int gap = 4;
        int buttonWidth = (panelWidth - gap * (presets.length - 1)) / presets.length;
        int rowY = this.presetRowY();
        for (int index = 0; index < presets.length; index++) {
            ThemePreset preset = presets[index];
            Component label = Component.literal((preset == this.selected ? "✓ " : "") + preset.label());
            this.addRenderableWidget(Button.builder(label, button -> this.select(preset))
                    .bounds(left + index * (buttonWidth + gap), rowY, buttonWidth, 20)
                    .build());
        }

        int bottomY = this.height - 30;
        this.addRenderableWidget(Button.builder(Component.literal("返回"), button -> this.onClose())
                .bounds(left, bottomY, 78, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("应用此预设"), button -> this.applySelected())
                .bounds(left + panelWidth - 110, bottomY, 110, 20)
                .build());
    }

    private void select(ThemePreset preset) {
        if (this.selected != preset) {
            this.selected = preset;
            this.rebuildWidgets();
        }
    }

    private void applySelected() {
        ImeGuardConfig.applyPreset(this.selected);
        this.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        graphics.drawString(this.font, "IME Guard 预设配色", left, 12, WHITE, false);

        if (showPreview()) {
            ImeOverlayRenderer.renderPalettePreview(graphics, this.font, left, PREVIEW_TOP, panelWidth,
                    this.selected.theme(), ImeGuardConfig.fontShadowMode());
        }

        int rowY = this.presetRowY();
        graphics.drawString(this.font, this.selected.description(), left, rowY + 28, HINT, false);
        graphics.drawString(this.font, "选择预设可先看预览；应用会覆盖 11 项颜色，不改其他设置。",
                left, rowY + 42, HINT, false);
        ThemePreset current = ThemePreset.match(ImeGuardConfig.theme()).orElse(null);
        graphics.drawString(this.font, "当前配色：" + (current == null ? "自定义" : current.label()),
                left, rowY + 56, HINT, false);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
