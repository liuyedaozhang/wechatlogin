using System;
using System.Collections;
using System.Collections.Generic;
using System.Text;
using UnityEngine;
using UnityEngine.UI;
using UnityEngine.Networking;

/// <summary>
/// 微信登录系统
/// 实现微信登录、获取用户信息、显示头像和昵称
/// </summary>
public class WXLoginSystem : MonoBehaviour
{
    [Header("UI组件")]
    public Image wxicon; //微信头像
    public Text wxname; //微信名字
    public Button wxloginbtn; //微信登录按钮
    public Button wxquitbtn; //微信登录按钮
    
    [Header("配置")]
    private const string PREF_NICKNAME = "WX_Nickname";
    private const string PREF_AVATAR_URL = "WX_AvatarURL";
    private const string PREF_OPENID = "WX_OpenID";
    
    [Header("调试日志")]
    public bool showDebugLog = true;
    public int maxLogLines = 20; 
    
    //Android插件
    private AndroidJavaObject wxLoginPlugin;
    private AndroidJavaObject currentActivity;
    //日志组
    private bool isLoggedIn = false;
    private StringBuilder logBuilder = new StringBuilder();
    private Queue<string> logLines = new Queue<string>();
    
    void Start()
    {
        AddLog("=== 微信登录系统初始化 ===");
        AddLog("Unity版本: " + Application.unityVersion);
        AddLog("包名: " + Application.identifier);
        
        // 初始化按钮事件
        if (wxloginbtn != null)
        {
            wxloginbtn.onClick.AddListener(OnLoginButtonClick);
            wxquitbtn.onClick.AddListener(Logout);
            AddLog("登录按钮已绑定");
        }
        else
        {
            AddLog("登录按钮未赋值");
        }
        
        //初始化Android插件
        InitAndroidPlugin();
        
        //尝试自动登录（如果之前登录过）
        TryAutoLogin();
        
    }
    
    /// <summary>
    /// 添加日志
    /// </summary>
    private void AddLog(string message)
    {
        string timestamp = System.DateTime.Now.ToString("HH:mm:ss");
        string logMessage = $"[{timestamp}] {message}";
        
        Debug.Log(logMessage);
        
        if (showDebugLog && wxname != null)
        {
            logLines.Enqueue(logMessage);
            while (logLines.Count > maxLogLines)
            {
                logLines.Dequeue();
            }
            logBuilder.Clear();
            foreach (string line in logLines)
            {
                logBuilder.AppendLine(line);
            }
            
            wxname.text = logBuilder.ToString();
        }
    }
    
    /// <summary>
    /// 清空日志
    /// </summary>
    public void ClearLog()
    {
        logLines.Clear();
        logBuilder.Clear();
        if (wxname != null)
        {
            wxname.text = "";
        }
    }
    
    /// <summary>
    /// 初始化Android插件
    /// </summary>
    private void InitAndroidPlugin()
    {
#if UNITY_ANDROID && !UNITY_EDITOR
        try
        {
            AddLog("开始初始化Android插件");
            //获取Unity Player Activity
            AndroidJavaClass unityPlayer = new AndroidJavaClass("com.unity3d.player.UnityPlayer");
            currentActivity = unityPlayer.GetStatic<AndroidJavaObject>("currentActivity");
            AddLog("获取Unity Activity成功");
            
            //初始化微信SDK
            AndroidJavaClass wxLoginClass = new AndroidJavaClass("com.Gulaba.DictApp.UnityWXLoginPlugin");
            AddLog("加载插件类成功");
            wxLoginClass.CallStatic("Init", currentActivity);
            AddLog("微信SDK初始化成功");
        }
        catch (Exception e)
        {
            AddLog("✗ 初始化失败: " + e.Message);
            AddLog("堆栈: " + e.StackTrace);
        }
#else
        AddLog("编辑器模式，跳过插件初始化");
#endif
    }
    
    /// <summary>
    /// 尝试自动登录
    /// </summary>
    private void TryAutoLogin()
    {
        AddLog("检查本地缓存数据");
        
        //检查是否有保存的用户信息
        if (PlayerPrefs.HasKey(PREF_NICKNAME) && PlayerPrefs.HasKey(PREF_AVATAR_URL))
        {
            string nickname = PlayerPrefs.GetString(PREF_NICKNAME);
            string avatarUrl = PlayerPrefs.GetString(PREF_AVATAR_URL);
            AddLog("发现缓存用户: " + nickname);
            //显示用户信息
            showDebugLog = false; //暂时关闭日志显示
            DisplayUserInfo(nickname, avatarUrl);
            isLoggedIn = true;
        }
        else
        {
            AddLog("无缓存数据，需重新登录");
            AddLog("准备就绪，等待登录");
        }
    }
    
    /// <summary>
    /// 登录按钮点击事件
    /// </summary>
    private void OnLoginButtonClick()
    {
        ClearLog(); // 清空旧日志
        showDebugLog = true; // 启用日志显示
        
        AddLog("开始微信登录流程");
        AddLog("点击时间: " + System.DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss"));
        
        if (isLoggedIn)
        {
            AddLog("已登录状态，跳过");
            return;
        }
        
#if UNITY_ANDROID && !UNITY_EDITOR
        try
        {
            AddLog("检查微信是否安装");
            //检查微信是否安装
            AndroidJavaClass wxLoginClass = new AndroidJavaClass("com.Gulaba.DictApp.UnityWXLoginPlugin");
            bool isInstalled = wxLoginClass.CallStatic<bool>("IsWXAppInstalled");
            AddLog("微信安装状态: " + (isInstalled ? "已安装" : "未安装"));
            if (!isInstalled)
            {
                AddLog("未安装微信，登录终止");
                return;
            }
            AddLog("发起微信登录请求");
            AddLog("调用: UnityWXLoginPlugin.Login()");
            //发起微信登录
            wxLoginClass.CallStatic("Login");
            AddLog("登录请求已发送");
            AddLog("等待跳转到微信客户端...");
        }
        catch (Exception e)
        {
            AddLog("登录失败！");
            AddLog("错误: " + e.Message);
            AddLog("类型: " + e.GetType().Name);
            if (e.InnerException != null)
            {
                AddLog("内部错误: " + e.InnerException.Message);
            }
        }
#else
        AddLog("编辑器模式无法测试");
#endif
    }
    
    /// <summary>
    /// 微信登录成功回调（由Android端调用）
    /// </summary>
    /// <param name="userInfoJson">用户信息JSON字符串</param>
    public void OnWXLoginSuccess(string userInfoJson)
    {
        try
        {
            //解析用户信息
            UserInfo userInfo = JsonUtility.FromJson<UserInfo>(userInfoJson);
            AddLog("昵称: " + userInfo.nickname);
            AddLog("OpenID: " + userInfo.openid);
            AddLog("头像URL长度: " + (userInfo.headimgurl?.Length ?? 0));
            //保存用户信息
            PlayerPrefs.SetString(PREF_NICKNAME, userInfo.nickname);
            PlayerPrefs.SetString(PREF_AVATAR_URL, userInfo.headimgurl);
            PlayerPrefs.SetString(PREF_OPENID, userInfo.openid);
            PlayerPrefs.Save();
            //显示用户信息
            showDebugLog = false; //关闭日志，显示用户名
            DisplayUserInfo(userInfo.nickname, userInfo.headimgurl);
            isLoggedIn = true;
          
        }
        catch (Exception e)
        {
            AddLog("解析失败");
            AddLog("错误: " + e.Message);
            AddLog("JSON内容: " + userInfoJson);
        }
    }
    
    /// <summary>
    /// 微信登录失败回调（由Android端调用）
    /// </summary>
    /// <param name="errorMsg">错误信息</param>
    public void OnWXLoginFailed(string errorMsg)
    {
        AddLog("登录失败回调");
        AddLog("失败时间: " + System.DateTime.Now.ToString("HH:mm:ss"));
        AddLog("错误信息: " + errorMsg);
        AddLog("");
        AddLog("可能原因:");
        AddLog("1. 签名配置错误");
        AddLog("2. AppID不正确");
        AddLog("3. 网络连接问题");
        AddLog("4. 微信后台审核未通过");
        AddLog("");
        AddLog("请检查微信开放平台配置:");
        AddLog("包名: com.Gulaba.DictApp");
        AddLog("AppID: wx3dfd75ee813b91fa");
    }
    
    /// <summary>
    /// 微信登录取消回调（由Android端调用）
    /// </summary>
    /// <param name="message">消息</param>
    public void OnWXLoginCancel(string message)
    {
        AddLog("用户取消登录");
        AddLog("取消时间: " + System.DateTime.Now.ToString("HH:mm:ss"));
        AddLog("用户在微信中取消了授权");
        AddLog("消息: " + message);
    }
    
    /// <summary>
    /// 显示用户信息
    /// </summary>
    /// <param name="nickname">昵称</param>
    /// <param name="avatarUrl">头像URL</param>
    private void DisplayUserInfo(string nickname, string avatarUrl)
    {
        //显示昵称
        if (wxname != null)
        {
            wxname.text = "欢迎: " + nickname;
        }
        
        //加载并显示头像
        if (wxicon != null && !string.IsNullOrEmpty(avatarUrl))
        {
            StartCoroutine(LoadAvatar(avatarUrl));
        }
        
        Debug.Log("显示用户信息: " + nickname);
    }
    
    /// <summary>
    /// 加载头像
    /// </summary>
    /// <param name="url">头像URL</param>
    /// <returns></returns>
    private IEnumerator LoadAvatar(string url)
    {
        UnityWebRequest request = UnityWebRequestTexture.GetTexture(url);
        yield return request.SendWebRequest();
        if (request.result == UnityWebRequest.Result.Success)
        {
            Texture2D texture = DownloadHandlerTexture.GetContent(request);
            //创建Sprite并设置到Image组件
            Sprite sprite = Sprite.Create(
                texture,
                new Rect(0, 0, texture.width, texture.height),
                new Vector2(0.5f, 0.5f)
            );
            wxicon.sprite = sprite;
            Debug.Log("头像加载成功: " + texture.width + "x" + texture.height);
        }
        else
        {
            Debug.LogError("头像加载失败: " + request.error);
        }
    }
    
    /// <summary>
    /// 退出登录
    /// </summary>
    public void Logout()
    {
        ClearLog();
        showDebugLog = true;
        AddLog("清除本地缓存数据");
        //清除保存的用户信息
        PlayerPrefs.DeleteKey(PREF_NICKNAME);
        PlayerPrefs.DeleteKey(PREF_AVATAR_URL);
        PlayerPrefs.DeleteKey(PREF_OPENID);
        PlayerPrefs.Save();
        AddLog("缓存已清除");
        AddLog("重置UI");
        //重置UI
        if (wxicon != null)
        {
            wxicon.sprite = null;
        }
        isLoggedIn = false;
        AddLog("退出成功");
        AddLog("准备就绪，等待登录");
    }
    
    /// <summary>
    /// 用户信息数据结构
    /// </summary>
    [Serializable]
    private class UserInfo
    {
        public string nickname;
        public string headimgurl;
        public string openid;
    }
}
