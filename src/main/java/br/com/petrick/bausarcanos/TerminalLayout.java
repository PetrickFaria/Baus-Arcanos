package br.com.petrick.bausarcanos;

/** Dimensions in Minecraft GUI pixels, shared by the screen and storage pagination. */
record TerminalLayout(int columns, int rows) {
    static final int SLOT = 18;
    static final int PLAYER_COLUMNS = 9;
    static final int GRID_X = 9;
    static final int GRID_Y = 25;
    static final int TRACK_WIDTH = 12;
    static final int MAX_COLUMNS = 15;
    static final int MAX_ROWS = 3;
    static final TerminalLayout STANDARD = new TerminalLayout(MAX_COLUMNS, MAX_ROWS);

    private static final int WIDTH_PADDING = GRID_X * 2 + 6 + TRACK_WIDTH;
    private static final int HEIGHT_WITHOUT_GRID = GRID_Y + 11 + 3 * SLOT + 11 + 58 + 22;
    private static final int CRAFT_WIDTH = 115;

    TerminalLayout {
        if (columns < PLAYER_COLUMNS || columns > MAX_COLUMNS || rows < 1 || rows > MAX_ROWS) {
            throw new IllegalArgumentException("Invalid Arcane Terminal dimensions");
        }
    }

    static TerminalLayout fit(int width, int height) {
        int columns = Math.clamp((width - WIDTH_PADDING - 4) / SLOT, PLAYER_COLUMNS, MAX_COLUMNS);
        int rows = Math.clamp((height - HEIGHT_WITHOUT_GRID - 4) / SLOT, 1, MAX_ROWS);
        return new TerminalLayout(columns, rows);
    }

    int capacity() { return columns * rows; }
    int width() { return columns * SLOT + WIDTH_PADDING; }
    int height() { return rows * SLOT + HEIGHT_WITHOUT_GRID; }
    int trackHeight() { return rows * SLOT; }
    int trackX() { return GRID_X + columns * SLOT + 6; }
    int gridX(int index) { return GRID_X + index % columns * SLOT; }
    int gridY(int index) { return GRID_Y + index / columns * SLOT; }
    int craftX() { return (width() - CRAFT_WIDTH) / 2 + 1; }
    int craftY() { return GRID_Y + trackHeight() + 11; }
    int resultX() { return craftX() + CRAFT_WIDTH - SLOT; }
    int resultY() { return craftY() + SLOT; }
    int inventoryX() { return (width() - PLAYER_COLUMNS * SLOT) / 2 + 1; }
    int inventoryY() { return craftY() + 3 * SLOT + 11; }
    int hotbarY() { return inventoryY() + 58; }
}
