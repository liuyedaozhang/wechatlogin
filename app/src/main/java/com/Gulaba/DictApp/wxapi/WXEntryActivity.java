package com.Gulaba.DictApp.wxapi;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import com.tencent.mm.opensdk.modelbase.BaseReq;
import com.tencent.mm.opensdk.modelbase.BaseResp;
import com.tencent.mm.opensdk.modelmsg.SendAuth;
import com.tencent.mm.opensdk.openapi.IWXAPI;
import com.tencent.mm.opensdk.openapi.IWXAPIEventHandler;
import com.tencent.mm.opensdk.openapi.WXAPIFactory;

/**
 * 微信登录回调Activity
 * 必须放在包名.wxapi目录下，命名必须为WXEntryActivity
 */
public class WXEntryActivity extends Activity implements IWXAPIEventHandler {
    
    private static final String TAG = "WXEntryActivity";
    private IWXAPI api;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // 初始化IWXAPI
        api = WXAPIFactory.createWXAPI(this, com.Gulaba.DictApp.WXLoginManager.APP_ID, false);
        
        try {
            Intent intent = getIntent();
            api.handleIntent(intent, this);
        } catch (Exception e) {
            Log.e(TAG, "handleIntent error: " + e.getMessage());
        }
    }
    
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        api.handleIntent(intent, this);
    }
    
    @Override
    public void onReq(BaseReq req) {
        Log.d(TAG, "onReq: " + req.getType());
    }
    
    @Override
    public void onResp(BaseResp resp) {
        Log.d(TAG, "onResp: errCode=" + resp.errCode);
        
        switch (resp.errCode) {
            case BaseResp.ErrCode.ERR_OK:
                // 用户同意授权
                if (resp instanceof SendAuth.Resp) {
                    SendAuth.Resp authResp = (SendAuth.Resp) resp;
                    String code = authResp.code;
                    Log.d(TAG, "Authorization success, code: " + code);
                    
                    // 通知Unity登录成功并传递code
                    com.Gulaba.DictApp.WXLoginManager.getInstance().onAuthSuccess(code);
                }
                break;
                
            case BaseResp.ErrCode.ERR_USER_CANCEL:
                // 用户取消授权
                Log.d(TAG, "User cancelled authorization");
                com.Gulaba.DictApp.WXLoginManager.getInstance().onAuthCancel();
                break;
                
            case BaseResp.ErrCode.ERR_AUTH_DENIED:
                // 用户拒绝授权
                Log.d(TAG, "User denied authorization");
                com.Gulaba.DictApp.WXLoginManager.getInstance().onAuthDenied();
                break;
                
            default:
                // 其他错误
                Log.e(TAG, "Authorization failed: " + resp.errStr);
                com.Gulaba.DictApp.WXLoginManager.getInstance().onAuthFailed(resp.errStr);
                break;
        }
        
        finish();
    }
}
