package in.kaushik.spendtap;
import android.app.Activity;
import android.os.*;
import android.content.Intent;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;

public class SpendTapActivity extends Activity {
    WebView web;
    FrameLayout frame;
    UnlockScreen unlockScreen;
    volatile boolean open;
    boolean active,prompting;
    boolean promptOnResume;
    int generation;
    android.os.CancellationSignal cancel;
    final Object lock=new Object();
    android.util.AtomicFile file;
    android.util.AtomicFile splitsFile;
    javax.crypto.SecretKey key;
    private void keys() throws Exception{
        java.security.KeyStore ks=java.security.KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if(!ks.containsAlias("receipts")){
            if(file.getBaseFile().exists())throw new IOException();
            javax.crypto.KeyGenerator gen=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore");
            gen.init(new android.security.keystore.KeyGenParameterSpec.Builder("receipts",
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT|android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").setKeySize(256).setUnlockedDeviceRequired(true).build());
            gen.generateKey();
        }
        key=(javax.crypto.SecretKey)ks.getKey("receipts",null);
    }
    static final String ROOT="https://spendtap.invalid/";
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setHideOverlayWindows(true);
        file=new android.util.AtomicFile(new File(getNoBackupFilesDir(),"ledger"));
        splitsFile=new android.util.AtomicFile(new File(getNoBackupFilesDir(),"splits"));
        frame=new FrameLayout(this);
        frame.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        setContentView(frame);
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            frame.setOnApplyWindowInsetsListener((v,i)->{
                android.graphics.Insets p=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(p.left,p.top,p.right,p.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        locked();
    }
    void locked(){
        synchronized(lock){open=false;key=null;}
        frame.removeAllViews();
        if(web!=null){web.destroy();web=null;}
        unlockScreen=new UnlockScreen(this,this::auth,this::setAppearance);
        frame.addView(unlockScreen,new FrameLayout.LayoutParams(-1,-1));
        applyAppearance();
    }
    private int appearance(){
        return getSharedPreferences("settings",MODE_PRIVATE).getInt("appearance",0);
    }
    private void setAppearance(int theme){
        if(theme<0||theme>2)return;
        getSharedPreferences("settings",MODE_PRIVATE).edit().putInt("appearance",theme).apply();
        runOnUiThread(this::applyAppearance);
    }
    private boolean darkMode(){
        int theme=appearance();
        int currentNightMode=getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return theme==2 || (theme==0 && currentNightMode==android.content.res.Configuration.UI_MODE_NIGHT_YES);
    }
    private void applyAppearance(){
        boolean dark=darkMode();
        int background=dark?0xff111320:0xfff5f5fa;
        int lightBars=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        frame.setBackgroundColor(background);
        WindowInsetsController bars=getWindow().getInsetsController();
        if(bars!=null)bars.setSystemBarsAppearance(dark?0:lightBars,lightBars);
        if(unlockScreen!=null)unlockScreen.setDarkMode(dark);
        if(web!=null)web.setBackgroundColor(background);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration){
        super.onConfigurationChanged(configuration);
        applyAppearance();
        if(web!=null)web.evaluateJavascript("window.applyAppearance && applyAppearance()",null);
    }
    void auth(){
        if(!active||prompting||open)return;
        android.hardware.biometrics.BiometricPrompt prompt=new android.hardware.biometrics.BiometricPrompt.Builder(this)
          .setTitle("Unlock SpendTap")
          .setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG|
            android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL).build();
        prompting=true;cancel=new android.os.CancellationSignal();
        int token=++generation;
        prompt.authenticate(cancel,getMainExecutor(),new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
            @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult res){
                if(token!=generation)return;
                prompting=false;if(!active)return;
                try{keys();showLedger();}catch(Exception e){locked();message("Secure storage unavailable");}
            }
            @Override public void onAuthenticationError(int error,CharSequence msg){
                if(token!=generation)return;
                prompting=false;
                if(unlockScreen!=null)unlockScreen.showAuthenticationRetry();
                if(error!=android.hardware.biometrics.BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED&&
                   error!=android.hardware.biometrics.BiometricPrompt.BIOMETRIC_ERROR_CANCELED){
                    message(msg.toString());
                }
            }
        });
    }
    void showLedger(){
        if(HistoryReader.current!=null)HistoryReader.current.stop();
        open=true;
        frame.removeAllViews();
        unlockScreen=null;
        web=new WebView(this);
        applyAppearance();
        web.setFilterTouchesWhenObscured(true);
        web.setSaveEnabled(false);
        frame.addView(web);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(false);
        s.setBlockNetworkLoads(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                String url=r.getUrl().toString();
                if(url.startsWith(ROOT)){
                    String file=url.substring(ROOT.length());
                    if(file.matches("[a-z]+[.](html|js|css|svg)"))try{
                        String mime=file.endsWith(".js")?"application/javascript":file.endsWith(".css")?"text/css":file.endsWith(".svg")?"image/svg+xml":"text/html";
                        return new WebResourceResponse(mime,"UTF-8",getAssets().open(file));
                    }catch(IOException ignored){}
                }
                return new WebResourceResponse("text/plain","UTF-8",null);
            }
        });
        web.addJavascriptInterface(new Files(),"Device");
        web.loadUrl(ROOT+"index.html");
    }
    @Override protected void onStart(){
        super.onStart();
        active=true;
        promptOnResume=!prompting;
    }
    @Override protected void onResume(){
        super.onResume();
        if(promptOnResume){
            promptOnResume=false;
            auth();
        }
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(!focus&&open&&((android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE)).isDeviceLocked())locked();
    }
    @Override protected void onStop(){
        active=false;
        if(open)locked();
        super.onStop();
    }
    @Override protected void onDestroy(){
        generation++;if(cancel!=null)cancel.cancel();
        super.onDestroy();
    }
    private String decryptFile(android.util.AtomicFile target) throws Exception {
        byte[] data=target.readFully();
        javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        c.init(javax.crypto.Cipher.DECRYPT_MODE,key,new javax.crypto.spec.GCMParameterSpec(128,data,0,12));
        return new String(c.doFinal(data,12,data.length-12),"UTF-8");
    }
    private boolean encryptFile(android.util.AtomicFile target,String json){
        FileOutputStream out=null;
        try{
            javax.crypto.Cipher c=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            c.init(javax.crypto.Cipher.ENCRYPT_MODE,key);
            byte[] encrypted=c.doFinal(json.getBytes("UTF-8"));
            out=target.startWrite();
            out.write(c.getIV());out.write(encrypted);target.finishWrite(out);return true;
        }catch(Exception e){if(out!=null)target.failWrite(out);return false;}
    }
    void message(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    public class Files{
        @JavascriptInterface public int appearance(){return SpendTapActivity.this.appearance();}
        @JavascriptInterface public boolean darkMode(){return SpendTapActivity.this.darkMode();}
        @JavascriptInterface public void setAppearance(int theme){
            if(open)SpendTapActivity.this.setAppearance(theme);
        }
        @JavascriptInterface public String load(){
            synchronized(lock){
                if(!open)return "";
                if(!file.getBaseFile().exists())return "[]";
                try{return decryptFile(file);}catch(Exception e){return "";}
            }
        }
        @JavascriptInterface public boolean save(String json){
            synchronized(lock){
                if(!open||json.length()>6000000)return false;
                return encryptFile(file,json);
            }
        }
        @JavascriptInterface public String loadSplits(){
            synchronized(lock){
                if(!open)return "";
                if(!splitsFile.getBaseFile().exists())return "{\"friends\":[],\"items\":[]}";
                try{return decryptFile(splitsFile);}catch(Exception e){return "{\"friends\":[],\"items\":[]}";}
            }
        }
        @JavascriptInterface public boolean saveSplits(String json){
            synchronized(lock){
                if(!open||json==null||json.length()>2000000)return false;
                return encryptFile(splitsFile,json);
            }
        }
        @JavascriptInterface public void copyText(String text){
            if(!open||text==null)return;
            runOnUiThread(()->{
                android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if(cm!=null)cm.setPrimaryClip(android.content.ClipData.newPlainText("SpendTap",text));
            });
        }
        @JavascriptInterface public void shareText(String text,String targetPkg){
            if(!open||text==null||text.trim().isEmpty())return;
            runOnUiThread(()->{
                Intent send=new Intent(Intent.ACTION_SEND);
                send.setType("text/plain");
                send.putExtra(Intent.EXTRA_TEXT,text);
                if(targetPkg!=null&&!targetPkg.isEmpty()){
                    Intent direct=new Intent(send).setPackage(targetPkg);
                    if(direct.resolveActivity(getPackageManager())!=null){
                        try{startActivity(direct);return;}catch(Exception ignored){}
                    }
                }
                try{startActivity(Intent.createChooser(send,"Share split"));}
                catch(Exception e){message("No app available to share");}
            });
        }
        @JavascriptInterface public void lockNow(){runOnUiThread(()->locked());}
        @JavascriptInterface public void disable(){runOnUiThread(()->{if(HistoryReader.current!=null){HistoryReader.current.stop();HistoryReader.current.disableSelf();}});}

        @JavascriptInterface public boolean connected(){return HistoryReader.current!=null;}
        @JavascriptInterface public void settings(){runOnUiThread(()->startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)));}
        @JavascriptInterface public void start(int index){
            runOnUiThread(()->{
                HistoryReader reader=HistoryReader.current;
                if(reader==null){message("Enable SpendTap in Accessibility first");return;}
                if(!open||index<0||index>=HistoryReader.apps.length)return;
                Intent launch=getPackageManager().getLaunchIntentForPackage(HistoryReader.apps[index]);
                if(launch==null){message("App not installed on this profile");return;}
                reader.arm(index);
                try{startActivity(launch);}catch(Exception e){reader.stop();message("Could not open this app");}
            });
        }
        @JavascriptInterface public String scanHint(){return open?HistoryReader.hint:"";}
        @JavascriptInterface public String candidates(){return open?HistoryReader.result:"[]";}
        @JavascriptInterface public void discard(){HistoryReader.hint="";HistoryReader.result="[]";}
        @JavascriptInterface public void stopScan(){runOnUiThread(()->{if(HistoryReader.current!=null)HistoryReader.current.stop();});}
    }
    @Override public void onBackPressed(){
        if(web==null){moveTaskToBack(true);return;}
        web.evaluateJavascript("window.goBack && goBack()",r->{if(!"true".equals(r))moveTaskToBack(true);});
    }
}