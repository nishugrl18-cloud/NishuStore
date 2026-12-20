package com.nishustore.app;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class NishuUpdateJobService extends JobService {
    private static final String VPS_CONFIG_URL = "https://raw.githubusercontent.com/nishugrl18-cloud/NishuStore/main/vps_config.json";
    private static final String PORTAL_OTA_URL = "https://raw.githubusercontent.com/nishugrl18-cloud/NishuStore/main/app/src/main/assets/portal.html";

    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try {
                fetchVpsConfig();
                fetchPortalUi();
            } catch (Exception ignored) {}
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    private void fetchVpsConfig() {
        try {
            URL url = new URL(VPS_CONFIG_URL + "?t=" + System.currentTimeMillis());
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            if (conn.getResponseCode() == 200) {
                BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) sb.append(line);
                in.close();
                JSONObject json = new JSONObject(sb.toString());
                SharedPreferences.Editor ed = getSharedPreferences("NishuVpsConfig", MODE_PRIVATE).edit();
                String b = json.optString("baseUrl", "").trim();
                String s = json.optString("subPath", "").trim();
                String p = json.optString("pingPath", "").trim();
                if (!b.isEmpty()) ed.putString("baseUrl", b);
                if (!s.isEmpty()) ed.putString("subPath", s);
                if (!p.isEmpty()) ed.putString("pingPath", p);
                ed.apply();
            }
        } catch (Exception ignored) {}
    }

    private void fetchPortalUi() {
        try {
            URL url = new URL(PORTAL_OTA_URL + "?t=" + System.currentTimeMillis());
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(12000);
            if (conn.getResponseCode() == 200) {
                BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) sb.append(line).append("\n");
                in.close();
                String html = sb.toString();
                if (html.contains("<html") && html.contains("</html>") && html.length() > 1024) {
                    File tmp = new File(getFilesDir(), "portal_ota.tmp");
                    File target = new File(getFilesDir(), "portal_ota.html");
                    FileOutputStream fos = new FileOutputStream(tmp);
                    fos.write(html.getBytes("UTF-8"));
                    fos.close();
                    tmp.renameTo(target);
                }
            }
        } catch (Exception ignored) {}
    }
}
