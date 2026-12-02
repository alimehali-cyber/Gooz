package androidx.appcompat.view;
public class SupportMenuInflater extends android.view.MenuInflater {
    static final Class[] ACTION_PROVIDER_CONSTRUCTOR_SIGNATURE = None;
    static final Class[] ACTION_VIEW_CONSTRUCTOR_SIGNATURE = None;
    static final String LOG_TAG = "SupportMenuInflater";
    static final int NO_ID = 0;
    private static final String XML_GROUP = "group";
    private static final String XML_ITEM = "item";
    private static final String XML_MENU = "menu";
    final Object[] mActionProviderConstructorArguments;
    final Object[] mActionViewConstructorArguments;
    android.content.Context mContext;
    private Object mRealOwner;
}
