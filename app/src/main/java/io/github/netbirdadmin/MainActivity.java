package io.github.netbirdadmin;

import android.app.Activity;
import android.app.DownloadManager;
import android.os.Environment;
import android.webkit.URLUtil;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final String PREFS = "server";
    private LinearLayout root, bar;
    private WebView web;
    private ProgressBar progress;

    private ValueCallback<Uri[]> fileCallback;
    private static final int FILE_REQUEST = 1001;
    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable shape(int color, int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }
    private TextView text(String value, int size, int color) { TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); return t; }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.rgb(16,16,22)); setContentView(root);
        String saved = getSharedPreferences(PREFS, MODE_PRIVATE).getString("url", "");
        showSetup(saved, true);
    }
    private void showSetup(String initial, boolean autoConnect) {
        if (web != null) { root.removeView(web); web.destroy(); web = null; }
        root.removeAllViews();
        LinearLayout page = new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setPadding(dp(24),dp(30),dp(24),dp(24)); page.setGravity(Gravity.CENTER_VERTICAL); android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        TextView mark=text("NETBIRD  /  ADMIN",14,Color.rgb(250,133,48)); mark.setTypeface(null,Typeface.BOLD); mark.setLetterSpacing(.12f); page.addView(mark);
        TextView title=text("Сервер NetBird",30,Color.WHITE); title.setTypeface(null,Typeface.BOLD); LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2); tp.topMargin=dp(24); page.addView(title,tp);
        TextView desc=text("Введите адрес панели управления без пути к странице. Подключение только по HTTPS.",16,Color.rgb(169,169,184)); desc.setLineSpacing(dp(4),1); LinearLayout.LayoutParams ds=new LinearLayout.LayoutParams(-1,-2); ds.topMargin=dp(12); ds.bottomMargin=dp(32); page.addView(desc,ds);
        TextView label=text("АДРЕС СЕРВЕРА",12,Color.rgb(190,190,204)); label.setTypeface(null,Typeface.BOLD); label.setLetterSpacing(.08f); page.addView(label);
        EditText url=new EditText(this); url.setSingleLine(true); url.setText(initial); url.setHint("netbird.example.com"); url.setTextColor(Color.WHITE); url.setHintTextColor(Color.rgb(112,112,130)); url.setTextSize(16); url.setPadding(dp(16),0,dp(16),0); url.setInputType(17); url.setBackground(shape(Color.rgb(37,37,48),12)); LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(-1,dp(56)); ip.topMargin=dp(10); page.addView(url,ip);
        Button connect=new Button(this); connect.setText("Подключиться"); connect.setAllCaps(false); connect.setTextSize(16); connect.setTypeface(null,Typeface.BOLD); connect.setTextColor(Color.rgb(32,22,14)); connect.setBackground(shape(Color.rgb(250,133,48),12)); LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(54)); bp.topMargin=dp(18); page.addView(connect,bp);
        TextView hint=text("Вход выполняется на вашем сервере. Сессия сохраняется на устройстве.",13,Color.rgb(129,129,148)); hint.setLineSpacing(dp(3),1); LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2); hp.topMargin=dp(20); page.addView(hint,hp);
        url.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        url.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_GO) return false;
            return connect.performClick();
        });
        connect.setOnClickListener(v -> {
            if (!connect.isEnabled()) return;
            final String server;
            try { server = Dashboard.parse(url.getText().toString()); }
            catch (IllegalArgumentException ex) {
                url.setError("Введите домен сервера без пути, например netbird.example.com");
                return;
            }
            ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(url.getWindowToken(),0);
            url.setEnabled(false);
            connect.setEnabled(false);
            connect.setText("Проверяем сервер…");
            new Thread(() -> {
                String error = null;
                try {
                    if (!Dashboard.verify(server)) error = "По этому адресу не найдена панель NetBird.";
                } catch (Exception ex) { error = "Не удалось подключиться. Проверьте адрес, сеть и сертификат HTTPS."; }
                final String message = error;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || scroll.getParent() != root) return;
                    if (message != null) {
                        url.setEnabled(true);
                        connect.setEnabled(true);
                        connect.setText("Подключиться");
                        hint.setTextColor(Color.rgb(255,144,122));
                        hint.setText(message);
                        return;
                    }
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("url",server).apply();
                    openServer(server);
                });
            }, "CheckDashboard").start();
        });
        if (!initial.isEmpty() && autoConnect) connect.performClick();
    }

    private void openServer(String server) {
        Uri u=Uri.parse(server); root.removeAllViews();
        bar=new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(16),0,dp(8),0); bar.setBackgroundColor(Color.rgb(21,23,27)); root.addView(bar,new LinearLayout.LayoutParams(-1,dp(40)));
        TextView brand=text(u.getHost(),12,Color.rgb(170,170,184)); brand.setTypeface(null,Typeface.NORMAL); bar.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView more=text("⋮",28,Color.rgb(205,205,216)); more.setGravity(Gravity.CENTER); more.setContentDescription("Настройки"); bar.addView(more,new LinearLayout.LayoutParams(dp(48),-1)); more.setOnClickListener(v -> new AlertDialog.Builder(this).setItems(new String[]{"Обновить", "Адрес сервера", "Очистить сессию"}, (d,which)-> { if(which==0) web.reload(); else if(which==1) { showSetup(server, false); } else new AlertDialog.Builder(this).setMessage("Очистить данные входа и выйти из аккаунта на этом устройстве?").setNegativeButton("Отмена",null).setPositiveButton("Очистить",(dd,w)-> { android.webkit.WebStorage.getInstance().deleteAllData(); web.clearCache(true); web.clearHistory(); CookieManager.getInstance().removeAllCookies(done -> { CookieManager.getInstance().flush(); if (isFinishing() || isDestroyed()) return; if (web != null) { root.removeView(web); web.destroy(); web = null; } openServer(server); }); }).show(); }).show());
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); progress.setMax(100); root.addView(progress,new LinearLayout.LayoutParams(-1,dp(2)));
        web=new WebView(this); root.addView(web,new LinearLayout.LayoutParams(-1,0,1)); web.setBackgroundColor(Color.rgb(16,16,22)); WebSettings settings=web.getSettings(); settings.setJavaScriptEnabled(true); settings.setDomStorageEnabled(true); settings.setJavaScriptCanOpenWindowsAutomatically(false); settings.setSupportMultipleWindows(false); settings.setAllowFileAccess(false); settings.setAllowContentAccess(false); settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW); CookieManager.getInstance().setAcceptCookie(true); CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setDownloadListener((url, userAgent, disposition, mimeType, length) -> {
            Uri uri = Uri.parse(url);
            if (!Dashboard.allows(server,url,false)) { Toast.makeText(this, "Не удалось скачать этот файл", Toast.LENGTH_LONG).show(); return; }
            try {
                DownloadManager.Request request = new DownloadManager.Request(uri);
                String cookie = CookieManager.getInstance().getCookie(url);
                if (cookie != null) request.addRequestHeader("Cookie", cookie);
                if (userAgent != null) request.addRequestHeader("User-Agent", userAgent);
                request.setMimeType(mimeType);
                request.setTitle(URLUtil.guessFileName(url, disposition, mimeType));
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, disposition, mimeType));
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                ((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(request);
                Toast.makeText(this, "Загрузка началась", Toast.LENGTH_SHORT).show();
            } catch (Exception ex) { Toast.makeText(this, "Не удалось начать загрузку", Toast.LENGTH_LONG).show(); }
        });
        web.setWebChromeClient(new WebChromeClient(){ @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) { if (fileCallback != null) fileCallback.onReceiveValue(null); fileCallback = callback; try { startActivityForResult(params.createIntent(), FILE_REQUEST); return true; } catch (Exception e) { fileCallback = null; callback.onReceiveValue(null); Toast.makeText(MainActivity.this, "Не удалось открыть выбор файла", Toast.LENGTH_SHORT).show(); return true; } } @Override public void onProgressChanged(WebView view,int p){ progress.setProgress(p); progress.setVisibility(p==100?View.GONE:View.VISIBLE); }});
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (Dashboard.allows(server,request.getUrl().toString(),true)) return false;
                if (request.isForMainFrame()) blocked();
                return true;
            }
            private void blocked() {
                Toast.makeText(MainActivity.this,"Можно открывать только страницы выбранной панели NetBird",Toast.LENGTH_SHORT).show();
            }
            @Override public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                // POST navigations do not always pass through shouldOverrideUrlLoading.
                if (request.isForMainFrame() && !Dashboard.allows(server,request.getUrl().toString(),true))
                    return new android.webkit.WebResourceResponse("text/plain","UTF-8",403,"Forbidden",null,
                            new java.io.ByteArrayInputStream(new byte[0]));
                return null;
            }
            @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap icon) {
                if (!Dashboard.allows(server,url,true)) {
                    view.stopLoading();
                    blocked();
                    if (web == view) { showSetup(server, false); }
                }
            }
            @Override public void onPageFinished(WebView view,String url) {
                if (view != web || !Dashboard.allows(server,url,true)) return;
                CookieManager.getInstance().flush();
                injectStyle(view);
            }
            @Override public void onReceivedError(WebView view,WebResourceRequest req,WebResourceError error){ if(req.isForMainFrame()) Toast.makeText(MainActivity.this,"Не удалось загрузить страницу. Проверьте адрес и подключение.",Toast.LENGTH_LONG).show(); }
        });
        web.loadUrl(server);
    }
    private void injectStyle(WebView view) { try { InputStream in=getAssets().open("mobile.css"); ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] b=new byte[4096]; int n; while((n=in.read(b))!=-1) out.write(b,0,n); in.close(); String css=out.toString("UTF-8"); String encoded=android.util.Base64.encodeToString(css.getBytes(StandardCharsets.UTF_8),android.util.Base64.NO_WRAP); view.evaluateJavascript("(function(){if(document.getElementById('nb-mobile-style'))return;var s=document.createElement('style');s.id='nb-mobile-style';s.textContent=new TextDecoder('utf-8').decode(Uint8Array.from(atob('"+encoded+"'),function(c){return c.charCodeAt(0)}));document.head.appendChild(s);})();",null); InputStream js=getAssets().open("mobile.js"); ByteArrayOutputStream jsOut=new ByteArrayOutputStream(); while((n=js.read(b))!=-1) jsOut.write(b,0,n); js.close(); view.evaluateJavascript(jsOut.toString("UTF-8"), null); } catch(Exception ignored) {} }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) { super.onActivityResult(requestCode, resultCode, data); if (requestCode == FILE_REQUEST && fileCallback != null) { fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data)); fileCallback = null; } }
    @Override public void onBackPressed(){
        if (web == null) { super.onBackPressed(); return; }
        WebView current = web;
        current.evaluateJavascript("(function(){var menu=document.querySelector('body > div.flex-col.h-screen:has(> div > [class*=\"group/navigation\"]) > div:first-child > div:first-child');var close=menu && menu.querySelector('button');if(close){close.click();return true}return false})()", result -> {
            if (web != current || isFinishing() || "true".equals(result)) return;
            if (current.canGoBack()) current.goBack(); else MainActivity.super.onBackPressed();
        });
    }
    @Override protected void onPause(){ super.onPause(); CookieManager.getInstance().flush(); }
    @Override protected void onDestroy(){ if(fileCallback != null) { fileCallback.onReceiveValue(null); fileCallback = null; } if(web!=null){root.removeView(web); web.destroy();} super.onDestroy(); }
}
