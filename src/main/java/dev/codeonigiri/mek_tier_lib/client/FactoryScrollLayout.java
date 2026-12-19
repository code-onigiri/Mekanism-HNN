package dev.codeonigiri.mek_tier_lib.client;


public final class FactoryScrollLayout {

    public static final int PROCESS_STEP = 19;
    public static final int PROCESS_SLOT_WIDTH = 17;
    public static final int RIGHT_MARGIN = 16;
    public static final int DEFAULT_GUI_WIDTH = 176;
    public static final int DEFAULT_FIRST_PROCESS_X = 26;
    public static final int INVENTORY_Y_OFFSET = 12;

    private FactoryScrollLayout() {
    }


    /** Returns the maximum number of whole process columns that fit before the GUI's right edge. */
    public static int columnsThatFit(
          int guiWidth, int firstColumnX, int columnStep, int columnWidth, int rightMargin) {
        return Math.max(1, (guiWidth - rightMargin - firstColumnX - columnWidth) / columnStep + 1);
    }

    /** Uses the available width first, then limits the result to the factory's actual process count. */
    public static int visibleProcesses(
          int processCount, int guiWidth, int firstColumnX, int columnStep, int columnWidth, int rightMargin) {
        return Math.min(processCount,
              columnsThatFit(guiWidth, firstColumnX, columnStep, columnWidth, rightMargin));
    }
}
