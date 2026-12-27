package com.imeguard.client.gui;

import com.imeguard.client.ImeDiagnostics;
import com.imeguard.client.ImeGuardClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Read-only live status page. It answers "is the bridge attached, is this a
 * text target, did the last operation fail?" without requiring the player to
 * open the game log. The status snapshot is refreshed every tick and frame.
 */
public final class ImeGuardDiagnosticsScreen extends Screen {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int HINT = 0xFFA8B0BA;
    private static final int GOOD = 0xFF8FE3A1;
    private static final int WARN = 0xFFFFC66D;
    private static final int CARD_TOP = 24;

    private final Screen parent;
    private ImeDiagnostics latest;
    private Button retryButton;
    private String notice = "";
    private long noticeUntil;

    public ImeGuardDiagnosticsScreen(Screen parent) {
        super(Component.literal("IME Guard 运行状态"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.latest = ImeGuardClient.diagnostics();
        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        int y = this.height - 30;
        this.retryButton = this.addRenderableWidget(Button.builder(Component.literal("重新尝试挂接"),
                        button -> this.requestRetry())
                .bounds(left, y, 110, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("复制诊断"), button -> this.copyDiagnostics())
                .bounds(left + 114, y, 84, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.literal("返回"), button -> this.onClose())
                .bounds(left + panelWidth - 60, y, 60, 20)
                .build());
        this.syncRetryButton();
    }

    private void syncRetryButton() {
        if (this.retryButton != null) {
            this.retryButton.active = this.latest.nativeAvailable() && !this.latest.attached();
        }
    }

    @Override
    public void tick() {
        super.tick();
        this.latest = ImeGuardClient.diagnostics();
        this.syncRetryButton();
    }

    private void requestRetry() {
        ImeGuardClient.requestAttachRetry();
        this.notice = "已请求重新尝试挂接，状态会自动刷新。";
        this.noticeUntil = System.currentTimeMillis() + 3000L;
        this.latest = ImeGuardClient.diagnostics();
        this.syncRetryButton();
    }

    private void copyDiagnostics() {
        if (this.minecraft == null) {
            return;
        }
        this.latest = ImeGuardClient.diagnostics();
        this.minecraft.keyboardHandler.setClipboard(this.toClipboardText(this.latest));
        this.notice = "诊断信息已复制到剪贴板。";
        this.noticeUntil = System.currentTimeMillis() + 3000L;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int panelWidth = Math.min(350, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        int cardBottom = this.height - 52;

        graphics.drawString(this.font, this.title, left, 10, WHITE, false);
        graphics.fill(left - 1, CARD_TOP - 1, left + panelWidth + 1, cardBottom + 1, 0xFF3B4B60);
        graphics.fill(left, CARD_TOP, left + panelWidth, cardBottom, 0xE610141B);

        int labelX = left + 8;
        int valueX = left + 106;
        int valueWidth = panelWidth - 112;
        int y = CARD_TOP + 8;
        y = this.row(graphics, labelX, valueX, valueWidth, y, "IME Guard 版本", this.latest.version(), WHITE);
        y = this.row(graphics, labelX, valueX, valueWidth, y, "原生桥",
                this.latest.nativeAvailable() ? "已加载" : "未加载",
                this.latest.nativeAvailable() ? GOOD : WARN);
        y = this.row(graphics, labelX, valueX, valueWidth, y, "窗口挂接",
                (this.latest.attached() ? "已挂接" : "未挂接")
                        + " · 已尝试 " + this.latest.attachAttempts() + " 次",
                this.latest.attached() ? GOOD : WARN);
        y = this.row(graphics, labelX, valueX, valueWidth, y, "焦点 / 文字输入",
                (this.latest.windowActive() ? "窗口有焦点" : "窗口无焦点") + " · 文字输入"
                        + (this.latest.inputActive() ? "已启用" : "未启用"), WHITE);
        String current = this.latest.currentTarget().isEmpty() ? "无" : this.latest.currentTarget();
        current += "（界面：" + (this.latest.currentScreen().isEmpty() ? "无" : this.latest.currentScreen()) + "）";
        y = this.row(graphics, labelX, valueX, valueWidth, y, "当前输入位置", current, HINT);
        y = this.row(graphics, labelX, valueX, valueWidth, y, "最近输入位置",
                this.latest.lastTarget().isEmpty() ? "尚无记录" : this.latest.lastTarget(), HINT);
        y = this.row(graphics, labelX, valueX, valueWidth, y, "组字状态",
                this.latest.composing() ? "组字中 · 候选 " + this.latest.candidateCount() + " 项" : "未组字", WHITE);
        y = this.row(graphics, labelX, valueX, valueWidth, y, "模式 / Caps Lock",
                (this.latest.modeKnown() ? (this.latest.chineseMode() ? "中文" : "英文") : "未知")
                        + " · Caps Lock " + (this.latest.capsLockOn() ? "开" : "关"), WHITE);
        String error = this.latest.latestError();
        y = this.row(graphics, labelX, valueX, valueWidth, y, "最近错误", error.isEmpty() ? "无" : error,
                error.isEmpty() ? WHITE : WARN);

        String footer = System.currentTimeMillis() < this.noticeUntil && !this.notice.isEmpty()
                ? this.notice : "窗口重新获得焦点时会自动重试挂接。";
        graphics.drawString(this.font, footer, left, this.height - 42,
                System.currentTimeMillis() < this.noticeUntil && !this.notice.isEmpty() ? GOOD : HINT, false);
    }

    private int row(GuiGraphics graphics, int labelX, int valueX, int valueWidth, int y,
                    String label, String value, int color) {
        graphics.drawString(this.font, label, labelX, y, HINT, false);
        graphics.drawString(this.font, this.fit(value, valueWidth), valueX, y, color, false);
        return y + 12;
    }

    private String fit(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        int end = text.length();
        while (end > 0 && this.font.width(text.substring(0, end) + ellipsis) > maxWidth) {
            end--;
            if (end > 0 && Character.isLowSurrogate(text.charAt(end))) {
                end--;
            }
        }
        return text.substring(0, end) + ellipsis;
    }

    private String toClipboardText(ImeDiagnostics state) {
        return "IME Guard diagnostics\n"
                + "version=" + state.version() + "\n"
                + "nativeAvailable=" + state.nativeAvailable() + "\n"
                + "attached=" + state.attached() + "\n"
                + "attachAttempts=" + state.attachAttempts() + "\n"
                + "windowActive=" + state.windowActive() + "\n"
                + "inputActive=" + state.inputActive() + "\n"
                + "currentScreen=" + state.currentScreen() + "\n"
                + "currentTarget=" + state.currentTarget() + "\n"
                + "lastTarget=" + state.lastTarget() + "\n"
                + "composing=" + state.composing() + "\n"
                + "candidateCount=" + state.candidateCount() + "\n"
                + "modeKnown=" + state.modeKnown() + "\n"
                + "chineseMode=" + state.chineseMode() + "\n"
                + "capsLockOn=" + state.capsLockOn() + "\n"
                + "lastAttachError=" + state.lastAttachError() + "\n"
                + "nativeError=" + state.nativeError() + "\n";
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
