package com.imeguard.client.overlay;

import com.imeguard.client.ImeSnapshot;
import com.imeguard.client.TextTarget;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Draws the candidate panel using Minecraft's own GUI batch. Because this is
 * rendered by the game after the screen, it is visible in windowed, borderless
 * and exclusive fullscreen modes without relying on OS window z-order.
 *
 * <p>All colours come from an {@link OverlayTheme} snapshot so the in-game
 * overlay and the config-screen previews use exactly the same palette.</p>
 */
public final class ImeOverlayRenderer {
    // Vanilla renders command suggestions at +200, tooltips at +400, and some
    // recipe overlays at +1000. ScreenEvent.Render.Post is late enough to draw
    // after them, but the GUI depth test still depends on Z: without this lift
    // the sign model or suggestion list appears above the candidate panel.
    private static final float OVERLAY_Z = 1500.0F;
    private static final float MODE_BADGE_Z = OVERLAY_Z + 10.0F;

    // The preview card frame is deliberately fixed: it is not part of the
    // configurable theme.
    private static final int PREVIEW_FRAME = 0xFF5B6473;
    private static final int PREVIEW_BACKDROP = 0xFF10141B;
    private static final int PREVIEW_HINT = 0xFFA8B0BA;

    private ImeOverlayRenderer() {
    }

    /**
     * Small always-on badge while a text field is active, so the player can see
     * whether Microsoft Pinyin is currently in Chinese or English mode even
     * when no candidate window is visible. Placement follows the configured
     * BadgePosition around the caret and is kept outside the candidate panel.
     */
    public static void renderModeBadge(GuiGraphics graphics, Font font, int screenWidth, int screenHeight,
                                       TextTarget target, boolean chineseMode, boolean capsLockOn, BadgePosition position,
                                       OverlayLayout candidateLayout, OverlayTheme theme) {
        ModeBadgeLayout badge = ModeBadgeLayout.compute(
                screenWidth, screenHeight, target.cursorX(), target.cursorY(),
                font.lineHeight, font::width, chineseMode, capsLockOn, position, candidateLayout);

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, MODE_BADGE_Z);
        try {
            drawModeBadge(graphics, font, badge.x(), badge.y(), badge.label(), chineseMode, theme);
        } finally {
            graphics.pose().popPose();
        }
    }

    /**
     * Screen-space copy used inside configuration-screen previews. Geometry is
     * identical to the in-game overlay, but it deliberately stays at the
     * screen's normal Z so a hovered tooltip is drawn above the preview badge
     * instead of being covered by it.
     */
    public static void renderModeBadgePreview(GuiGraphics graphics, Font font, int screenWidth, int screenHeight,
                                              TextTarget target, boolean chineseMode, boolean capsLockOn,
                                              BadgePosition position, OverlayLayout candidateLayout,
                                              OverlayTheme theme) {
        ModeBadgeLayout badge = ModeBadgeLayout.compute(
                screenWidth, screenHeight, target.cursorX(), target.cursorY(),
                font.lineHeight, font::width, chineseMode, capsLockOn, position, candidateLayout);
        drawModeBadge(graphics, font, badge.x(), badge.y(), badge.label(), chineseMode, theme);
    }

    private static void drawModeBadge(GuiGraphics graphics, Font font, int left, int top, String label,
                                      boolean chineseMode, OverlayTheme theme) {
        int textWidth = font.width(label);
        int width = Math.max(20, textWidth + 8);
        int height = font.lineHeight + 4;
        int background = chineseMode ? theme.badgeChineseBackground() : theme.badgeEnglishBackground();
        int border = chineseMode ? theme.badgeChineseBorder() : theme.badgeEnglishBorder();
        graphics.fill(left - 1, top - 1, left + width + 1, top + height + 1, border);
        graphics.fill(left, top, left + width, top + height, background);
        graphics.drawString(font, label, left + (width - textWidth) / 2, top + 2, theme.badgeText(), false);
    }

    public static Optional<OverlayLayout> render(GuiGraphics graphics, Font font, int screenWidth, int screenHeight,
                                                 TextTarget target, ImeSnapshot snapshot, OverlayTheme theme,
                                                 FontShadowMode fontShadowMode) {
        if (snapshot == null || !snapshot.hasVisibleContent()) {
            return Optional.empty();
        }

        Optional<OverlayLayout> computed = OverlayLayout.compute(
                screenWidth, screenHeight,
                target.anchorX(), target.anchorY(),
                font.lineHeight, font::width,
                snapshot.preedit(), snapshot.cursorPosition(),
                snapshot.candidates(), snapshot.selectedIndex());
        if (computed.isEmpty()) {
            return Optional.empty();
        }

        OverlayLayout layout = computed.get();
        int left = layout.panelX();
        int top = layout.panelY();
        int right = left + layout.panelWidth();
        int bottom = top + layout.panelHeight();

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, OVERLAY_Z);
        try {
            graphics.fill(left - 1, top - 1, right + 1, bottom + 1, theme.panelBorder());
            graphics.fill(left, top, right, bottom, theme.panelBackground());

            for (OverlayLayout.Item item : layout.items()) {
                if (item.style() == OverlayLayout.Style.SELECTED_CANDIDATE) {
                    graphics.fill(item.x() - 2, item.y() - 1,
                            item.x() + item.width() + 2, item.y() + item.height() + 1,
                            theme.selectedBackground());
                }
                int color = switch (item.style()) {
                    case PREEDIT -> theme.preeditText();
                    case CANDIDATE -> theme.candidateText();
                    case SELECTED_CANDIDATE -> theme.selectedText();
                };
                graphics.drawString(font, item.text(), item.x(), item.y(), color,
                        fontShadowMode.useShadow(color));
            }
        } finally {
            graphics.pose().popPose();
        }
        return Optional.of(layout);
    }

    /**
     * Compact live palette preview used by both colour screens: a candidate
     * bar sample showing preedit / normal / selected colours, plus Chinese and
     * English badges showing every badge colour. The card is 60 GUI pixels high.
     */
    public static void renderPalettePreview(GuiGraphics graphics, Font font, int left, int top, int width,
                                            OverlayTheme theme, FontShadowMode fontShadowMode) {
        int cardHeight = 60;
        graphics.fill(left - 1, top - 1, left + width + 1, top + cardHeight + 1, PREVIEW_FRAME);
        graphics.fill(left, top, left + width, top + cardHeight, PREVIEW_BACKDROP);
        graphics.drawString(font, "实时预览", left + 8, top + 4, PREVIEW_HINT, false);

        int barX = left + 8;
        int barY = top + 16;
        int barWidth = width - 16;
        int barHeight = 21;
        graphics.fill(barX - 1, barY - 1, barX + barWidth + 1, barY + barHeight + 1, theme.panelBorder());
        graphics.fill(barX, barY, barX + barWidth, barY + barHeight, theme.panelBackground());

        int textY = barY + 6;
        int textX = barX + 6;
        String preedit = "nihao|";
        int preeditColor = theme.preeditText();
        graphics.drawString(font, preedit, textX, textY, preeditColor,
                fontShadowMode.useShadow(preeditColor));
        textX += font.width(preedit) + 8;
        textX = drawPreviewCandidate(graphics, font, textX, textY, "1 你好", true, theme, fontShadowMode);
        textX = drawPreviewCandidate(graphics, font, textX, textY, "2 拟好", false, theme, fontShadowMode);
        drawPreviewCandidate(graphics, font, textX, textY, "3 尼好", false, theme, fontShadowMode);

        int badgeY = barY + barHeight + 5;
        int badgeX = barX;
        badgeX += drawStaticBadge(graphics, font, badgeX, badgeY, "中文", true, theme) + 8;
        drawStaticBadge(graphics, font, badgeX, badgeY, "英文", false, theme);
    }

    private static int drawPreviewCandidate(GuiGraphics graphics, Font font, int x, int y, String text,
                                            boolean selected, OverlayTheme theme, FontShadowMode fontShadowMode) {
        int textWidth = font.width(text);
        if (selected) {
            graphics.fill(x - 2, y - 1, x + textWidth + 2, y + font.lineHeight + 1,
                    theme.selectedBackground());
        }
        int color = selected ? theme.selectedText() : theme.candidateText();
        graphics.drawString(font, text, x, y, color, fontShadowMode.useShadow(color));
        return x + textWidth + 9;
    }

    /** Draws a badge without caret-relative placement; caller gives the exact preview position. */
    private static int drawStaticBadge(GuiGraphics graphics, Font font, int left, int top, String label,
                                       boolean chineseMode, OverlayTheme theme) {
        int textWidth = font.width(label);
        int width = Math.max(20, textWidth + 8);
        int height = font.lineHeight + 4;
        int background = chineseMode ? theme.badgeChineseBackground() : theme.badgeEnglishBackground();
        int border = chineseMode ? theme.badgeChineseBorder() : theme.badgeEnglishBorder();
        graphics.fill(left - 1, top - 1, left + width + 1, top + height + 1, border);
        graphics.fill(left, top, left + width, top + height, background);
        graphics.drawString(font, label, left + (width - textWidth) / 2, top + 2, theme.badgeText(), false);
        return width;
    }
}
