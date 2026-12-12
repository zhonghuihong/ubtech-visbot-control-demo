package com.huihongcloud.visbot;

import android.content.Context;
import android.content.Intent;

public class NavigationUtil {
    public static void sendMoveBroadcast(Context context, Float speed, Float distance) {
        Intent intent = new Intent("f");
        intent.setPackage("com.ubtrobot.systemservice");
        intent.putExtra("ldistance", distance.toString());
        intent.putExtra("lspeed", speed.toString());
        context.sendBroadcast(intent);
    }

    public static void sendRotateBroadcast(Context context, Float turnVal) {
        Intent intent = new Intent("d");
        intent.setPackage("com.ubtrobot.systemservice");
        intent.putExtra("turnVal", turnVal.toString());
        context.sendBroadcast(intent);
    }

    public static void sendRotateBroadcastInSpeed(Context context, Float rspeed) {
        Intent intent = new Intent("a");
        intent.setPackage("com.ubtrobot.systemservice");
        intent.putExtra("rspeed", rspeed.toString());
        context.sendBroadcast(intent);
    }

    public static void sendHeadAngleBroadcast(Context context, Float angle) {
        Intent intent = new Intent("u");
        intent.setPackage("com.ubtrobot.systemservice");
        intent.putExtra("angleVal", angle.toString());
        context.sendBroadcast(intent);
    }
}
