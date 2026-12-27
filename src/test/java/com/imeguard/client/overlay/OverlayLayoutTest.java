package com.imeguard.client.overlay;

import com.imeguard.client.AttachRetryGate;
import com.imeguard.client.ImeSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;

/**
 * Dependency-free assertions. Run with `gradlew logicTest` (also part of check).
 */
public final class OverlayLayoutTest {
    private static final ToIntFunction<String> MEASURE = OverlayLayoutTest::measure;
    private static int checks;

    private OverlayLayoutTest() {
    }

    public static void main(String[] args) {
        emptyInputProducesNoPanel();
        basicLayoutSelectsAndPositions();
        cursorNeverSplitsSurrogatePair();
        panelFlipsAboveAndStaysOnScreen();
        longContentWrapsWithinPanel();
        snapshotClampsUntrustedIndices();
        badgeDefaultsAboveRightWithoutCoveringText();
        badgeAlignmentsFollowConfiguredCaretEdge();
        badgeVerticalGapsAreSymmetric();
        badgeFlipsVerticallyAtScreenEdges();
        badgeStacksOutsideCandidatePanel();
        badgeBelowPreferenceClearsBelowPanel();
        colorParsingAcceptsRgbAndArgb();
        colorDefaultsMatchOriginalDarkPalette();
        themeFromResolvesEveryColorRole();
        capsLockSuffixWidensBadge();
        contrastFormulaAndWarnings();
        presetsMatchAndPassContrast();
        fontShadowModesFollowPolicy();
        presetShadowPolicy();
        attachRetryGateReopensOnFocusGain();
        System.out.println("OverlayLayoutTest: " + checks + " checks passed.");
    }

    private static void emptyInputProducesNoPanel() {
        assertTrue(OverlayLayout.compute(320, 240, 10, 10, 9, MEASURE, "", 0, List.of(), 0).isEmpty(),
                "empty preedit and candidates should hide the panel");
    }

    private static void basicLayoutSelectsAndPositions() {
        Optional<OverlayLayout> computed = OverlayLayout.compute(320, 240, 100, 100, 9, MEASURE,
                "nihao", 5, List.of("你好", "拟好", "尼好"), 0);
        assertTrue(computed.isPresent(), "a composition should create a panel");
        OverlayLayout layout = computed.orElseThrow();
        assertTrue(layout.panelY() == 113, "panel should prefer the space below the caret");
        assertTrue(layout.panelX() >= 4 && layout.panelX() + layout.panelWidth() <= 316, "panel x should stay on screen");
        assertTrue(layout.panelY() >= 4 && layout.panelY() + layout.panelHeight() <= 236, "panel y should stay on screen");
        assertTrue(layout.items().size() == 4, "three candidates plus one preedit should be shown");
        assertTrue(layout.items().get(0).text().equals("nihao|"), "preedit should include its cursor marker");
        assertTrue(layout.items().get(0).style() == OverlayLayout.Style.PREEDIT, "first item should be the preedit");
        assertTrue(layout.items().get(1).style() == OverlayLayout.Style.SELECTED_CANDIDATE, "first candidate should be highlighted");
        assertTrue(layout.items().get(1).text().equals("1 你好"), "candidate numbering should be one-based per page");
    }

    private static void cursorNeverSplitsSurrogatePair() {
        assertTrue(OverlayLayout.withCursor("a😀b", 2).equals("a|😀b"), "cursor between surrogates must move before the pair");
        assertTrue(OverlayLayout.withCursor("a😀b", 99).equals("a😀b|"), "cursor should clamp to the end");
        assertTrue(OverlayLayout.withCursor("abc", -3).equals("|abc"), "cursor should clamp to the start");
    }

    private static void panelFlipsAboveAndStaysOnScreen() {
        Optional<OverlayLayout> computed = OverlayLayout.compute(320, 240, 316, 232, 9, MEASURE,
                "hao", 3, List.of("好", "号", "浩"), 1);
        assertTrue(computed.isPresent(), "near-bottom composition should still create a panel");
        OverlayLayout layout = computed.orElseThrow();
        assertTrue(layout.panelY() + layout.panelHeight() <= 232, "panel should move above a low caret");
        assertTrue(layout.panelX() + layout.panelWidth() <= 316, "panel should shift left when it would overflow the right edge");
        assertTrue(layout.panelX() >= 4 && layout.panelY() >= 4, "flipped panel must stay inside the top/left margins");
        assertTrue(layout.items().stream().anyMatch(item -> item.style() == OverlayLayout.Style.SELECTED_CANDIDATE),
                "selected candidate should remain highlighted after placement");
    }

    private static void longContentWrapsWithinPanel() {
        List<String> candidates = new ArrayList<>();
        for (int index = 0; index < 7; index++) {
            candidates.add("这是一个比较长的候选词" + index);
        }
        Optional<OverlayLayout> computed = OverlayLayout.compute(160, 240, 40, 40, 9, MEASURE,
                "zhe shi yi ge hen chang de pin yin yu ju", 12, candidates, 4);
        assertTrue(computed.isPresent(), "long content should still create a panel");
        OverlayLayout layout = computed.orElseThrow();
        assertTrue(layout.panelWidth() <= 152, "panel must respect the narrow screen width");
        assertTrue(layout.panelHeight() > 9 + 12, "candidate page should wrap onto more than one row");
        for (OverlayLayout.Item item : layout.items()) {
            assertTrue(item.x() >= layout.panelX() + OverlayLayout.PANEL_PADDING_X,
                    "item should start inside the panel's left padding");
            assertTrue(item.x() + item.width() <= layout.panelX() + layout.panelWidth() - OverlayLayout.PANEL_PADDING_X,
                    "item should fit inside the panel's content width");
        }
        String shownPreedit = layout.items().stream()
                .filter(item -> item.style() == OverlayLayout.Style.PREEDIT)
                .findFirst().orElseThrow().text();
        assertTrue(shownPreedit.endsWith("…"), "a too-wide preedit should be ellipsized");
    }

    private static void snapshotClampsUntrustedIndices() {
        ImeSnapshot snapshot = new ImeSnapshot(1, true, "ni", 99, List.of("你", "泥"), 99);
        assertTrue(snapshot.cursorPosition() == 2, "snapshot cursor should clamp to preedit length");
        assertTrue(snapshot.selectedIndex() == 1, "snapshot selection should clamp to the candidate page");
        assertTrue(snapshot.hasVisibleContent(), "non-empty composition should be visible");
        assertTrue(!ImeSnapshot.EMPTY.hasVisibleContent(), "empty snapshot should be hidden");
    }

    private static void badgeDefaultsAboveRightWithoutCoveringText() {
        ModeBadgeLayout badge = ModeBadgeLayout.compute(320, 240, 100, 100, 9, MEASURE, true,
                BadgePosition.ABOVE_RIGHT, null);
        assertTrue(badge.label().equals("中文"), "Chinese mode should use the Chinese badge label");
        assertTrue(badge.above(), "default preference should place the badge above the caret line");
        assertTrue(badge.y() + badge.height() <= 100, "an above badge must not overlap the caret's text line");
        assertTrue(badge.x() + badge.width() == 100,
                "ABOVE_RIGHT should align its visible right border (one pixel outside the fill) with the caret's right edge");
        ModeBadgeLayout english = ModeBadgeLayout.compute(320, 240, 100, 100, 9, MEASURE, false,
                BadgePosition.ABOVE_RIGHT, null);
        assertTrue(english.label().equals("英文"), "English mode should use the English badge label");
    }

    private static void badgeAlignmentsFollowConfiguredCaretEdge() {
        ModeBadgeLayout left = ModeBadgeLayout.compute(500, 300, 200, 100, 9, MEASURE, true,
                BadgePosition.ABOVE_LEFT, null);
        ModeBadgeLayout center = ModeBadgeLayout.compute(500, 300, 200, 100, 9, MEASURE, true,
                BadgePosition.ABOVE_CENTER, null);
        ModeBadgeLayout right = ModeBadgeLayout.compute(500, 300, 200, 100, 9, MEASURE, true,
                BadgePosition.ABOVE_RIGHT, null);
        assertTrue(left.x() - 1 == 200,
                "ABOVE_LEFT should align its visible left border (one pixel outside the fill) with the caret's left edge");
        assertTrue(center.x() + center.width() / 2 == 200, "ABOVE_CENTER should center the badge on the caret x");
        assertTrue(right.x() + right.width() + 1 == 201,
                "ABOVE_RIGHT should align its visible right border with the caret's right edge (caret x + 1)");
        assertTrue(left.y() == center.y() && center.y() == right.y(), "horizontal alignment must not change the vertical side");
        assertTrue(left.y() + left.height() <= 100, "all horizontal variants stay above the text line");
    }

    private static void badgeVerticalGapsAreSymmetric() {
        ModeBadgeLayout above = ModeBadgeLayout.compute(500, 300, 200, 100, 9, MEASURE, true,
                BadgePosition.ABOVE_CENTER, null);
        ModeBadgeLayout below = ModeBadgeLayout.compute(500, 300, 200, 100, 9, MEASURE, true,
                BadgePosition.BELOW_CENTER, null);
        // The EditBox cursor spans from lineTop-1 through lineTop+lineHeight
        // (11 rows for a 9 px font). The border's outer last/first row is
        // above.y()+height and below.y()-1, because the renderer adds one
        // border pixel around the 13 px layout box.
        int cursorTopRow = 100 - 1;
        int cursorBottomRow = 100 + 9;
        int aboveBlankRows = cursorTopRow - (above.y() + above.height()) - 1;
        int belowBlankRows = (below.y() - 1) - cursorBottomRow - 1;
        assertTrue(aboveBlankRows == 1, "an above badge should leave one blank row above the EditBox cursor");
        assertTrue(belowBlankRows == 1, "a below badge should leave one blank row below the EditBox cursor");
        assertTrue(aboveBlankRows == belowBlankRows, "the above/below cursor gap should be symmetric");
    }

    private static void badgeFlipsVerticallyAtScreenEdges() {
        ModeBadgeLayout nearTop = ModeBadgeLayout.compute(200, 120, 1, 2, 9, MEASURE, true,
                BadgePosition.ABOVE_RIGHT, null);
        assertTrue(!nearTop.above(), "a top-edge caret should flip the badge below the text line");
        assertTrue(nearTop.y() >= 2 + 9, "flipped badge must start below the caret's text line");
        assertTrue(nearTop.x() >= 4, "badge should stay inside the left screen margin");

        ModeBadgeLayout nearBottom = ModeBadgeLayout.compute(200, 120, 100, 105, 9, MEASURE, true,
                BadgePosition.BELOW_CENTER, null);
        assertTrue(nearBottom.above(), "a bottom-edge caret should flip the badge above the text line");
        assertTrue(nearBottom.y() + nearBottom.height() <= 105, "flipped badge must end above the caret's text line");
    }

    private static void badgeStacksOutsideCandidatePanel() {
        Optional<OverlayLayout> computed = OverlayLayout.compute(320, 240, 100, 228, 9, MEASURE,
                "nihao", 5, List.of("你好", "拟好", "尼好"), 0);
        assertTrue(computed.isPresent(), "test setup should produce a candidate panel");
        OverlayLayout panel = computed.orElseThrow();
        ModeBadgeLayout badge = ModeBadgeLayout.compute(320, 240, 100, 228, 9, MEASURE, true,
                BadgePosition.ABOVE_RIGHT, panel);
        assertTrue(badge.above(), "above preference should still place the badge above the caret");
        assertTrue(badge.y() + badge.height() <= panel.panelY() - 3,
                "badge should stack above the candidate panel instead of covering candidates");
        assertTrue(panel.panelY() + panel.panelHeight() <= 228 - 4,
                "candidate panel itself should still sit above the chat input line");
    }

    private static void badgeBelowPreferenceClearsBelowPanel() {
        Optional<OverlayLayout> computed = OverlayLayout.compute(320, 240, 60, 20, 9, MEASURE,
                "ni", 2, List.of("你", "泥"), 0);
        assertTrue(computed.isPresent(), "test setup should produce a below-caret panel");
        OverlayLayout panel = computed.orElseThrow();
        assertTrue(panel.panelY() > 20, "search-box candidate panel should prefer below the caret");
        ModeBadgeLayout badge = ModeBadgeLayout.compute(320, 240, 60, 20, 9, MEASURE, true,
                BadgePosition.BELOW_LEFT, panel);
        assertTrue(!badge.above(), "below preference should keep the badge below the text line");
        assertTrue(badge.y() >= panel.panelY() + panel.panelHeight() + 3,
                "below badge should be moved past the candidate panel instead of overlapping it");
    }

    private static void colorParsingAcceptsRgbAndArgb() {
        assertTrue(OverlayColor.parse("#F3151A22") == 0xF3151A22, "8-digit ARGB should parse");
        assertTrue(OverlayColor.parse("F3151A22") == 0xF3151A22, "the leading # should be optional");
        assertTrue(OverlayColor.parse("#3b4b60") == 0xFF3B4B60, "6-digit RGB should imply opaque alpha and be case-insensitive");
        assertTrue(OverlayColor.parse("  #FF3B4B60  ") == 0xFF3B4B60, "surrounding whitespace should be ignored");
        assertTrue(OverlayColor.parse("#00112233") == 0x00112233, "zero alpha should be preserved");
        assertTrue(OverlayColor.parse("#12345") == null, "a short hex value must be rejected");
        assertTrue(OverlayColor.parse("#GGGGGG") == null, "non-hex digits must be rejected");
        assertTrue(OverlayColor.parse("") == null, "an empty value must be rejected");
        assertTrue(OverlayColor.parse(null) == null, "null must be rejected");
        assertTrue(OverlayColor.format(0x00112233).equals("#00112233"), "format should emit canonical #AARRGGBB");
        for (OverlayColor color : OverlayColor.values()) {
            assertTrue(OverlayColor.parse(color.defaultHex()).equals(color.defaultArgb()),
                    color.name() + " default hex must round-trip to its ARGB default");
        }
    }

    private static void colorDefaultsMatchOriginalDarkPalette() {
        OverlayTheme theme = OverlayTheme.DEFAULT;
        assertTrue(theme.panelBackground() == 0xF3151A22, "panel background default changed");
        assertTrue(theme.panelBorder() == 0xFF3B4B60, "panel border default changed");
        assertTrue(theme.preeditText() == 0xFFFFD58A, "preedit default changed");
        assertTrue(theme.candidateText() == 0xFFE7ECF3, "candidate text default changed");
        assertTrue(theme.selectedBackground() == 0xFF355B82, "selected background default changed");
        assertTrue(theme.selectedText() == 0xFFFFFFFF, "selected text default changed");
        assertTrue(theme.badgeChineseBackground() == 0xFF284D72, "Chinese badge background default changed");
        assertTrue(theme.badgeChineseBorder() == 0xFF89B2D9, "Chinese badge border default changed");
        assertTrue(theme.badgeEnglishBackground() == 0xFF3B4048, "English badge background default changed");
        assertTrue(theme.badgeEnglishBorder() == 0xFF87919E, "English badge border default changed");
        assertTrue(theme.badgeText() == 0xFFF5F7FA, "badge text default changed");
    }

    private static void themeFromResolvesEveryColorRole() {
        OverlayTheme theme = OverlayTheme.from(color -> 0xFF000000 | color.ordinal());
        assertTrue(theme.panelBackground() == 0xFF000000, "theme should resolve panel background from its role");
        assertTrue(theme.panelBorder() == 0xFF000001, "theme should resolve panel border from its role");
        assertTrue(theme.preeditText() == 0xFF000002, "theme should resolve preedit text from its role");
        assertTrue(theme.candidateText() == 0xFF000003, "theme should resolve candidate text from its role");
        assertTrue(theme.selectedBackground() == 0xFF000004, "theme should resolve selected background from its role");
        assertTrue(theme.selectedText() == 0xFF000005, "theme should resolve selected text from its role");
        assertTrue(theme.badgeChineseBackground() == 0xFF000006, "theme should resolve Chinese badge background from its role");
        assertTrue(theme.badgeChineseBorder() == 0xFF000007, "theme should resolve Chinese badge border from its role");
        assertTrue(theme.badgeEnglishBackground() == 0xFF000008, "theme should resolve English badge background from its role");
        assertTrue(theme.badgeEnglishBorder() == 0xFF000009, "theme should resolve English badge border from its role");
        assertTrue(theme.badgeText() == 0xFF00000A, "theme should resolve badge text from its role");
    }

    private static void capsLockSuffixWidensBadge() {
        ModeBadgeLayout normal = ModeBadgeLayout.compute(320, 240, 160, 100, 9, MEASURE, true,
                BadgePosition.ABOVE_RIGHT, null);
        ModeBadgeLayout caps = ModeBadgeLayout.compute(320, 240, 160, 100, 9, MEASURE, true, true,
                BadgePosition.ABOVE_RIGHT, null);
        assertTrue(normal.label().equals("中文"), "normal badge label should stay 中文");
        assertTrue(caps.label().equals("中文 A"), "Caps Lock should append an uppercase A to the Chinese badge");
        assertTrue(caps.width() == Math.max(20, MEASURE.applyAsInt("中文 A") + 8),
                "caps-lock badge width should include the extra A");
        assertTrue(caps.width() > normal.width(), "caps-lock badge should be wider than the normal badge");
        assertTrue(caps.x() + caps.width() == 160,
                "ABOVE_RIGHT should align the widened badge's visible right border to the caret's right edge");
        assertTrue(caps.y() + caps.height() <= 100, "widened badge must remain above the text line");
        ModeBadgeLayout english = ModeBadgeLayout.compute(320, 240, 160, 100, 9, MEASURE, false, true,
                BadgePosition.ABOVE_RIGHT, null);
        assertTrue(english.label().equals("英文 A"), "Caps Lock should append an uppercase A to the English badge");
    }

    private static void contrastFormulaAndWarnings() {
        assertTrue(Math.abs(ThemeContrast.contrastRatio(0xFFFFFFFF, 0xFF000000) - 21.0) < 0.01,
                "white on black should have the WCAG maximum 21:1 contrast");
        assertTrue(ThemeContrast.issues(OverlayTheme.DEFAULT).isEmpty(),
                "the original dark palette should not show a low-contrast warning");
        OverlayTheme lowCandidate = OverlayTheme.from(color -> color == OverlayColor.CANDIDATE_TEXT
                ? 0xFF151A22 : color.defaultArgb());
        List<ThemeContrast.Issue> issues = ThemeContrast.issues(lowCandidate);
        assertTrue(issues.size() == 1, "only the ordinary candidate pair should be flagged");
        assertTrue(issues.get(0).label().equals("普通候选"), "the warning should name the ordinary candidate text");
        assertTrue(issues.get(0).ratio() < ThemeContrast.MIN_TEXT_CONTRAST, "1:1 text should be below the 4.5 threshold");

        OverlayTheme lowSelected = OverlayTheme.from(color -> color == OverlayColor.SELECTED_TEXT
                ? 0xFF355B82 : color.defaultArgb());
        List<ThemeContrast.Issue> selectedIssues = ThemeContrast.issues(lowSelected);
        assertTrue(selectedIssues.size() == 1 && selectedIssues.get(0).label().equals("选中候选"),
                "selected text should be checked against the selected background");

        OverlayTheme noBadgeContrast = OverlayTheme.from(color -> color == OverlayColor.BADGE_TEXT
                ? 0xFF284D72 : color.defaultArgb());
        List<ThemeContrast.Issue> badgeIssues = ThemeContrast.issues(noBadgeContrast);
        assertTrue(badgeIssues.size() == 2, "badge text should be checked against both badge backgrounds");
        assertTrue(badgeIssues.stream().anyMatch(issue -> issue.label().equals("中文徽标"))
                        && badgeIssues.stream().anyMatch(issue -> issue.label().equals("英文徽标")),
                "a badge text colour equal to the Chinese background should warn for both badges");
    }

    private static void presetsMatchAndPassContrast() {
        assertTrue(ThemePreset.match(OverlayTheme.DEFAULT).orElse(null) == ThemePreset.DARK_DEFAULT,
                "the original dark theme should be recognised as the 深色默认 preset");
        assertTrue(ThemePreset.values().length == 5, "five built-in presets should be offered");
        for (ThemePreset preset : ThemePreset.values()) {
            assertTrue(ThemeContrast.issues(preset.theme()).isEmpty(),
                    preset.name() + " must pass the contrast checks for all text pairs");
            assertTrue(ThemePreset.match(preset.theme()).orElse(null) == preset,
                    preset.name() + " should match itself");
        }
        for (OverlayColor color : OverlayColor.values()) {
            assertTrue(ThemePreset.DARK_DEFAULT.theme().value(color) == color.defaultArgb(),
                    "the 深色默认 preset must contain every original dark colour");
        }
        OverlayTheme custom = OverlayTheme.from(color -> color == OverlayColor.PANEL_BACKGROUND
                ? 0xFF112233 : color.defaultArgb());
        assertTrue(ThemePreset.match(custom).isEmpty(), "a manually changed colour should be reported as custom");
    }

    private static void fontShadowModesFollowPolicy() {
        assertTrue(FontShadowMode.ON.useShadow(0xFF073642), "ON should always draw the Minecraft shadow");
        assertTrue(FontShadowMode.ON.useShadow(0xFF000000), "ON should even shadow black text");
        assertTrue(!FontShadowMode.OFF.useShadow(0xFFFFFFFF), "OFF should never draw a shadow");
        assertTrue(!FontShadowMode.OFF.useShadow(0xFF073642), "OFF should suppress the shadow for dark text");
        assertTrue(!FontShadowMode.AUTO.useShadow(0xFF073642), "AUTO should drop the shadow for dark daylight text");
        assertTrue(!FontShadowMode.AUTO.useShadow(0xFF1E1E1E), "AUTO should drop the shadow for near-black text");
        assertTrue(!FontShadowMode.AUTO.useShadow(0xFF9A4F00), "AUTO should drop the shadow below the 3:1 text/shadow threshold");
        assertTrue(FontShadowMode.AUTO.useShadow(0xFFE7ECF3), "AUTO should keep the default candidate text shadow");
        assertTrue(FontShadowMode.AUTO.useShadow(0xFFFFD58A), "AUTO should keep the default preedit text shadow");
        assertTrue(FontShadowMode.AUTO.useShadow(0xFFFFFFFF), "AUTO should keep the shadow for white text");
        assertTrue(FontShadowMode.parse(" on ").equals(FontShadowMode.ON), "config parser should trim and ignore case");
        assertTrue(FontShadowMode.parse("bogus").equals(FontShadowMode.AUTO), "invalid shadow values should fall back to AUTO");
        assertTrue(FontShadowMode.parse(null).equals(FontShadowMode.AUTO), "null shadow values should fall back to AUTO");
    }

    private static void presetShadowPolicy() {
        OverlayTheme dark = ThemePreset.DARK_DEFAULT.theme();
        assertTrue(FontShadowMode.AUTO.useShadow(dark.preeditText())
                        && FontShadowMode.AUTO.useShadow(dark.candidateText())
                        && FontShadowMode.AUTO.useShadow(dark.selectedText()),
                "the original dark preset should keep all candidate text shadows in AUTO");

        OverlayTheme aurora = ThemePreset.AURORA.theme();
        assertTrue(FontShadowMode.AUTO.useShadow(aurora.preeditText())
                        && FontShadowMode.AUTO.useShadow(aurora.candidateText())
                        && !FontShadowMode.AUTO.useShadow(aurora.selectedText()),
                "AUTO should only drop the dark selected-text shadow in AURORA");

        OverlayTheme daylight = ThemePreset.DAYLIGHT.theme();
        assertTrue(!FontShadowMode.AUTO.useShadow(daylight.preeditText())
                        && !FontShadowMode.AUTO.useShadow(daylight.candidateText())
                        && !FontShadowMode.AUTO.useShadow(daylight.selectedText()),
                "AUTO should disable all candidate text shadows in the light DAYLIGHT preset");

        OverlayTheme high = ThemePreset.HIGH_CONTRAST.theme();
        assertTrue(FontShadowMode.AUTO.useShadow(high.preeditText())
                        && FontShadowMode.AUTO.useShadow(high.candidateText())
                        && !FontShadowMode.AUTO.useShadow(high.selectedText()),
                "AUTO should keep light high-contrast text shadows but drop the black selected-text shadow");
    }

    private static void attachRetryGateReopensOnFocusGain() {
        AttachRetryGate unfocusedFirst = new AttachRetryGate();
        assertTrue(unfocusedFirst.shouldAttempt(false),
                "the first tick should try to attach even if the window is not focused yet");

        AttachRetryGate gate = new AttachRetryGate();
        assertTrue(gate.shouldAttempt(true), "the first tick should attempt to attach");
        assertTrue(gate.attempted(), "the gate should remember that an attempt happened");
        assertTrue(!gate.shouldAttempt(true), "a failed attempt must not retry every tick while focus is unchanged");
        assertTrue(!gate.shouldAttempt(false), "losing focus alone should not trigger an attach attempt");
        assertTrue(gate.shouldAttempt(true), "regaining window focus should open the gate for one retry");
        assertTrue(!gate.shouldAttempt(true), "the focus retry must not repeat while focus stays unchanged");

        gate.requestManualRetry();
        assertTrue(gate.shouldAttempt(false), "the manual retry request should open the gate immediately");
        assertTrue(!gate.shouldAttempt(false), "manual retry should be consumed by one attempt");
        gate.requestManualRetry();
        assertTrue(gate.shouldAttempt(true), "manual retry should also work while focused");
    }

    private static int measure(String text) {
        int width = 0;
        for (int index = 0; index < text.length(); ) {
            int codePoint = text.codePointAt(index);
            width += codePoint < 0x80 ? 6 : 12;
            index += Character.charCount(codePoint);
        }
        return width;
    }

    private static void assertTrue(boolean condition, String message) {
        checks++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
