package android.support.v4.media;
 class MediaBrowserCompat$MediaBrowserImplBase implements android.support.v4.media.MediaBrowserCompat$MediaBrowserImpl, android.support.v4.media.MediaBrowserCompat$MediaBrowserServiceCallbackImpl {
    static final int CONNECT_STATE_CONNECTED = 3;
    static final int CONNECT_STATE_CONNECTING = 2;
    static final int CONNECT_STATE_DISCONNECTED = 1;
    static final int CONNECT_STATE_DISCONNECTING = 0;
    static final int CONNECT_STATE_SUSPENDED = 4;
    final android.support.v4.media.MediaBrowserCompat$ConnectionCallback mCallback;
    android.os.Messenger mCallbacksMessenger;
    final android.content.Context mContext;
    private android.os.Bundle mExtras;
    final android.support.v4.media.MediaBrowserCompat$CallbackHandler mHandler;
    private android.support.v4.media.session.MediaSessionCompat$Token mMediaSessionToken;
    private android.os.Bundle mNotifyChildrenChangedOptions;
    final android.os.Bundle mRootHints;
    private String mRootId;
    android.support.v4.media.MediaBrowserCompat$ServiceBinderWrapper mServiceBinderWrapper;
    final android.content.ComponentName mServiceComponent;
    android.support.v4.media.MediaBrowserCompat$MediaBrowserImplBase$MediaServiceConnection mServiceConnection;
    int mState;
    private final androidx.collection.ArrayMap mSubscriptions;
}
