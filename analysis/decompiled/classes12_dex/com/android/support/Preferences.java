package com.android.support;
public class Preferences {
    private static final boolean DEFAULT_BOOLEAN_VALUE = False;
    private static final double DEFAULT_DOUBLE_VALUE = 0;
    private static final float DEFAULT_FLOAT_VALUE = 0;
    private static final int DEFAULT_INT_VALUE = 0;
    private static final long DEFAULT_LONG_VALUE = 0;
    private static final String DEFAULT_STRING_VALUE = "";
    private static final String LENGTH = "_length";
    public static android.content.Context context;
    public static boolean isExpanded;
    public static boolean loadPref;
    private static com.android.support.Preferences prefsInstance;
    private static android.content.SharedPreferences sharedPreferences;
}
