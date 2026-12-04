package com.nishustore.app;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private SwipeRefreshLayout swipeRefresh;
    private final Map<String, Boolean> activeDownloads = new ConcurrentHashMap<>();

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        swipeRefresh = findViewById(R.id.swipeRefresh);
        webView = findViewById(R.id.webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                swipeRefresh.setRefreshing(false);
            }
        });

        swipeRefresh.setOnRefreshListener(() -> webView.reload());
        webView.loadUrl("file:///android_asset/store.html");
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private void notifyJs(String script) {
        runOnUiThread(() -> webView.evaluateJavascript(script, null));
    }

    private void installApk(File apkFile) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !getPackageManager().canRequestPackageInstalls()) {
            Intent permIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName()));
            startActivity(permIntent);
            return;
        }
        Uri apkUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", apkFile);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    public class AndroidBridge {

        @JavascriptInterface
        public String getInstalledPackages() {
            JSONObject map = new JSONObject();
            try {
                PackageManager pm = getPackageManager();
                List<PackageInfo> packages = pm.getInstalledPackages(0);
                for (PackageInfo pkg : packages) {
                    long vCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                            ? pkg.getLongVersionCode()
                            : pkg.versionCode;
                    map.put(pkg.packageName, vCode);
                }
            } catch (Exception ignored) {
            }
            return map.toString();
        }

        @JavascriptInterface
        public boolean launchApp(String packageName) {
            try {
                Intent launchIntent = getPackageManager().getLaunchIntentForPackage(packageName);
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launchIntent);
                    return true;
                }
            } catch (Exception ignored) {
            }
            return false;
        }

        @JavascriptInterface
        public void cancelDownload(String appId) {
            activeDownloads.put(appId, false);
        }

        @JavascriptInterface
        public void downloadAndInstall(String appId, String apkUrl) {
            if (Boolean.TRUE.equals(activeDownloads.get(appId))) {
                return;
            }
            activeDownloads.put(appId, true);
            new Thread(() -> {
                HttpURLConnection conn = null;
                try {
                    URL url = new URL(apkUrl);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(30000);
                    conn.connect();

                    int total = conn.getContentLength();
                    File outFile = new File(getCacheDir(), appId + ".apk");
                    try (InputStream in = conn.getInputStream();
                         FileOutputStream out = new FileOutputStream(outFile)) {
                        byte[] buf = new byte[8192];
                        int len;
                        long downloaded = 0;
                        int lastPercent = -1;
                        while ((len = in.read(buf)) != -1) {
                            if (!Boolean.TRUE.equals(activeDownloads.get(appId))) {
                                outFile.delete();
                                notifyJs("window.onDownloadCancelled && window.onDownloadCancelled('" + appId + "')");
                                return;
                            }
                            out.write(buf, 0, len);
                            downloaded += len;
                            int percent = total > 0 ? (int) ((downloaded * 100) / total) : 50;
                            if (percent != lastPercent) {
                                lastPercent = percent;
                                notifyJs("window.onDownloadProgress && window.onDownloadProgress('" + appId + "', " + percent + ")");
                            }
                        }
                    }
                    activeDownloads.put(appId, false);
                    notifyJs("window.onDownloadComplete && window.onDownloadComplete('" + appId + "')");
                    runOnUiThread(() -> installApk(outFile));
                } catch (Exception e) {
                    activeDownloads.put(appId, false);
                    notifyJs("window.onDownloadError && window.onDownloadError('" + appId + "')");
                } finally {
                    if (conn != null) {
                        conn.disconnect();
                    }
                }
            }).start();
        }
    }
}
