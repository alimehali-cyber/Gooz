package com.unity3d.player;
public class PermissionRequest {
    public static final int DENIED = 2;
    public static final int DENIED_DONT_ASK_AGAIN = 3;
    public static final int GRANTED = 1;
    public com.unity3d.player.IPermissionRequestCallbacks mCallbacks;
    public String[] mPermissionNames;
}
