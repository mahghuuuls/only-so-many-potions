package com.mahghuuuls.onlysomanypotions.client.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java HUD geometry engine computing anchored, scaled, wrapped, and clamped panel layouts.
 */
public final class HudLayoutEngine {
    public static final int UNSCALED_FONT_HEIGHT = 9;

    public static final class HudRect {
        private final int x;
        private final int y;
        private final int width;
        private final int height;

        public HudRect(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = Math.max(0, width);
            this.height = Math.max(0, height);
        }

        public int getX() {
            return x;
        }

        public int getY() {
            return y;
        }

        public int getWidth() {
            return width;
        }

        public int getHeight() {
            return height;
        }

        public int getRight() {
            return x + width;
        }

        public int getBottom() {
            return y + height;
        }

        public boolean intersects(HudRect other) {
            return width > 0
                    && height > 0
                    && other.width > 0
                    && other.height > 0
                    && x < other.getRight()
                    && getRight() > other.x
                    && y < other.getBottom()
                    && getBottom() > other.y;
        }
    }

    public static final class EntryLayout {
        private final int index;
        private final HudRect cellBounds;
        private final HudRect iconBounds;
        private final HudRect textBounds;
        private final float effectiveTextScale;

        public EntryLayout(
                int index,
                HudRect cellBounds,
                HudRect iconBounds,
                HudRect textBounds,
                float effectiveTextScale) {
            this.index = index;
            this.cellBounds = cellBounds;
            this.iconBounds = iconBounds;
            this.textBounds = textBounds;
            this.effectiveTextScale = effectiveTextScale;
        }

        public int getIndex() {
            return index;
        }

        public HudRect getCellBounds() {
            return cellBounds;
        }

        public HudRect getIconBounds() {
            return iconBounds;
        }

        public HudRect getTextBounds() {
            return textBounds;
        }

        public float getEffectiveTextScale() {
            return effectiveTextScale;
        }
    }

    public static final class PanelLayout {
        private final boolean visible;
        private final HudRect panelBounds;
        private final HudRect headerBounds;
        private final float headerTextScale;
        private final List<EntryLayout> entries;
        private final int rows;
        private final int columns;

        public PanelLayout(
                boolean visible,
                HudRect panelBounds,
                HudRect headerBounds,
                float headerTextScale,
                List<EntryLayout> entries,
                int rows,
                int columns) {
            this.visible = visible;
            this.panelBounds = panelBounds;
            this.headerBounds = headerBounds;
            this.headerTextScale = headerTextScale;
            this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
            this.rows = rows;
            this.columns = columns;
        }

        public static PanelLayout hidden() {
            return new PanelLayout(
                    false,
                    new HudRect(0, 0, 0, 0),
                    null,
                    1.0F,
                    Collections.<EntryLayout>emptyList(),
                    0,
                    0
            );
        }

        public boolean isVisible() {
            return visible;
        }

        public HudRect getPanelBounds() {
            return panelBounds;
        }

        public HudRect getHeaderBounds() {
            return headerBounds;
        }

        public float getHeaderTextScale() {
            return headerTextScale;
        }

        public List<EntryLayout> getEntries() {
            return entries;
        }

        public int getRows() {
            return rows;
        }

        public int getColumns() {
            return columns;
        }
    }

    public static final class CompactPanelLayout {
        private final boolean visible;
        private final HudRect panelBounds;
        private final HudRect textBounds;
        private final HudRect iconBounds;
        private final float textScale;

        public CompactPanelLayout(
                boolean visible,
                HudRect panelBounds,
                HudRect textBounds,
                HudRect iconBounds,
                float textScale) {
            this.visible = visible;
            this.panelBounds = panelBounds;
            this.textBounds = textBounds;
            this.iconBounds = iconBounds;
            this.textScale = textScale;
        }

        public static CompactPanelLayout hidden() {
            HudRect empty = new HudRect(0, 0, 0, 0);
            return new CompactPanelLayout(false, empty, empty, empty, 1.0F);
        }

        public boolean isVisible() {
            return visible;
        }

        public HudRect getPanelBounds() {
            return panelBounds;
        }

        public HudRect getTextBounds() {
            return textBounds;
        }

        public HudRect getIconBounds() {
            return iconBounds;
        }

        public float getTextScale() {
            return textScale;
        }
    }

    private HudLayoutEngine() {
    }

    /**
     * Computes a compact pill layout showing counter text on the left and a potion icon on the right.
     */
    public static CompactPanelLayout computeCompactCounter(
            PanelStyle style,
            boolean keepPanelsOnScreen,
            int counterUnscaledWidth,
            int viewportWidth,
            int viewportHeight) {
        if (style == null || !style.isEnabled() || counterUnscaledWidth <= 0) {
            return CompactPanelLayout.hidden();
        }
        int safeViewportW = Math.max(1, viewportWidth);
        int safeViewportH = Math.max(1, viewportHeight);

        float panelScale = style.getPanelScale();
        float effectiveTextScale = panelScale * style.getTimerTextScale();

        int scaledIcon = Math.max(4, Math.round(style.getIconSize() * panelScale));
        int scaledGap = Math.max(0, Math.round(style.getEntrySpacing() * panelScale));
        int pad = Math.max(2, Math.round(3.0F * panelScale));

        int textWidth = (int) Math.ceil(Math.max(1, counterUnscaledWidth) * effectiveTextScale);
        int textHeight = Math.max(5, (int) Math.ceil(UNSCALED_FONT_HEIGHT * effectiveTextScale));

        int innerWidth = textWidth + scaledGap + scaledIcon;
        int innerHeight = Math.max(scaledIcon, textHeight);
        int panelWidth = innerWidth + pad * 2;
        int panelHeight = innerHeight + pad * 2;

        HudAnchor anchor = style.getAnchor();
        int anchorX = (int) Math.round(anchor.getHorizontalFactor() * (safeViewportW - panelWidth));
        int anchorY = (int) Math.round(anchor.getVerticalFactor() * (safeViewportH - panelHeight));

        int panelX = anchorX + style.getOffsetX();
        int panelY = anchorY + style.getOffsetY();

        if (keepPanelsOnScreen) {
            panelX = clampCoordinate(panelX, panelWidth, safeViewportW);
            panelY = clampCoordinate(panelY, panelHeight, safeViewportH);
        }

        HudRect panelBounds = new HudRect(panelX, panelY, panelWidth, panelHeight);
        int textX = panelX + pad;
        int textY = panelY + pad + (innerHeight - textHeight) / 2;
        int iconX = textX + textWidth + scaledGap;
        int iconY = panelY + pad + (innerHeight - scaledIcon) / 2;

        return new CompactPanelLayout(
                true,
                panelBounds,
                new HudRect(textX, textY, textWidth, textHeight),
                new HudRect(iconX, iconY, scaledIcon, scaledIcon),
                effectiveTextScale
        );
    }

    /**
     * Computes panel bounds, optional header bounds, and per-entry icon/text rectangles.
     */
    public static PanelLayout compute(
            PanelStyle style,
            boolean keepPanelsOnScreen,
            boolean showHeader,
            int headerUnscaledWidth,
            int entryCount,
            int maxTimerUnscaledWidth,
            int viewportWidth,
            int viewportHeight) {
        if (style == null || !style.isEnabled()) {
            return PanelLayout.hidden();
        }
        int safeEntryCount = Math.max(0, entryCount);
        if (safeEntryCount == 0 && !showHeader) {
            return PanelLayout.hidden();
        }

        int safeViewportW = Math.max(1, viewportWidth);
        int safeViewportH = Math.max(1, viewportHeight);

        float panelScale = style.getPanelScale();
        float effectiveTextScale = panelScale * style.getTimerTextScale();
        float headerTextScale = panelScale;

        int scaledIcon = Math.max(4, Math.round(style.getIconSize() * panelScale));
        int scaledSpacing = Math.max(0, Math.round(style.getEntrySpacing() * panelScale));
        int pad = Math.max(2, Math.round(3.0F * panelScale));

        boolean drawTimers = style.isShowTimers();
        int scaledTextWidth = drawTimers
                ? (int) Math.ceil(Math.max(0, maxTimerUnscaledWidth) * effectiveTextScale)
                : 0;
        int scaledTextHeight = drawTimers
                ? Math.max(5, (int) Math.ceil(UNSCALED_FONT_HEIGHT * effectiveTextScale))
                : 0;
        int iconTextGap = drawTimers ? Math.max(1, Math.round(2.0F * panelScale)) : 0;

        int cellWidth = Math.max(scaledIcon, scaledTextWidth);
        int cellHeight = scaledIcon + (drawTimers ? iconTextGap + scaledTextHeight : 0);

        int headerWidth = showHeader
                ? (int) Math.ceil(Math.max(1, headerUnscaledWidth) * headerTextScale)
                : 0;
        int headerHeight = showHeader
                ? Math.max(6, (int) Math.ceil(UNSCALED_FONT_HEIGHT * headerTextScale))
                : 0;
        int headerGap = (showHeader && safeEntryCount > 0)
                ? Math.max(2, Math.round(2.0F * panelScale))
                : 0;

        int rows;
        int columns;
        if (safeEntryCount == 0) {
            rows = 0;
            columns = 0;
        } else if (style.getLayout() == HudLayoutOrientation.HORIZONTAL) {
            int maxPanelWidth = Math.max(cellWidth + pad * 2, safeViewportW - 8);
            int availInnerW = Math.max(cellWidth, maxPanelWidth - pad * 2);
            int stepX = Math.max(1, cellWidth + scaledSpacing);
            int maxCols = Math.max(1, (availInnerW + scaledSpacing) / stepX);
            columns = Math.min(safeEntryCount, maxCols);
            rows = (safeEntryCount + columns - 1) / columns;
        } else {
            int headerReserve = showHeader ? (headerHeight + headerGap) : 0;
            int maxPanelHeight = Math.max(cellHeight + pad * 2 + headerReserve, safeViewportH - 8);
            int availInnerH = Math.max(cellHeight, maxPanelHeight - pad * 2 - headerReserve);
            int stepY = Math.max(1, cellHeight + scaledSpacing);
            int maxRows = Math.max(1, (availInnerH + scaledSpacing) / stepY);
            rows = Math.min(safeEntryCount, maxRows);
            columns = (safeEntryCount + rows - 1) / rows;
        }

        int gridWidth = columns == 0 ? 0 : (columns * cellWidth + (columns - 1) * scaledSpacing);
        int gridHeight = rows == 0 ? 0 : (rows * cellHeight + (rows - 1) * scaledSpacing);

        int innerWidth = Math.max(headerWidth, gridWidth);
        int innerHeight = (showHeader ? headerHeight : 0) + headerGap + gridHeight;

        int panelWidth = innerWidth + pad * 2;
        int panelHeight = innerHeight + pad * 2;

        HudAnchor anchor = style.getAnchor();
        int anchorX = (int) Math.round(anchor.getHorizontalFactor() * (safeViewportW - panelWidth));
        int anchorY = (int) Math.round(anchor.getVerticalFactor() * (safeViewportH - panelHeight));

        // Screen-anchor offsets are strictly unscaled HUD pixels.
        int panelX = anchorX + style.getOffsetX();
        int panelY = anchorY + style.getOffsetY();

        if (keepPanelsOnScreen) {
            panelX = clampCoordinate(panelX, panelWidth, safeViewportW);
            panelY = clampCoordinate(panelY, panelHeight, safeViewportH);
        }

        HudRect panelBounds = new HudRect(panelX, panelY, panelWidth, panelHeight);
        HudRect headerBounds = null;
        if (showHeader) {
            int headerOffsetX = alignedInnerOffset(innerWidth, headerWidth, anchor.getHorizontalFactor());
            headerBounds = new HudRect(panelX + pad + headerOffsetX, panelY + pad, headerWidth, headerHeight);
        }

        List<EntryLayout> entries = new ArrayList<>(safeEntryCount);
        if (safeEntryCount > 0) {
            int gridOffsetX = alignedInnerOffset(innerWidth, gridWidth, anchor.getHorizontalFactor());
            int gridOriginX = panelX + pad + gridOffsetX;
            int gridOriginY = panelY + pad + (showHeader ? headerHeight + headerGap : 0);
            HudGrowthDirection growth = style.getGrowthDirection();
            boolean rightToLeftWrap = anchor.getHorizontalFactor() >= 1.0D;

            for (int i = 0; i < safeEntryCount; i++) {
                int col;
                int row;
                if (style.getLayout() == HudLayoutOrientation.HORIZONTAL) {
                    row = i / columns;
                    int posInRow = i % columns;
                    col = (growth == HudGrowthDirection.LEFT) ? (columns - 1 - posInRow) : posInRow;
                } else {
                    int wrapCol = i / rows;
                    int posInCol = i % rows;
                    col = rightToLeftWrap ? (columns - 1 - wrapCol) : wrapCol;
                    row = (growth == HudGrowthDirection.UP) ? (rows - 1 - posInCol) : posInCol;
                }

                int cellX = gridOriginX + col * (cellWidth + scaledSpacing);
                int cellY = gridOriginY + row * (cellHeight + scaledSpacing);
                HudRect cellBounds = new HudRect(cellX, cellY, cellWidth, cellHeight);
                HudRect iconBounds = new HudRect(
                        cellX + (cellWidth - scaledIcon) / 2,
                        cellY,
                        scaledIcon,
                        scaledIcon
                );
                HudRect textBounds = drawTimers
                        ? new HudRect(cellX, cellY + scaledIcon + iconTextGap, cellWidth, scaledTextHeight)
                        : new HudRect(cellX, cellY + scaledIcon, cellWidth, 0);
                entries.add(new EntryLayout(i, cellBounds, iconBounds, textBounds, effectiveTextScale));
            }
        }

        return new PanelLayout(true, panelBounds, headerBounds, headerTextScale, entries, rows, columns);
    }

    private static int alignedInnerOffset(int innerWidth, int contentWidth, double horizontalFactor) {
        int slack = Math.max(0, innerWidth - contentWidth);
        if (horizontalFactor >= 1.0D) {
            return slack;
        }
        if (horizontalFactor >= 0.5D) {
            return slack / 2;
        }
        return 0;
    }

    private static int clampCoordinate(int pos, int size, int viewport) {
        if (size <= viewport) {
            return Math.max(0, Math.min(viewport - size, pos));
        }
        // Oversized panel: keep the viewport fully occupied by an accessible portion of the panel.
        return Math.max(viewport - size, Math.min(0, pos));
    }
}
