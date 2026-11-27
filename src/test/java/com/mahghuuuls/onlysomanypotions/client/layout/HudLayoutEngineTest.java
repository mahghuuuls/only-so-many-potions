package com.mahghuuuls.onlysomanypotions.client.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class HudLayoutEngineTest {
    private static PanelStyle styleWith(
            HudAnchor anchor,
            int offsetX,
            int offsetY,
            float panelScale,
            int iconSize,
            float timerTextScale,
            int entrySpacing,
            HudLayoutOrientation layout,
            HudGrowthDirection growth,
            boolean showTimers) {
        return new PanelStyle(
                true,
                showTimers,
                true,
                anchor,
                offsetX,
                offsetY,
                panelScale,
                iconSize,
                timerTextScale,
                entrySpacing,
                layout,
                growth,
                0.5F,
                "#FFFFFF",
                "#FFFFFF"
        );
    }

    @Test
    void allNineAnchorsPositionPanelAccurately() {
        int viewportW = 640;
        int viewportH = 360;

        assertAnchorEdges(HudAnchor.TOP_LEFT, viewportW, viewportH, 0, null, 0, null);
        assertAnchorEdges(HudAnchor.TOP_CENTER, viewportW, viewportH, null, null, 0, null);
        assertAnchorEdges(HudAnchor.TOP_RIGHT, viewportW, viewportH, null, viewportW, 0, null);
        assertAnchorEdges(HudAnchor.MIDDLE_LEFT, viewportW, viewportH, 0, null, null, null);
        assertAnchorEdges(HudAnchor.CENTER, viewportW, viewportH, null, null, null, null);
        assertAnchorEdges(HudAnchor.MIDDLE_RIGHT, viewportW, viewportH, null, viewportW, null, null);
        assertAnchorEdges(HudAnchor.BOTTOM_LEFT, viewportW, viewportH, 0, null, null, viewportH);
        assertAnchorEdges(HudAnchor.BOTTOM_CENTER, viewportW, viewportH, null, null, null, viewportH);
        assertAnchorEdges(HudAnchor.BOTTOM_RIGHT, viewportW, viewportH, null, viewportW, null, viewportH);

        // Verify centered anchors directly by equal left/right and top/bottom margins (<=1px for odd sizes).
        HudLayoutEngine.HudRect center = computeAnchored(HudAnchor.CENTER, viewportW, viewportH);
        assertCenteredAxis(center.getX(), viewportW - center.getRight(), "CENTER horizontal");
        assertCenteredAxis(center.getY(), viewportH - center.getBottom(), "CENTER vertical");

        HudLayoutEngine.HudRect topCenter = computeAnchored(HudAnchor.TOP_CENTER, viewportW, viewportH);
        assertCenteredAxis(topCenter.getX(), viewportW - topCenter.getRight(), "TOP_CENTER horizontal");
        assertEquals(0, topCenter.getY());

        HudLayoutEngine.HudRect middleLeft = computeAnchored(HudAnchor.MIDDLE_LEFT, viewportW, viewportH);
        assertEquals(0, middleLeft.getX());
        assertCenteredAxis(middleLeft.getY(), viewportH - middleLeft.getBottom(), "MIDDLE_LEFT vertical");

        HudLayoutEngine.HudRect middleRight = computeAnchored(HudAnchor.MIDDLE_RIGHT, viewportW, viewportH);
        assertEquals(viewportW, middleRight.getRight());
        assertCenteredAxis(middleRight.getY(), viewportH - middleRight.getBottom(), "MIDDLE_RIGHT vertical");

        HudLayoutEngine.HudRect bottomCenter = computeAnchored(HudAnchor.BOTTOM_CENTER, viewportW, viewportH);
        assertCenteredAxis(bottomCenter.getX(), viewportW - bottomCenter.getRight(), "BOTTOM_CENTER horizontal");
        assertEquals(viewportH, bottomCenter.getBottom());
    }

    private static void assertCenteredAxis(int leadingMargin, int trailingMargin, String label) {
        assertTrue(
                Math.abs(leadingMargin - trailingMargin) <= 1,
                label + " margins should match within 1px, got " + leadingMargin + " vs " + trailingMargin
        );
    }

    private static HudLayoutEngine.HudRect computeAnchored(HudAnchor anchor, int viewportW, int viewportH) {
        PanelStyle style = styleWith(
                anchor, 0, 0, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );
        HudLayoutEngine.PanelLayout layout = HudLayoutEngine.compute(style, true, false, 0, 2, 24, viewportW, viewportH);
        assertTrue(layout.isVisible());
        return layout.getPanelBounds();
    }

    private static void assertAnchorEdges(
            HudAnchor anchor,
            int viewportW,
            int viewportH,
            Integer expectedLeft,
            Integer expectedRight,
            Integer expectedTop,
            Integer expectedBottom) {
        HudLayoutEngine.HudRect bounds = computeAnchored(anchor, viewportW, viewportH);
        if (expectedLeft != null) {
            assertEquals(expectedLeft.intValue(), bounds.getX(), "Left edge mismatch for " + anchor);
        }
        if (expectedRight != null) {
            assertEquals(expectedRight.intValue(), bounds.getRight(), "Right edge mismatch for " + anchor);
        }
        if (expectedTop != null) {
            assertEquals(expectedTop.intValue(), bounds.getY(), "Top edge mismatch for " + anchor);
        }
        if (expectedBottom != null) {
            assertEquals(expectedBottom.intValue(), bounds.getBottom(), "Bottom edge mismatch for " + anchor);
        }
    }

    @Test
    void offsetsRemainUnscaledAcrossPanelScalesAndSignConventions() {
        int viewportW = 800;
        int viewportH = 450;

        PanelStyle scale1 = styleWith(
                HudAnchor.TOP_LEFT, 25, 30, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );
        PanelStyle scale3 = styleWith(
                HudAnchor.TOP_LEFT, 25, 30, 3.0F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );

        HudLayoutEngine.PanelLayout layout1 = HudLayoutEngine.compute(scale1, false, false, 0, 2, 22, viewportW, viewportH);
        HudLayoutEngine.PanelLayout layout3 = HudLayoutEngine.compute(scale3, false, false, 0, 2, 22, viewportW, viewportH);

        // Positive right/down offsets stay exactly (25, 30) regardless of panelScale.
        assertEquals(25, layout1.getPanelBounds().getX());
        assertEquals(30, layout1.getPanelBounds().getY());
        assertEquals(25, layout3.getPanelBounds().getX());
        assertEquals(30, layout3.getPanelBounds().getY());

        // Panel content scales up significantly when panelScale increases from 1.0 to 3.0.
        assertTrue(layout3.getEntries().get(0).getIconBounds().getWidth() > layout1.getEntries().get(0).getIconBounds().getWidth() * 2);
        assertEquals(3.0F, layout3.getEntries().get(0).getEffectiveTextScale(), 0.0001F);

        // Negative left/up offsets from BOTTOM_RIGHT pin the right/bottom edges by exact unscaled pixels.
        PanelStyle brScale2 = styleWith(
                HudAnchor.BOTTOM_RIGHT, -12, -48, 2.0F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.LEFT, true
        );
        HudLayoutEngine.PanelLayout brLayout = HudLayoutEngine.compute(brScale2, false, false, 0, 2, 22, viewportW, viewportH);
        assertEquals(viewportW - 12, brLayout.getPanelBounds().getRight());
        assertEquals(viewportH - 48, brLayout.getPanelBounds().getBottom());
    }

    @Test
    void horizontalAndVerticalGrowthDirectionsOrderEntriesCorrectly() {
        PanelStyle right = styleWith(
                HudAnchor.TOP_LEFT, 8, 8, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );
        HudLayoutEngine.PanelLayout rightLayout = HudLayoutEngine.compute(right, true, false, 0, 3, 20, 640, 360);
        assertTrue(rightLayout.getEntries().get(0).getCellBounds().getX() < rightLayout.getEntries().get(1).getCellBounds().getX());
        assertTrue(rightLayout.getEntries().get(1).getCellBounds().getX() < rightLayout.getEntries().get(2).getCellBounds().getX());

        PanelStyle left = styleWith(
                HudAnchor.TOP_RIGHT, -8, 8, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.LEFT, true
        );
        HudLayoutEngine.PanelLayout leftLayout = HudLayoutEngine.compute(left, true, false, 0, 3, 20, 640, 360);
        assertTrue(leftLayout.getEntries().get(0).getCellBounds().getX() > leftLayout.getEntries().get(1).getCellBounds().getX());
        assertTrue(leftLayout.getEntries().get(1).getCellBounds().getX() > leftLayout.getEntries().get(2).getCellBounds().getX());

        PanelStyle down = styleWith(
                HudAnchor.TOP_LEFT, 8, 8, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.VERTICAL, HudGrowthDirection.DOWN, true
        );
        HudLayoutEngine.PanelLayout downLayout = HudLayoutEngine.compute(down, true, false, 0, 3, 20, 640, 360);
        assertTrue(downLayout.getEntries().get(0).getCellBounds().getY() < downLayout.getEntries().get(1).getCellBounds().getY());
        assertTrue(downLayout.getEntries().get(1).getCellBounds().getY() < downLayout.getEntries().get(2).getCellBounds().getY());

        PanelStyle up = styleWith(
                HudAnchor.BOTTOM_LEFT, 8, -8, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.VERTICAL, HudGrowthDirection.UP, true
        );
        HudLayoutEngine.PanelLayout upLayout = HudLayoutEngine.compute(up, true, false, 0, 3, 20, 640, 360);
        assertTrue(upLayout.getEntries().get(0).getCellBounds().getY() > upLayout.getEntries().get(1).getCellBounds().getY());
        assertTrue(upLayout.getEntries().get(1).getCellBounds().getY() > upLayout.getEntries().get(2).getCellBounds().getY());
    }

    @Test
    void wrapsLargeAllowancesIntoNonOverlappingRowsAndColumns() {
        PanelStyle horiz16 = styleWith(
                HudAnchor.BOTTOM_LEFT, 8, -48, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );
        HudLayoutEngine.PanelLayout hLayout = HudLayoutEngine.compute(horiz16, true, true, 30, 16, 26, 320, 240);
        assertTrue(hLayout.getRows() > 1, "16 horizontal entries on 320px viewport should wrap into multiple rows");
        assertTrue(hLayout.getPanelBounds().getWidth() <= 320);
        assertNoOverlapAndContained(hLayout);

        PanelStyle vert12 = styleWith(
                HudAnchor.BOTTOM_RIGHT, -8, -48, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.VERTICAL, HudGrowthDirection.UP, true
        );
        HudLayoutEngine.PanelLayout vLayout = HudLayoutEngine.compute(vert12, true, true, 30, 12, 26, 320, 240);
        assertTrue(vLayout.getColumns() > 1, "12 vertical entries on 240px viewport should wrap into multiple columns");
        assertTrue(vLayout.getPanelBounds().getHeight() <= 240);
        assertNoOverlapAndContained(vLayout);
    }

    @Test
    void clampsExtremeOffsetsAndExtremeScalesWithinSmallViewport() {
        PanelStyle farOut = styleWith(
                HudAnchor.BOTTOM_LEFT, 4096, 4096, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );
        HudLayoutEngine.PanelLayout clampedPos = HudLayoutEngine.compute(farOut, true, true, 24, 3, 24, 320, 240);
        assertTrue(clampedPos.getPanelBounds().getX() >= 0);
        assertTrue(clampedPos.getPanelBounds().getY() >= 0);
        assertTrue(clampedPos.getPanelBounds().getRight() <= 320);
        assertTrue(clampedPos.getPanelBounds().getBottom() <= 240);

        PanelStyle farNeg = styleWith(
                HudAnchor.TOP_RIGHT, -4096, -4096, 1.0F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.LEFT, true
        );
        HudLayoutEngine.PanelLayout clampedNeg = HudLayoutEngine.compute(farNeg, true, true, 24, 3, 24, 320, 240);
        assertTrue(clampedNeg.getPanelBounds().getX() >= 0);
        assertTrue(clampedNeg.getPanelBounds().getY() >= 0);
        assertTrue(clampedNeg.getPanelBounds().getRight() <= 320);
        assertTrue(clampedNeg.getPanelBounds().getBottom() <= 240);

        // Unclamped mode preserves raw offsets even off-screen.
        HudLayoutEngine.PanelLayout unclamped = HudLayoutEngine.compute(farOut, false, true, 24, 3, 24, 320, 240);
        assertTrue(unclamped.getPanelBounds().getX() > 320);

        // Extreme scale (panelScale=4.0, iconSize=64, timerTextScale=4.0) exceeding 320x240 stays accessible on screen.
        PanelStyle giant = styleWith(
                HudAnchor.TOP_LEFT, 4096, 4096, 4.0F, 64, 4.0F, 32,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );
        HudLayoutEngine.PanelLayout giantLayout = HudLayoutEngine.compute(giant, true, true, 24, 2, 24, 320, 240);
        HudLayoutEngine.HudRect gb = giantLayout.getPanelBounds();
        assertTrue(gb.getX() <= 0 && gb.getRight() >= 320, "Oversized panel must span visible viewport horizontally");
        assertTrue(gb.getY() <= 0 && gb.getBottom() >= 240, "Oversized panel must span visible viewport vertically");
    }

    @Test
    void handlesZeroEntriesHeaderVisibilityAndDisabledPanel() {
        PanelStyle enabled = PanelStyle.defaultEffectPanel();
        HudLayoutEngine.PanelLayout headerOnly = HudLayoutEngine.compute(enabled, true, true, 22, 0, 0, 480, 270);
        assertTrue(headerOnly.isVisible());
        assertNotNull(headerOnly.getHeaderBounds());
        assertEquals(0, headerOnly.getEntries().size());

        HudLayoutEngine.PanelLayout emptyNoHeader = HudLayoutEngine.compute(enabled, true, false, 0, 0, 0, 480, 270);
        assertFalse(emptyNoHeader.isVisible());
        assertNull(emptyNoHeader.getHeaderBounds());

        PanelStyle disabled = new PanelStyle(
                false, true, true, HudAnchor.BOTTOM_LEFT, 8, -48,
                1.0F, 16, 1.0F, 4, HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT,
                0.5F, "#FFFFFF", "#FFFFFF"
        );
        HudLayoutEngine.PanelLayout disabledLayout = HudLayoutEngine.compute(disabled, true, true, 22, 3, 24, 480, 270);
        assertFalse(disabledLayout.isVisible());
    }

    @Test
    void supportsFullIconSpacingAndTextScaleRanges() {
        PanelStyle minStyle = styleWith(
                HudAnchor.CENTER, 0, 0, 0.5F, 8, 0.5F, 0,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );
        HudLayoutEngine.PanelLayout minLayout = HudLayoutEngine.compute(minStyle, true, false, 0, 2, 20, 640, 360);
        assertTrue(minLayout.isVisible());
        assertEquals(4, minLayout.getEntries().get(0).getIconBounds().getWidth());
        assertEquals(0.25F, minLayout.getEntries().get(0).getEffectiveTextScale(), 0.0001F);

        PanelStyle maxStyle = styleWith(
                HudAnchor.CENTER, 0, 0, 4.0F, 64, 4.0F, 32,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );
        HudLayoutEngine.PanelLayout maxLayout = HudLayoutEngine.compute(maxStyle, true, false, 0, 2, 20, 1920, 1080);
        assertTrue(maxLayout.isVisible());
        assertEquals(256, maxLayout.getEntries().get(0).getIconBounds().getWidth());
        assertEquals(16.0F, maxLayout.getEntries().get(0).getEffectiveTextScale(), 0.0001F);
        int gap = maxLayout.getEntries().get(1).getCellBounds().getX() - maxLayout.getEntries().get(0).getCellBounds().getRight();
        assertEquals(128, gap, "entrySpacing=32 at panelScale=4.0 must produce 128 HUD px gap");
        assertEquals(0, minLayout.getEntries().get(1).getCellBounds().getX() - minLayout.getEntries().get(0).getCellBounds().getRight());
    }

    @Test
    void computesCompactCounterPillWithIconOnRightAndClamping() {
        PanelStyle style = PanelStyle.defaultEffectPanel();
        HudLayoutEngine.CompactPanelLayout layout = HudLayoutEngine.computeCompactCounter(style, true, 18, 640, 360);
        assertTrue(layout.isVisible());
        assertTrue(layout.getIconBounds().getX() > layout.getTextBounds().getRight() - 1,
                "Compact mode must place the potion icon to the right of the counter text");
        assertFalse(layout.getTextBounds().intersects(layout.getIconBounds()));
        assertTrue(layout.getPanelBounds().getX() >= 0 && layout.getPanelBounds().getRight() <= 640);
        assertTrue(layout.getPanelBounds().getY() >= 0 && layout.getPanelBounds().getBottom() <= 360);

        // Extreme offset clamps compact pill inside a 320x240 viewport.
        PanelStyle farOut = styleWith(
                HudAnchor.BOTTOM_RIGHT, 4096, 4096, 1.5F, 16, 1.0F, 4,
                HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT, true
        );
        HudLayoutEngine.CompactPanelLayout clamped = HudLayoutEngine.computeCompactCounter(farOut, true, 18, 320, 240);
        assertTrue(clamped.isVisible());
        assertTrue(clamped.getPanelBounds().getX() >= 0 && clamped.getPanelBounds().getRight() <= 320);
        assertTrue(clamped.getPanelBounds().getY() >= 0 && clamped.getPanelBounds().getBottom() <= 240);

        // Disabled style hides compact pill.
        PanelStyle disabled = new PanelStyle(
                false, true, true, HudAnchor.BOTTOM_LEFT, 8, -48,
                1.0F, 16, 1.0F, 4, HudLayoutOrientation.HORIZONTAL, HudGrowthDirection.RIGHT,
                0.5F, "#FFFFFF", "#FFFFFF"
        );
        assertFalse(HudLayoutEngine.computeCompactCounter(disabled, true, 18, 640, 360).isVisible());

        // EffectDisplayMode resolution rules.
        assertEquals(EffectDisplayMode.COMPACT, EffectDisplayMode.AUTO.resolve(true));
        assertEquals(EffectDisplayMode.FULL, EffectDisplayMode.AUTO.resolve(false));
        assertEquals(EffectDisplayMode.FULL, EffectDisplayMode.FULL.resolve(true));
        assertEquals(EffectDisplayMode.COMPACT, EffectDisplayMode.COMPACT.resolve(false));
    }

    private static void assertNoOverlapAndContained(HudLayoutEngine.PanelLayout layout) {
        HudLayoutEngine.HudRect panel = layout.getPanelBounds();
        List<HudLayoutEngine.EntryLayout> entries = layout.getEntries();
        for (int i = 0; i < entries.size(); i++) {
            HudLayoutEngine.HudRect a = entries.get(i).getCellBounds();
            assertTrue(a.getX() >= panel.getX() && a.getRight() <= panel.getRight(), "Entry X outside panel bounds");
            assertTrue(a.getY() >= panel.getY() && a.getBottom() <= panel.getBottom(), "Entry Y outside panel bounds");
            if (layout.getHeaderBounds() != null) {
                assertFalse(a.intersects(layout.getHeaderBounds()), "Entry overlaps slot counter header");
            }
            for (int j = i + 1; j < entries.size(); j++) {
                HudLayoutEngine.HudRect b = entries.get(j).getCellBounds();
                assertFalse(a.intersects(b), "Entries " + i + " and " + j + " overlap");
            }
        }
    }
}
