package androidx.compose.ui.node;
public final class LayoutNodeLayoutDelegate$MeasurePassDelegate extends androidx.compose.ui.layout.Placeable implements androidx.compose.ui.layout.Measurable, androidx.compose.ui.node.AlignmentLinesOwner {
    private final androidx.compose.runtime.collection.MutableVector _childDelegates;
    private final androidx.compose.ui.node.AlignmentLines alignmentLines;
    private boolean childDelegatesDirty;
    private boolean duringAlignmentLinesQuery;
    private boolean isPlaced;
    private boolean isPlacedByParent;
    private kotlin.jvm.functions.Function1 lastLayerBlock;
    private long lastPosition;
    private float lastZIndex;
    private boolean layingOutChildren;
    private final kotlin.jvm.functions.Function0 layoutChildrenBlock;
    private androidx.compose.ui.node.LayoutNode$UsageByParent measuredByParent;
    private boolean measuredOnce;
    private boolean onNodePlacedCalled;
    private Object parentData;
    private boolean parentDataDirty;
    private int placeOrder;
    private final kotlin.jvm.functions.Function0 placeOuterCoordinatorBlock;
    private kotlin.jvm.functions.Function1 placeOuterCoordinatorLayerBlock;
    private long placeOuterCoordinatorPosition;
    private float placeOuterCoordinatorZIndex;
    private boolean placedOnce;
    private int previousPlaceOrder;
    private boolean relayoutWithoutParentInProgress;
    final synthetic androidx.compose.ui.node.LayoutNodeLayoutDelegate this$0;
    private float zIndex;
}
