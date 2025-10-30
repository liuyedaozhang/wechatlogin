package com.Gulaba.DictApp;

import android.app.Activity;
import android.util.Log;

import com.tencent.mm.opensdk.modelmsg.SendAuth;
import com.tencent.mm.opensdk.openapi.IWXAPI;
import com.tencent.mm.opensdk.openapi.WXAPIFactory;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * 微信登录管理器
 * 负责微信登录流程和与Unity的通信
 */
public class WXLoginManager {
    
    private static final String TAG = "WXLoginManager";
    
    // 微信开放平台配置
    public static final String APP_ID = "wx3dfd75ee813b91fa";
    private static final String APP_SECRET = "6b0475345ea936eaae857cca13972a79";
    
    // 微信API接口
    private static final String GET_ACCESS_TOKEN_URL = "https://api.weixin.qq.com/sns/oauth2/access_token";
    private static final String GET_USER_INFO_URL = "https://api.weixin.qq.com/sns/userinfo";
    
    private static WXLoginManager instance;
    private IWXAPI api;
    private OkHttpClient httpClient;
    private Activity currentActivity;
    
    // Unity回调对象名称
    private static final String UNITY_CALLBACK_OBJECT = "GameObject";
    private static final String UNITY_CALLBACK_METHOD_SUCCESS = "OnWXLoginSuccess";
    private static final String UNITY_CALLBACK_METHOD_FAILED = "OnWXLoginFailed";
    private static final String UNITY_CALLBACK_METHOD_CANCEL = "OnWXLoginCancel";
    
    private WXLoginManager() {
        httpClient = new OkHttpClient();
    }
    
    public static WXLoginManager getInstance() {
        if (instance == null) {
            synchronized (WXLoginManager.class) {
                if (instance == null) {
                    instance = new WXLoginManager();
                }
            }
        }
        return instance;
    }
    
    /**
     * 初始化微信SDK
     */
    public void init(Activity activity) {
        this.currentActivity = activity;
        
        // 初始化IWXAPI
        api = WXAPIFactory.createWXAPI(activity, APP_ID, true);
        
        // 注册到微信
        boolean isRegistered = api.registerApp(APP_ID);
        Log.d(TAG, "WeChat SDK register: " + isRegistered);
        
        // 检查微信是否安装
        boolean isWXInstalled = api.isWXAppInstalled();
        Log.d(TAG, "WeChat installed: " + isWXInstalled);
    }
    
    /**
     * 发起微信登录
     */
    public void login() {
        if (api == null) {
            Log.e(TAG, "IWXAPI is null, please init first");
            sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "SDK未初始化");
            return;
        }
        
        if (!api.isWXAppInstalled()) {
            Log.e(TAG, "WeChat is not installed");
            sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "未安装微信");
            return;
        }
        
        // 构建登录请求
        SendAuth.Req req = new SendAuth.Req();
        req.scope = "snsapi_userinfo";
        req.state = "wechat_sdk_demo_test";
        
        // 发送请求
        boolean result = api.sendReq(req);
        Log.d(TAG, "Send auth request: " + result);
        
        if (!result) {
            sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "发起登录请求失败");
        }
    }
    
    /**
     * 授权成功回调
     */
    public void onAuthSuccess(String code) {
        Log.d(TAG, "onAuthSuccess, code: " + code);
        
        // 使用code获取access_token
        getAccessToken(code);
    }
    
    /**
     * 授权取消回调
     */
    public void onAuthCancel() {
        Log.d(TAG, "onAuthCancel");
        sendToUnity(UNITY_CALLBACK_METHOD_CANCEL, "用户取消授权");
    }
    
    /**
     * 授权拒绝回调
     */
    public void onAuthDenied() {
        Log.d(TAG, "onAuthDenied");
        sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "用户拒绝授权");
    }
    
    /**
     * 授权失败回调
     */
    public void onAuthFailed(String errorMsg) {
        Log.d(TAG, "onAuthFailed: " + errorMsg);
        sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "授权失败: " + errorMsg);
    }
    
    /**
     * 获取AccessToken
     */
    private void getAccessToken(String code) {
        String url = GET_ACCESS_TOKEN_URL + "?appid=" + APP_ID 
                + "&secret=" + APP_SECRET 
                + "&code=" + code 
                + "&grant_type=authorization_code";
        
        Request request = new Request.Builder()
                .url(url)
                .build();
        
        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Get access token failed: " + e.getMessage());
                sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "获取AccessToken失败");
            }
            
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String responseBody = response.body().string();
                    Log.d(TAG, "AccessToken response: " + responseBody);
                    
                    try {
                        JSONObject json = new JSONObject(responseBody);
                        
                        if (json.has("errcode")) {
                            // 请求失败
                            String errMsg = json.optString("errmsg", "未知错误");
                            Log.e(TAG, "Get access token error: " + errMsg);
                            sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "获取AccessToken失败: " + errMsg);
                        } else {
                            // 请求成功
                            String accessToken = json.getString("access_token");
                            String openid = json.getString("openid");
                            
                            Log.d(TAG, "AccessToken: " + accessToken + ", OpenID: " + openid);
                            
                            // 获取用户信息
                            getUserInfo(accessToken, openid);
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "Parse access token response failed: " + e.getMessage());
                        sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "解析AccessToken失败");
                    }
                } else {
                    Log.e(TAG, "Get access token failed, code: " + response.code());
                    sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "获取AccessToken失败");
                }
            }
        });
    }
    
    /**
     * 获取用户信息
     */
    private void getUserInfo(String accessToken, String openid) {
        String url = GET_USER_INFO_URL + "?access_token=" + accessToken 
                + "&openid=" + openid;
        
        Request request = new Request.Builder()
                .url(url)
                .build();
        
        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Get user info failed: " + e.getMessage());
                sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "获取用户信息失败");
            }
            
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String responseBody = response.body().string();
                    Log.d(TAG, "UserInfo response: " + responseBody);
                    
                    try {
                        JSONObject json = new JSONObject(responseBody);
                        
                        if (json.has("errcode")) {
                            // 请求失败
                            String errMsg = json.optString("errmsg", "未知错误");
                            Log.e(TAG, "Get user info error: " + errMsg);
                            sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "获取用户信息失败: " + errMsg);
                        } else {
                            // 请求成功，将用户信息返回给Unity
                            String nickname = json.optString("nickname", "");
                            String headimgurl = json.optString("headimgurl", "");
                            String openid = json.optString("openid", "");
                            
                            Log.d(TAG, "User info - nickname: " + nickname + ", headimgurl: " + headimgurl);
                            
                            // 构建返回数据
                            JSONObject userInfo = new JSONObject();
                            userInfo.put("nickname", nickname);
                            userInfo.put("headimgurl", headimgurl);
                            userInfo.put("openid", openid);
                            
                            // 发送给Unity
                            sendToUnity(UNITY_CALLBACK_METHOD_SUCCESS, userInfo.toString());
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "Parse user info response failed: " + e.getMessage());
                        sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "解析用户信息失败");
                    }
                } else {
                    Log.e(TAG, "Get user info failed, code: " + response.code());
                    sendToUnity(UNITY_CALLBACK_METHOD_FAILED, "获取用户信息失败");
                }
            }
        });
    }
    
    /**
     * 发送消息到Unity
     */
    private void sendToUnity(final String methodName, final String message) {
        if (currentActivity != null) {
            currentActivity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        // Unity会自动提供UnitySendMessage方法
                        Class<?> unityPlayerClass = Class.forName("com.unity3d.player.UnityPlayer");
                        java.lang.reflect.Method method = unityPlayerClass.getMethod(
                                "UnitySendMessage", 
                                String.class, 
                                String.class, 
                                String.class
                        );
                        method.invoke(null, UNITY_CALLBACK_OBJECT, methodName, message);
                        Log.d(TAG, "Send to Unity: " + methodName + " -> " + message);
                    } catch (Exception e) {
                        Log.e(TAG, "Send to Unity failed: " + e.getMessage());
                    }
                }
            });
        }
    }
    
    /**
     * 检查微信是否安装
     */
    public boolean isWXAppInstalled() {
        return api != null && api.isWXAppInstalled();
    }
}
