package com.henriqueramos.redemet;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String PREFS = "redemet_cache";
    private static final String CACHE_JSON = "json";
    private static final String CACHE_FETCHED = "fetched_wall";
    private static final String CACHE_BOOT = "fetched_boot";
    private static final long CACHE_TTL_MS = 3L * 60L * 60L * 1000L;
    private static final String DEFAULT_ENDPOINT = "https://api-redemet.decea.mil.br/produtos/radar/maxcappi";

    private WebView webView;
    private JSONObject appConfig;
    private int menuKeyCode = KeyEvent.KEYCODE_MENU;
    private String menuAction = "toggle_clean_mode";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    // 0 = Auto, 1 = zoom out, 2 = zoom in, 3 = Legend, 4 = map mode,
    // 5 = start city, 6 = Refresh.
    private int controlFocus = 0;
    private boolean mapNavigation;
    private boolean cleanMode;
    private final Runnable automaticRefresh = new Runnable() {
        @Override
        public void run() {
            int minutes = cache().getInt("auto_minutes", 0);
            if (minutes <= 0 || !pageReady) return;
            fetch(true);
            mainHandler.postDelayed(this, minutes * 60_000L);
        }
    };
    private volatile boolean pageReady;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        appConfig = loadConfig();
        menuKeyCode = appConfig.optInt("menu_keycode", KeyEvent.KEYCODE_MENU);
        menuAction = appConfig.optString("menu_action", "toggle_clean_mode");
        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(true);
        webView.setBackgroundColor(0xFF10151B);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                pageReady = true;
                showCachedData();
                cleanMode = cache().getBoolean("clean_mode", false);
                boolean startCity = cache().getBoolean("start_city_enabled", false);
                callPage("setAppConfig(" + jsString(appConfig.toString()) + ");setAutoMinutesDisplay(" + cache().getInt("auto_minutes", 0)
                        + ");setInitialFocus(" + startCity
                        + ");setCleanMode(" + cleanMode + ")");
                scheduleAutomaticRefresh();
                if (shouldFetch(false)) fetch(false);
            }
        });
        webView.addJavascriptInterface(new Bridge(), "Redemet");
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    private SharedPreferences cache() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private String currentBoot() {
        String boot = Settings.Global.getString(getContentResolver(), Settings.Global.BOOT_COUNT);
        return boot == null ? "unknown" : boot;
    }

    private boolean shouldFetch(boolean manual) {
        if (manual) return true;
        SharedPreferences prefs = cache();
        String json = prefs.getString(CACHE_JSON, "");
        if (json.isEmpty()) return true;
        long age = System.currentTimeMillis() - prefs.getLong(CACHE_FETCHED, 0L);
        boolean newBoot = !currentBoot().equals(prefs.getString(CACHE_BOOT, ""));
        return newBoot || age >= CACHE_TTL_MS;
    }

    private JSONObject loadConfig() {
        for (String name : new String[]{"config.json", "config.example.json"}) {
            try (InputStream input = getAssets().open(name);
                 BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                StringBuilder text = new StringBuilder();
                for (String line; (line = reader.readLine()) != null;) text.append(line);
                return new JSONObject(text.toString());
            } catch (IOException | JSONException ignored) {
                // Try the public example when the local developer config is absent.
            }
        }
        return new JSONObject();
    }

    private String apiUrl() {
        String endpoint = appConfig.optString("api_endpoint", DEFAULT_ENDPOINT);
        String area = appConfig.optString("area", "");
        int animation = appConfig.optInt("animation", 1);
        String key = appConfig.optString("api_key", "");
        return endpoint + "?area=" + area + "&anima=" + animation + "&api_key=" + key;
    }

    private static String jsString(String value) {
        return "JSON.parse('" + value.replace("\\", "\\\\").replace("'", "\\'") + "')";
    }

    private void showCachedData() {
        String json = cache().getString(CACHE_JSON, "");
        if (!json.isEmpty()) sendToPage(json, "Cache local");
    }

    private void fetch(boolean manual) {
        if (!pageReady) return;
        runOnUiThread(() -> callPage("setStatus('Atualizando REDEMET...')"));
        executor.execute(() -> {
            try {
                String json = request(apiUrl());
                JSONObject root = new JSONObject(json);
                if (!root.optBoolean("status", false)) throw new IOException("API retornou status falso");
                cache().edit()
                        .putString(CACHE_JSON, json)
                        .putLong(CACHE_FETCHED, System.currentTimeMillis())
                        .putString(CACHE_BOOT, currentBoot())
                        .apply();
                sendToPage(json, "Atualizado agora");
            } catch (IOException | JSONException error) {
                runOnUiThread(() -> callPage("setStatus('Falha na atualização; usando cache')"));
            }
        });
    }

    private void scheduleAutomaticRefresh() {
        mainHandler.removeCallbacks(automaticRefresh);
        int minutes = cache().getInt("auto_minutes", 0);
        if (minutes > 0) mainHandler.postDelayed(automaticRefresh, minutes * 60_000L);
    }

    private void sendToPage(String json, String status) {
        runOnUiThread(() -> {
            if (!pageReady) return;
            String safeJson = json.replace("\\", "\\\\").replace("'", "\\'");
            callPage("setRadarData(JSON.parse('" + safeJson + "'));setStatus('" + status + "')");
        });
    }

    private void callPage(String script) {
        webView.evaluateJavascript("javascript:" + script, null);
    }

    private static String request(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Accept", "application/json");
            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + code);
            StringBuilder result = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                for (String line; (line = reader.readLine()) != null;) result.append(line);
            }
            return result.toString();
        } finally {
            connection.disconnect();
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && webView != null) {
            String command = null;
            if (event.getKeyCode() == menuKeyCode && "toggle_clean_mode".equals(menuAction)) {
                cleanMode = !cleanMode;
                mapNavigation = cleanMode;
                cache().edit().putBoolean("clean_mode", cleanMode).apply();
                command = "setCleanMode(" + cleanMode + ")";
            } else switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    if (cleanMode) {
                        command = "setCleanMode(true)";
                    } else if (mapNavigation) {
                        mapNavigation = false;
                        command = "setMapMode(false);focusControl('mapMode')";
                    } else if (controlFocus == 0) command = "cycleAuto()";
                    else if (controlFocus == 1) command = "zoomMap(-1)";
                    else if (controlFocus == 2) command = "zoomMap(1)";
                    else if (controlFocus == 3) command = "toggleLegend()";
                    else if (controlFocus == 4) {
                        mapNavigation = true;
                        command = "setMapMode(true)";
                    }
                    else if (controlFocus == 5) command = "toggleStartFocus()";
                    else if (controlFocus == 6) command = "Redemet.refresh()";
                    else {
                        controlFocus = 0;
                        command = "focusControl('auto')";
                    }
                    break;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    if (cleanMode || mapNavigation) command = "panMap(-1,0)";
                    else {
                        controlFocus = Math.max(0, controlFocus - 1);
                        command = focusCommand();
                    }
                    break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (cleanMode || mapNavigation) command = "panMap(1,0)";
                    else {
                    controlFocus = Math.min(6, controlFocus + 1);
                        command = focusCommand();
                    }
                    break;
                case KeyEvent.KEYCODE_DPAD_UP:
                    if (cleanMode || mapNavigation) command = "panMap(0,-1)";
                    break;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (cleanMode || mapNavigation) command = "panMap(0,1)";
                    break;
                default:
                    break;
            }
            if (command != null) {
                callPage(command);
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private String focusCommand() {
        switch (controlFocus) {
            case 0: return "focusControl('auto')";
            case 1: return "focusControl('zoomOut')";
            case 2: return "focusControl('zoomIn')";
            case 3: return "focusControl('legendButton')";
            case 4: return "focusControl('mapMode')";
            case 5: return "focusControl('startFocus')";
            default: return "focusControl('refresh')";
        }
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        executor.shutdownNow();
        if (webView != null) webView.destroy();
        super.onDestroy();
    }

    public final class Bridge {
        @JavascriptInterface
        public void refresh() {
            fetch(true);
        }

        @JavascriptInterface
        public int getAutoMinutes() {
            return cache().getInt("auto_minutes", 0);
        }

        @JavascriptInterface
        public void setAutoMinutes(int minutes) {
            if (minutes != 0 && minutes != 1 && minutes != 5 && minutes != 10 && minutes != 30) return;
            cache().edit().putInt("auto_minutes", minutes).apply();
            runOnUiThread(() -> scheduleAutomaticRefresh());
        }

        @JavascriptInterface
        public void setStartCity(boolean enabled) {
            cache().edit().putBoolean("start_city_enabled", enabled).apply();
        }
    }
}
