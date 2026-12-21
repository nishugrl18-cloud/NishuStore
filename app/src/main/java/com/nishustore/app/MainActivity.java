package com.nishustore.app;
import android.content.SharedPreferences;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.WebResourceRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.view.View;
import android.widget.Toast;
import android.widget.EditText;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import android.util.Base64;

import dev.dev7.lib.v2ray.V2rayController;
import dev.dev7.lib.v2ray.utils.V2rayConstants;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private SwipeRefreshLayout swipeRefresh;
    private String currentSubId = "";
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static final String UPDATE_CHECK_URL = "https://raw.githubusercontent.com/thushani-nimesha/NishuStore/main/android_version.json";
    private static final String VPS_CONFIG_URL = "https://raw.githubusercontent.com/nishugrl18-cloud/NishuStore/main/vps_config.json";
    private static final String PORTAL_OTA_URL = "https://raw.githubusercontent.com/nishugrl18-cloud/NishuStore/main/app/src/main/assets/portal.html";
    private String vpsBaseUrl = "https://nishustore.vpnlanka.store:2099";
    private String vpsSubPath = "siys4qqw1k95cdiu";
    private String vpsPingPath = "/favicon.ico";
    private static final int REQ_CODE_UNKNOWN_SOURCE = 1201;
    private static final int REQ_CODE_PICK_CONFIG = 1301;
    private File pendingInstallApk = null;
    private BroadcastReceiver v2rayBroadCastReceiver = null;
    private String lastVpnState = "";
    private String pendingIncomingData = null;
    private String pendingIncomingType = null;
    private static final String APP_MASTER_KEY = "NishuStore#Secure#VPN#Master#Key#2026";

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
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 101);
            }
        }

        webView.addJavascriptInterface(new WebAppInterface(), "AndroidBridge");

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                new android.app.AlertDialog.Builder(MainActivity.this)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> result.confirm())
                    .setOnCancelListener(dialog -> result.cancel())
                    .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                new android.app.AlertDialog.Builder(MainActivity.this)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> result.confirm())
                    .setNegativeButton(android.R.string.cancel, (dialog, which) -> result.cancel())
                    .setOnCancelListener(dialog -> result.cancel())
                    .show();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
                EditText input = new EditText(MainActivity.this);
                input.setSingleLine(true);
                input.setText(defaultValue == null ? "" : defaultValue);
                new android.app.AlertDialog.Builder(MainActivity.this)
                    .setMessage(message)
                    .setView(input)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> result.confirm(input.getText().toString()))
                    .setNegativeButton(android.R.string.cancel, (dialog, which) -> result.cancel())
                    .setOnCancelListener(dialog -> result.cancel())
                    .show();
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("https://wa.me/") || url.startsWith("whatsapp://")) {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(intent);
                    return true;
                }
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // Check for updates automatically in background after UI is ready
                checkForUpdates();
                if (pendingIncomingData != null) {
                    deliverFileOrLinkToWeb(pendingIncomingData, pendingIncomingType);
                    pendingIncomingData = null;
                    pendingIncomingType = null;
                }
            }
        });

        swipeRefresh.setOnRefreshListener(() -> {
            if (!currentSubId.isEmpty()) {
                fetchSubscriptionInfo(currentSubId, true);
            } else {
                swipeRefresh.setRefreshing(false);
            }
        });

        // Initialize real V2Ray Controller
        V2rayController.init(this, R.drawable.ic_nxvpn_round, "NxVPN");

        // Broadcast receiver for V2Ray real-time stats and state
        v2rayBroadCastReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || intent.getExtras() == null) return;
                try {
                    String duration = intent.getExtras().getString(V2rayConstants.SERVICE_DURATION_BROADCAST_EXTRA, "00:00:00");
                    String downSpeed = intent.getExtras().getString(V2rayConstants.SERVICE_DOWNLOAD_SPEED_BROADCAST_EXTRA, "0 B/s");
                    String upSpeed = intent.getExtras().getString(V2rayConstants.SERVICE_UPLOAD_SPEED_BROADCAST_EXTRA, "0 B/s");
                    String downTraffic = intent.getExtras().getString(V2rayConstants.SERVICE_DOWNLOAD_TRAFFIC_BROADCAST_EXTRA, "0 B");
                    String upTraffic = intent.getExtras().getString(V2rayConstants.SERVICE_UPLOAD_TRAFFIC_BROADCAST_EXTRA, "0 B");
                    Object stateObj = intent.getExtras().get(V2rayConstants.SERVICE_CONNECTION_STATE_BROADCAST_EXTRA);

                    mainHandler.post(() -> {
                        if (stateObj != null) {
                            String stateName = stateObj.toString();
                            if (!stateName.equalsIgnoreCase(lastVpnState)) {
                                lastVpnState = stateName;
                                if ("CONNECTED".equalsIgnoreCase(stateName)) {
                                    Toast.makeText(MainActivity.this, "NxVPN Connected Successfully", Toast.LENGTH_SHORT).show();
                                }
                                webView.evaluateJavascript(String.format("if(window.onVpnStateChanged){ window.onVpnStateChanged('%s', ''); }", stateName), null);
                            }
                        }
                        webView.evaluateJavascript(String.format("if(window.onVpnSpeedStringUpdate){ window.onVpnSpeedStringUpdate('%s', '%s', '%s', '%s', '%s'); }", duration, downSpeed, upSpeed, downTraffic, upTraffic), null);
                    });
                } catch (Exception ignored) {}
            }
        };

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(v2rayBroadCastReceiver, new IntentFilter(V2rayConstants.V2RAY_SERVICE_STATICS_BROADCAST_INTENT), 2);
        } else {
            registerReceiver(v2rayBroadCastReceiver, new IntentFilter(V2rayConstants.V2RAY_SERVICE_STATICS_BROADCAST_INTENT));
        }

        if (Build.VERSION.SDK_INT >= 33) {
            try {
                Object sbm = getSystemService("statusbar");
                if (sbm != null) {
                    ComponentName tileComponent = new ComponentName(this, NishuVpnTileService.class);
                    java.lang.reflect.Method method = sbm.getClass().getMethod(
                        "requestAddTileService",
                        ComponentName.class,
                        CharSequence.class,
                        Icon.class,
                        java.util.concurrent.Executor.class,
                        java.util.function.Consumer.class
                    );
                    method.invoke(
                        sbm,
                        tileComponent,
                        "NxVPN",
                        Icon.createWithResource(this, R.drawable.ic_nxvpn_round),
                        getMainExecutor(),
                        (java.util.function.Consumer<Integer>) resultCode -> {}
                    );
                }
            } catch (Exception ignored) {}
        }

        loadCachedVpsConfig();
        fetchRemoteVpsConfig();
        fetchRemotePortalUi();
        scheduleBackgroundSync();
        File otaPortal = new File(getFilesDir(), "portal_ota.html");
        if (otaPortal.exists() && otaPortal.length() > 1024) {
            try {
                java.io.FileInputStream fis = new java.io.FileInputStream(otaPortal);
                byte[] data = new byte[(int) otaPortal.length()];
                fis.read(data);
                fis.close();
                String otaHtml = new String(data, "UTF-8");
                webView.loadDataWithBaseURL("file:///android_asset/", otaHtml, "text/html", "UTF-8", null);
            } catch (Exception e) {
                webView.loadUrl("file:///android_asset/portal.html");
            }
        } else {
            webView.loadUrl("file:///android_asset/portal.html");
        }
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_VIEW.equals(action)) return;
        Uri uri = intent.getData();
        if (uri == null) return;

        String scheme = uri.getScheme();
        if ("nishu".equalsIgnoreCase(scheme)) {
            deliverFileOrLinkToWeb(uri.toString(), "link");
        } else if ("content".equalsIgnoreCase(scheme) || "file".equalsIgnoreCase(scheme)) {
            new Thread(() -> {
                try (InputStream is = getContentResolver().openInputStream(uri);
                     BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                    String content = sb.toString().trim();
                    mainHandler.post(() -> deliverFileOrLinkToWeb(content, "file"));
                } catch (Exception e) {
                    mainHandler.post(() -> Toast.makeText(MainActivity.this, "Failed to read .nishu file", Toast.LENGTH_SHORT).show());
                }
            }).start();
        }
    }

    private void deliverFileOrLinkToWeb(String data, String type) {
        if (data == null || data.isEmpty()) return;
        if (webView == null) {
            pendingIncomingData = data;
            pendingIncomingType = type;
            return;
        }
        String b64 = Base64.encodeToString(data.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        webView.evaluateJavascript("if(window.handleIncomingFileOrLinkBase64){ window.handleIncomingFileOrLinkBase64('" + b64 + "', '" + type + "'); }", null);
    }

    public class WebAppInterface {
        @JavascriptInterface
        public String getVpsPingUrl() {
            return vpsBaseUrl + vpsPingPath;
        }
        @JavascriptInterface
        public void fetchInfo(String subId) {
            currentSubId = subId;
            fetchSubscriptionInfo(subId, true);
        }

        @JavascriptInterface
        public void fetchInfoSilent(String subId) {
            currentSubId = subId;
            fetchSubscriptionInfo(subId, false);
        }

        @JavascriptInterface
        public void checkForUpdatesManual() {
            checkForUpdates();
        }

        @JavascriptInterface
        public void startUpdateDownload(String downloadUrl) {
            downloadAndInstallUpdate(downloadUrl);
        }

        @JavascriptInterface
        public int getVersionCode() {
            return BuildConfig.VERSION_CODE;
        }

        @JavascriptInterface
        public String getVersionName() {
            return BuildConfig.VERSION_NAME;
        }

        @JavascriptInterface
        public String getClipboardText() {
            try {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard != null && clipboard.hasPrimaryClip() && clipboard.getPrimaryClip().getItemCount() > 0) {
                    CharSequence text = clipboard.getPrimaryClip().getItemAt(0).getText();
                    return text != null ? text.toString() : "";
                }
            } catch (Exception ignored) {}
            return "";
        }

        @JavascriptInterface
        public void syncVpnConfig(String config) {
            try {
                getSharedPreferences(NishuVpnTileService.PREFS_NAME, MODE_PRIVATE)
                    .edit()
                    .putString(NishuVpnTileService.KEY_SAVED_CONFIG, config != null ? config : "")
                    .apply();
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public void startVpn(String config) {
            syncVpnConfig(config);
            runOnUiThread(() -> {
                try {
                    String cleanConfig = config.replaceAll("([?&])flow=none(&|$)", "$1").replaceAll("\\?&", "?").replaceAll("[?&]$", "");
                    cleanConfig = cleanConfig.replaceAll("\"flow\"\\s*:\\s*\"none\"\\s*,?", "");
                    V2rayController.startV2ray(MainActivity.this, "Nishu Store VIP", cleanConfig, null);
                } catch (Exception e) {
                    mainHandler.post(() -> {
                        webView.evaluateJavascript("if(window.onVpnStateChanged){ window.onVpnStateChanged('ERROR', '" + e.getMessage() + "'); }", null);
                    });
                }
            });
        }

        @JavascriptInterface
        public void stopVpn() {
            runOnUiThread(() -> {
                try {
                    V2rayController.stopV2ray(MainActivity.this);
                } catch (Exception ignored) {}
                lastVpnState = "DISCONNECTED";
                webView.evaluateJavascript("if(window.onVpnStateChanged){ window.onVpnStateChanged('DISCONNECTED', ''); }", null);
            });
        }

        @JavascriptInterface
        public boolean isVpnRunning() {
            return V2rayController.getConnectionState() == V2rayConstants.CONNECTION_STATES.CONNECTED;
        }

        @JavascriptInterface
        public void openFilePicker() {
            runOnUiThread(() -> {
                try {
                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.setType("*/*");
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(Intent.createChooser(intent, "Select .nishu Config"), REQ_CODE_PICK_CONFIG);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Unable to open file picker", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void shareNishuFile(String fileName, String fileContent) {
            try {
                if (fileName == null || fileName.trim().isEmpty()) fileName = "Nishu_VIP";
                if (!fileName.endsWith(".nishu")) fileName += ".nishu";
                File shareDir = new File(getCacheDir(), "shared_configs");
                if (!shareDir.exists()) shareDir.mkdirs();
                File file = new File(shareDir, fileName);
                try (FileOutputStream fos = new FileOutputStream(file)) {
                    fos.write(fileContent.getBytes(StandardCharsets.UTF_8));
                }
                Uri fileUri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".provider", file);
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("application/octet-stream");
                shareIntent.putExtra(Intent.EXTRA_STREAM, fileUri);
                shareIntent.putExtra(Intent.EXTRA_SUBJECT, fileName);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(shareIntent, "Share Nishu Config"));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Error sharing: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }

        private byte[] getAesKey(String password) {
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                String combined = APP_MASTER_KEY + ":" + (password != null ? password : "");
                return md.digest(combined.getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        private String getSha256Hex(String input) {
            if (input == null || input.isEmpty()) return "";
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                for (byte b : hash) {
                    sb.append(String.format("%02x", b));
                }
                return sb.toString();
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public String encryptConfig(String rawUri, String password, String note, String remark, long expiresAt) {
            try {
                if (rawUri == null || rawUri.trim().isEmpty()) {
                    return new JSONObject().put("status", "ERROR").put("message", "URI is empty").toString();
                }
                byte[] keyBytes = getAesKey(password);
                SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");

                byte[] iv = new byte[12];
                new SecureRandom().nextBytes(iv);
                GCMParameterSpec gcmSpec = new GCMParameterSpec(128, iv);

                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec);
                byte[] cipherBytes = cipher.doFinal(rawUri.getBytes(StandardCharsets.UTF_8));

                boolean hasPassword = password != null && !password.trim().isEmpty();
                String passwordHash = hasPassword ? getSha256Hex(password) : "";

                JSONObject json = new JSONObject();
                json.put("app", "NishuStore");
                json.put("v", 1);
                json.put("remark", remark != null ? remark : "Nishu Store VIP");
                json.put("note", note != null ? note : "");
                json.put("expiresAt", expiresAt);
                json.put("hasPassword", hasPassword);
                json.put("passwordHash", passwordHash);
                json.put("iv", Base64.encodeToString(iv, Base64.NO_WRAP));
                json.put("ciphertext", Base64.encodeToString(cipherBytes, Base64.NO_WRAP));

                JSONObject res = new JSONObject();
                res.put("status", "SUCCESS");
                res.put("lockedJson", json.toString());
                res.put("lockedLink", "nishu://lock/" + Base64.encodeToString(json.toString().getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
                return res.toString();
            } catch (Exception e) {
                try {
                    return new JSONObject().put("status", "ERROR").put("message", e.getMessage()).toString();
                } catch (Exception ex) {
                    return "{\"status\":\"ERROR\"}";
                }
            }
        }

        @JavascriptInterface
        public String decryptConfig(String lockedJson, String password) {
            try {
                if (lockedJson == null || lockedJson.trim().isEmpty()) {
                    return new JSONObject().put("status", "ERROR").put("message", "Data is empty").toString();
                }
                String cleanJson = lockedJson.trim();
                if (cleanJson.startsWith("nishu://lock/")) {
                    String b64 = cleanJson.substring("nishu://lock/".length()).trim();
                    cleanJson = new String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8);
                }

                JSONObject json = new JSONObject(cleanJson);
                if (!"NishuStore".equals(json.optString("app"))) {
                    return new JSONObject().put("status", "ERROR").put("message", "Not a valid Nishu Store config").toString();
                }

                String remark = json.optString("remark", "Nishu Store VIP");
                String note = json.optString("note", "");
                long expiresAt = json.optLong("expiresAt", 0);
                boolean hasPassword = json.optBoolean("hasPassword", false);
                String passwordHash = json.optString("passwordHash", "");

                if (expiresAt > 0 && System.currentTimeMillis() > expiresAt) {
                    return new JSONObject()
                        .put("status", "EXPIRED")
                        .put("message", "This configuration has expired")
                        .put("remark", remark)
                        .put("note", note)
                        .toString();
                }

                if (hasPassword) {
                    if (password == null || password.isEmpty() || !getSha256Hex(password).equalsIgnoreCase(passwordHash)) {
                        return new JSONObject()
                            .put("status", "PASSWORD_REQUIRED")
                            .put("remark", remark)
                            .put("note", note)
                            .toString();
                    }
                }

                byte[] keyBytes = getAesKey(password);
                SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");
                byte[] iv = Base64.decode(json.getString("iv"), Base64.DEFAULT);
                byte[] cipherBytes = Base64.decode(json.getString("ciphertext"), Base64.DEFAULT);

                GCMParameterSpec gcmSpec = new GCMParameterSpec(128, iv);
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec);
                byte[] plainBytes = cipher.doFinal(cipherBytes);
                String rawUri = new String(plainBytes, StandardCharsets.UTF_8);

                JSONObject res = new JSONObject();
                res.put("status", "SUCCESS");
                res.put("rawUri", rawUri);
                res.put("remark", remark);
                res.put("note", note);
                res.put("expiresAt", expiresAt);
                res.put("isLocked", true);
                return res.toString();
            } catch (Exception e) {
                try {
                    return new JSONObject().put("status", "ERROR").put("message", "Decryption failed: " + e.getMessage()).toString();
                } catch (Exception ex) {
                    return "{\"status\":\"ERROR\"}";
                }
            }
        }
    }

    private void loadCachedVpsConfig() {
        SharedPreferences prefs = getSharedPreferences("NishuVpsConfig", MODE_PRIVATE);
        vpsBaseUrl = prefs.getString("baseUrl", vpsBaseUrl);
        vpsSubPath = prefs.getString("subPath", vpsSubPath);
        vpsPingPath = prefs.getString("pingPath", vpsPingPath);
    }

    private void fetchRemoteVpsConfig() {
        new Thread(() -> {
            try {
                URL url = new URL(VPS_CONFIG_URL + "?t=" + System.currentTimeMillis());
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "NishuStore-Android/" + BuildConfig.VERSION_NAME);
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);

                if (conn.getResponseCode() == 200) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = in.readLine()) != null) {
                        sb.append(line);
                    }
                    in.close();

                    JSONObject json = new JSONObject(sb.toString());
                    String newBase = json.optString("baseUrl", "").trim();
                    String newSub = json.optString("subPath", "").trim();
                    String newPing = json.optString("pingPath", "").trim();

                    if (!newBase.isEmpty()) vpsBaseUrl = newBase;
                    if (!newSub.isEmpty()) vpsSubPath = newSub;
                    if (!newPing.isEmpty()) vpsPingPath = newPing;

                    getSharedPreferences("NishuVpsConfig", MODE_PRIVATE).edit()
                        .putString("baseUrl", vpsBaseUrl)
                        .putString("subPath", vpsSubPath)
                        .putString("pingPath", vpsPingPath)
                        .apply();
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void scheduleBackgroundSync() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                android.app.job.JobScheduler js = (android.app.job.JobScheduler) getSystemService(JOB_SCHEDULER_SERVICE);
                if (js != null) {
                    android.app.job.JobInfo job = new android.app.job.JobInfo.Builder(
                        2026,
                        new ComponentName(this, NishuUpdateJobService.class)
                    )
                    .setRequiredNetworkType(android.app.job.JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(15 * 60 * 1000L)
                    .setPersisted(true)
                    .build();
                    js.schedule(job);
                }
            }
        } catch (Exception ignored) {}
    }

    private void fetchRemotePortalUi() {
        new Thread(() -> {
            try {
                URL url = new URL(PORTAL_OTA_URL + "?t=" + System.currentTimeMillis());
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "NishuStore-Android/" + BuildConfig.VERSION_NAME);
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(12000);

                if (conn.getResponseCode() == 200) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = in.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                    in.close();

                    String html = sb.toString();
                    if (html.contains("<html") && html.contains("</html>") && html.length() > 1024) {
                        File tmpFile = new File(getFilesDir(), "portal_ota.tmp");
                        File targetFile = new File(getFilesDir(), "portal_ota.html");
                        java.io.FileOutputStream fos = new java.io.FileOutputStream(tmpFile);
                        fos.write(html.getBytes("UTF-8"));
                        fos.close();
                        tmpFile.renameTo(targetFile);
                    }
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void checkForUpdates() {
        new Thread(() -> {
            try {
                URL url = new URL(UPDATE_CHECK_URL + "?t=" + System.currentTimeMillis());
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "NishuStore-Android/" + BuildConfig.VERSION_NAME);
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);

                if (conn.getResponseCode() == 200) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = in.readLine()) != null) {
                        sb.append(line);
                    }
                    in.close();

                    String jsonStr = sb.toString().trim();
                    if (jsonStr.startsWith("\uFEFF")) {
                        jsonStr = jsonStr.substring(1).trim();
                    }

                    JSONObject json = new JSONObject(jsonStr);
                    int remoteVersionCode = json.optInt("versionCode", 0);
                    String remoteVersionName = json.optString("versionName", "");
                    String downloadUrl = json.optString("url", "");
                    String changelog = json.optString("changelog", "Bug fixes and performance improvements.");

                    if (remoteVersionCode > BuildConfig.VERSION_CODE && !downloadUrl.isEmpty()) {
                        JSONObject payload = new JSONObject();
                        payload.put("versionCode", remoteVersionCode);
                        payload.put("versionName", remoteVersionName);
                        payload.put("downloadUrl", downloadUrl);
                        payload.put("changelog", changelog);
                        payload.put("currentVersion", BuildConfig.VERSION_NAME);

                        String escapedJson = payload.toString().replace("'", "\\'");
                        mainHandler.post(() -> {
                            webView.evaluateJavascript("if(window.showUpdateModal){ window.showUpdateModal('" + escapedJson + "'); }", null);
                        });
                    }
                }
            } catch (Exception ignored) {
                // Background update check should fail silently without interrupting normal user flow
            }
        }).start();
    }

    private void downloadAndInstallUpdate(String downloadUrl) {
        new Thread(() -> {
            try {
                URL url = new URL(downloadUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);
                conn.connect();

                int fileLength = conn.getContentLength();
                File downloadDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (downloadDir == null) downloadDir = getFilesDir();
                File apkFile = new File(downloadDir, "update.apk");

                InputStream input = conn.getInputStream();
                FileOutputStream output = new FileOutputStream(apkFile);

                byte[] data = new byte[4096];
                long total = 0;
                int count;
                long lastProgressTime = 0;

                while ((count = input.read(data)) != -1) {
                    total += count;
                    output.write(data, 0, count);

                    long now = System.currentTimeMillis();
                    if (fileLength > 0 && (now - lastProgressTime > 150)) {
                        lastProgressTime = now;
                        int progress = (int) (total * 100 / fileLength);
                        mainHandler.post(() -> {
                            webView.evaluateJavascript("if(window.updateDownloadProgress){ window.updateDownloadProgress(" + progress + "); }", null);
                        });
                    }
                }

                output.flush();
                output.close();
                input.close();

                mainHandler.post(() -> {
                    webView.evaluateJavascript("if(window.updateDownloadProgress){ window.updateDownloadProgress(100); }", null);
                    triggerApkInstall(apkFile);
                });

            } catch (Exception e) {
                mainHandler.post(() -> {
                    webView.evaluateJavascript("if(window.onUpdateDownloadError){ window.onUpdateDownloadError('Download failed: " + e.getMessage() + "'); }", null);
                });
            }
        }).start();
    }

    private void triggerApkInstall(File apkFile) {
        try {
            if (!apkFile.exists()) return;
            pendingInstallApk = apkFile;

            // Android 8.0+ Unknown sources check
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!getPackageManager().canRequestPackageInstalls()) {
                    Intent manageIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                    manageIntent.setData(Uri.parse("package:" + getPackageName()));
                    startActivityForResult(manageIntent, REQ_CODE_UNKNOWN_SOURCE);
                    return;
                }
            }

            Uri apkUri = FileProvider.getUriForFile(
                MainActivity.this,
                getPackageName() + ".provider",
                apkFile
            );

            Intent installIntent = new Intent(Intent.ACTION_VIEW);
            installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            installIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(installIntent);
        } catch (Exception e) {
            webView.evaluateJavascript("alert('Failed to start package installer: " + e.getMessage() + "');", null);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 100 && resultCode == RESULT_OK) {
            V2rayController.startTunnel(this);
        } else if (requestCode == REQ_CODE_UNKNOWN_SOURCE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (getPackageManager().canRequestPackageInstalls() && pendingInstallApk != null) {
                    triggerApkInstall(pendingInstallApk);
                }
            }
        } else if (requestCode == REQ_CODE_PICK_CONFIG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri pickedUri = data.getData();
            new Thread(() -> {
                try (InputStream is = getContentResolver().openInputStream(pickedUri);
                     BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                    String content = sb.toString().trim();
                    mainHandler.post(() -> deliverFileOrLinkToWeb(content, "file"));
                } catch (Exception e) {
                    mainHandler.post(() -> Toast.makeText(MainActivity.this, "Failed to read config file", Toast.LENGTH_SHORT).show());
                }
            }).start();
        }
    }

    private void fetchSubscriptionInfo(String subId, final boolean showSpinner) {
        if (showSpinner) {
            mainHandler.post(() -> swipeRefresh.setRefreshing(true));
        }
        new Thread(() -> {
            try {
                TrustManager[] trustAllCerts = new TrustManager[]{
                    new X509TrustManager() {
                        public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                        public void checkClientTrusted(X509Certificate[] certs, String authType) {}
                        public void checkServerTrusted(X509Certificate[] certs, String authType) {}
                    }
                };

                SSLContext sc = SSLContext.getInstance("TLS");
                sc.init(null, trustAllCerts, new SecureRandom());
                HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
                HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);

                String cleanBase = vpsBaseUrl.endsWith("/") ? vpsBaseUrl.substring(0, vpsBaseUrl.length() - 1) : vpsBaseUrl;
                String cleanSub = vpsSubPath.replaceAll("^/+|/+$", "");
                URL url = new URL(cleanBase + "/" + cleanSub + "/" + subId + "?format=info");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 NishuStoreApp/" + BuildConfig.VERSION_NAME);
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);

                int code = conn.getResponseCode();
                if (code == 200) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = in.readLine()) != null) {
                        response.append(line);
                    }
                    in.close();

                    String json = response.toString().replace("'", "\\'");
                    mainHandler.post(() -> {
                        if (showSpinner) swipeRefresh.setRefreshing(false);
                        webView.evaluateJavascript("window.updateData('" + json + "')", null);
                    });
                } else {
                    mainHandler.post(() -> {
                        if (showSpinner) {
                            swipeRefresh.setRefreshing(false);
                            webView.evaluateJavascript("window.showError('Client not found or server error (" + code + ")')", null);
                        }
                    });
                }
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (showSpinner) {
                        swipeRefresh.setRefreshing(false);
                        webView.evaluateJavascript("window.showError('Connection error: " + e.getMessage() + "')", null);
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (v2rayBroadCastReceiver != null) {
            try {
                unregisterReceiver(v2rayBroadCastReceiver);
            } catch (Exception ignored) {}
        }
    }
}
