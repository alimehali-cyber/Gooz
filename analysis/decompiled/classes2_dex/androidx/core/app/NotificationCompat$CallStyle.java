package androidx.core.app;
public class NotificationCompat$CallStyle extends androidx.core.app.NotificationCompat$Style {
    public static final int CALL_TYPE_INCOMING = 1;
    public static final int CALL_TYPE_ONGOING = 2;
    public static final int CALL_TYPE_SCREENING = 3;
    public static final int CALL_TYPE_UNKNOWN = 0;
    private static final String KEY_ACTION_PRIORITY = "key_action_priority";
    private static final String TEMPLATE_CLASS_NAME = "androidx.core.app.NotificationCompat$CallStyle";
    private Integer mAnswerButtonColor;
    private android.app.PendingIntent mAnswerIntent;
    private int mCallType;
    private Integer mDeclineButtonColor;
    private android.app.PendingIntent mDeclineIntent;
    private android.app.PendingIntent mHangUpIntent;
    private boolean mIsVideo;
    private androidx.core.app.Person mPerson;
    private androidx.core.graphics.drawable.IconCompat mVerificationIcon;
    private CharSequence mVerificationText;
}
