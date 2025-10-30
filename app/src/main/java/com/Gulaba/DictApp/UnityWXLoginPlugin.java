package com.Gulaba.DictApp;

import android.app.Activity;
import android.util.Log;

/**
 * Unity插件类
 * 提供给Unity调用的接口
 */
public class UnityWXLoginPlugin {
    
    private static final String TAG = "UnityWXLoginPlugin";
    
    /**
     * 初始化微信SDK
     * Unity会自动传入当前Activity
     */
    public static void Init(Activity activity) {
        Log.d(TAG, "Init WeChat SDK");
        WXLoginManager.getInstance().init(activity);
    }
    
    /**
     * 发起微信登录
     */
    public static void Login() {
        Log.d(TAG, "Start WeChat Login");
        WXLoginManager.getInstance().login();
    }
    
    /**
     * 检查微信是否安装
     */
    public static boolean IsWXAppInstalled() {
        boolean installed = WXLoginManager.getInstance().isWXAppInstalled();
        Log.d(TAG, "Is WeChat installed: " + installed);
        return installed;
    }
}
