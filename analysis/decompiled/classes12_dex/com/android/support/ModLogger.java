package com.android.support;
public final class ModLogger {
    private static final long AUTOSAVE_INTERVAL_MS = 10000;
    public static final boolean ENABLED = False;
    private static final Object LOCK = None;
    private static final String TAG = "ModLogger";
    private static android.content.Context sAppContext;
    private static final StringBuilder sBuffer;
    private static volatile boolean sDirty;
    private static String sDocumentsDir;
    private static String sFilePath;
    private static volatile boolean sInitialized;
    private static android.net.Uri sMediaStoreUri;
    private static String sProcessName;
    private static long sStartTime;
}
