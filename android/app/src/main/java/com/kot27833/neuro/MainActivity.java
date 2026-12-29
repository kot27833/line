package com.kot27833.neuro;

import android.app.Activity;
import android.os.Bundle;
import android.net.Uri;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.content.Intent;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;
import androidx.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String TAG = "Neuro";
    private static final String UPDATE_MANIFEST =
        "https://raw.githubusercontent.com/kot27833/line/main/android-updates/manifest.json";
    private WebView webView;
    private WebViewAssetLoader assetLoader;
    private final ExecutorService updater = Executors.newSingleThreadExecutor();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        assetLoader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        webView.setWebViewClient(new WebViewClientCompat() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("appassets.androidplatform.net".equals(uri.getHost())) return false;
                if ("https".equals(uri.getScheme())) startActivity(new Intent(Intent.ACTION_VIEW, uri));
                return true;
            }
            @Override public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                injectCachedModules();
                checkForUpdates();
            }
        });
        setContentView(webView);
        webView.loadUrl("https://appassets.androidplatform.net/assets/app/index.html");
    }

    private File moduleDir() {
        File dir = new File(getFilesDir(), "neuro-modules");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private void injectCachedModules() {
        updater.execute(() -> {
            try {
                File manifestFile = new File(moduleDir(), "manifest.json");
                if (!manifestFile.isFile()) return;
                JSONObject manifest = new JSONObject(readText(manifestFile));
                JSONArray modules = manifest.optJSONArray("modules");
                if (modules == null) return;
                for (int i = 0; i < modules.length(); i++) {
                    JSONObject item = modules.getJSONObject(i);
                    String id = item.optString("id", "");
                    if (!id.matches("[A-Za-z0-9._-]{1,60}")) continue;
                    File js = new File(moduleDir(), id + ".js");
                    if (!js.isFile()) continue;
                    String source = readText(js);
                    runOnUiThread(() -> {
                        if (webView != null) {
                            String safe = JSONObject.quote(source);
                            webView.evaluateJavascript("(function(){try{(new Function(" + safe + "))()}catch(e){console.error('Neuro module error',e)}})()", null);
                        }
                    });
                }
            } catch (Exception e) { Log.w(TAG, "Cached modules unavailable", e); }
        });
    }

    private void checkForUpdates() {
        updater.execute(() -> {
            try {
                JSONObject manifest = new JSONObject(downloadText(UPDATE_MANIFEST));
                JSONArray modules = manifest.optJSONArray("modules");
                if (modules == null) return;
                File dir = moduleDir();
                for (int i = 0; i < modules.length(); i++) {
                    JSONObject item = modules.getJSONObject(i);
                    String id = item.optString("id", "");
                    String url = item.optString("url", "");
                    String expected = item.optString("sha256", "").toLowerCase();
                    if (!id.matches("[A-Za-z0-9._-]{1,60}") ||
                        !url.startsWith("https://raw.githubusercontent.com/kot27833/line/") ||
                        !expected.matches("[a-f0-9]{64}")) continue;
                    File target = new File(dir, id + ".js");
                    if (target.isFile() && expected.equals(sha256(readBytes(target)))) continue;
                    byte[] data = downloadBytes(url);
                    if (!expected.equals(sha256(data))) {
                        Log.w(TAG, "Rejected module with invalid SHA-256: " + id);
                        continue;
                    }
                    writeBytes(target, data);
                }
                writeText(new File(dir, "manifest.json"), manifest.toString());
                injectCachedModules();
            } catch (Exception e) {
                Log.i(TAG, "No module update available; keeping bundled app and cached modules", e);
            }
        });
    }

    private static byte[] downloadBytes(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(10000); c.setReadTimeout(15000);
        c.setInstanceFollowRedirects(false);
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) {
                    if (out.size() + n > 2_000_000) throw new IOException("Update file too large");
                    out.write(buffer, 0, n);
                }
                return out.toByteArray();
            }
        } finally { c.disconnect(); }
    }

    private static String downloadText(String address) throws Exception {
        return new String(downloadBytes(address), java.nio.charset.StandardCharsets.UTF_8);
    }
    private static byte[] readBytes(File f) throws Exception {
        try (FileInputStream in = new FileInputStream(f); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n; while ((n=in.read(b))!=-1) out.write(b,0,n); return out.toByteArray();
        }
    }
    private static String readText(File f) throws Exception {
        return new String(readBytes(f), java.nio.charset.StandardCharsets.UTF_8);
    }
    private static void writeBytes(File f, byte[] b) throws Exception {
        try (FileOutputStream out = new FileOutputStream(f)) { out.write(b); }
    }
    private static void writeText(File f, String s) throws Exception {
        writeBytes(f, s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private static String sha256(byte[] bytes) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder out = new StringBuilder();
        for (byte b : hash) out.append(String.format("%02x", b));
        return out.toString();
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        updater.shutdownNow();
        if (webView != null) { webView.destroy(); webView = null; }
        super.onDestroy();
    }
}