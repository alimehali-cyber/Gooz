package androidx.compose.runtime;
public final class SlotWriter {
    public static final int $stable;
    public static final androidx.compose.runtime.SlotWriter$Companion Companion;
    private java.util.ArrayList anchors;
    private boolean closed;
    private int currentGroup;
    private int currentGroupEnd;
    private int currentSlot;
    private int currentSlotEnd;
    private final androidx.compose.runtime.IntStack endStack;
    private int groupGapLen;
    private int groupGapStart;
    private int[] groups;
    private int insertCount;
    private int nodeCount;
    private final androidx.compose.runtime.IntStack nodeCountStack;
    private int parent;
    private androidx.compose.runtime.PrioritySet pendingRecalculateMarks;
    private Object[] slots;
    private int slotsGapLen;
    private int slotsGapOwner;
    private int slotsGapStart;
    private java.util.HashMap sourceInformationMap;
    private final androidx.compose.runtime.IntStack startStack;
    private final androidx.compose.runtime.SlotTable table;
}
