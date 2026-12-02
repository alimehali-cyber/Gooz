package androidx.compose.ui.layout;
public final class LayoutNodeSubcompositionsState implements androidx.compose.runtime.ComposeNodeLifecycleCallback {
    public static final int $stable = 8;
    private final String NoIntrinsicsMessage;
    private androidx.compose.runtime.CompositionContext compositionContext;
    private int currentIndex;
    private int currentPostLookaheadIndex;
    private final java.util.HashMap nodeToNodeState;
    private final androidx.compose.runtime.collection.MutableVector postLookaheadComposedSlotIds;
    private final androidx.compose.ui.layout.LayoutNodeSubcompositionsState$PostLookaheadMeasureScopeImpl postLookaheadMeasureScope;
    private final java.util.Map postLookaheadPrecomposeSlotHandleMap;
    private final java.util.HashMap precomposeMap;
    private int precomposedCount;
    private int reusableCount;
    private final androidx.compose.ui.layout.SubcomposeSlotReusePolicy$SlotIdsSet reusableSlotIdsSet;
    private final androidx.compose.ui.node.LayoutNode root;
    private final androidx.compose.ui.layout.LayoutNodeSubcompositionsState$Scope scope;
    private final java.util.HashMap slotIdToNode;
    private androidx.compose.ui.layout.SubcomposeSlotReusePolicy slotReusePolicy;
}
