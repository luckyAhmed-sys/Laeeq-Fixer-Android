package com.laeq.fixer;

import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class FloatingWindowService extends Service {

    // MainActivity supplies the current server URL when starting this service.
    private String SERVER = "https://YOUR-CURRENT-BACK4APP-URL.back4.app";

    private WindowManager windowManager;
    private View floatingButton;
    private View panel;

    private TextView predictionText;
    private TextView resultText;
    private TextView statusText;
    private TextView accuracyText;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean panelOpen = false;

    private WindowManager.LayoutParams buttonParams;
    private WindowManager.LayoutParams panelParams;

    private final int blue = Color.rgb(91, 220, 255);
    private final int white = Color.WHITE;
    private final int dark = Color.rgb(7, 23, 40);

    private final Runnable refreshTask = new Runnable() {
        @Override
        public void run() {
            loadData();
            handler.postDelayed(this, 15000);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createFloatingButton();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String suppliedUrl = intent.getStringExtra("server_url");
            if (suppliedUrl != null &&
                    (suppliedUrl.startsWith("https://") ||
                     suppliedUrl.startsWith("http://"))) {
                SERVER = suppliedUrl.replaceAll("/+$", "");
            }
        }

        handler.removeCallbacks(refreshTask);
        handler.post(refreshTask);
        return START_NOT_STICKY;
    }

    private int overlayType() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        }
        return WindowManager.LayoutParams.TYPE_PHONE;
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), Color.rgb(45, 115, 155));
        return drawable;
    }

    private TextView makeText(String value, int size, int color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setPadding(dp(10), dp(9), dp(10), dp(9));
        return text;
    }

    private void createFloatingButton() {
        TextView button = makeText("LF", 18, white);
        button.setGravity(Gravity.CENTER);
        button.setTypeface(null, Typeface.BOLD);
        button.setBackground(background(Color.rgb(0, 105, 170), 100));
        floatingButton = button;

        buttonParams = new WindowManager.LayoutParams(
                dp(58), dp(58), overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        buttonParams.gravity = Gravity.TOP | Gravity.START;
        buttonParams.x = dp(15);
        buttonParams.y = dp(180);

        windowManager.addView(floatingButton, buttonParams);

        button.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;
            private boolean moved;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = buttonParams.x;
                        startY = buttonParams.y;
                        touchX = event.getRawX();
                        touchY = event.getRawY();
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - touchX);
                        int dy = (int) (event.getRawY() - touchY);
                        if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) {
                            moved = true;
                        }
                        buttonParams.x = startX + dx;
                        buttonParams.y = startY + dy;
                        windowManager.updateViewLayout(floatingButton, buttonParams);
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (!moved) togglePanel();
                        return true;
                }
                return false;
            }
        });
    }

    private void togglePanel() {
        if (panelOpen) closePanel();
        else openPanel();
    }

    private void openPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(12), dp(12), dp(12));
        box.setBackground(background(dark, 20));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView heading = makeText("❄  LAEEQ FIXER  ↕ DRAG", 18, blue);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);
        heading.setBackground(background(Color.rgb(12, 48, 72), 12));
        content.addView(heading);

        // Drag the panel by holding its heading and moving your finger.
        heading.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                if (panelParams == null || panel == null) return false;

                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = panelParams.x;
                        startY = panelParams.y;
                        touchX = event.getRawX();
                        touchY = event.getRawY();
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        panelParams.x = startX + (int) (event.getRawX() - touchX);
                        panelParams.y = startY + (int) (event.getRawY() - touchY);
                        try {
                            windowManager.updateViewLayout(panel, panelParams);
                        } catch (Exception ignored) { }
                        return true;

                    case MotionEvent.ACTION_UP:
                        savePanelPosition();
                        return true;
                }
                return true;
            }
        });

        statusText = makeText("Checking server...", 13, Color.YELLOW);
        content.addView(statusText);

        predictionText = makeText("NEXT ROUND SIGNAL: Loading...", 15, white);
        content.addView(predictionText);

        resultText = makeText("LAST RESULT: Loading...", 14, white);
        content.addView(resultText);

        accuracyText = makeText("PREDICTION ACCURACY: Loading...", 13, blue);
        content.addView(accuracyText);

        TextView refresh = makeText("↻  REFRESH NOW", 14, blue);
        refresh.setGravity(Gravity.CENTER);
        refresh.setTypeface(null, Typeface.BOLD);
        refresh.setOnClickListener(v -> loadData());
        content.addView(refresh);

        TextView minimize = makeText("MINIMIZE", 13, white);
        minimize.setGravity(Gravity.CENTER);
        minimize.setOnClickListener(v -> closePanel());
        content.addView(minimize);

        TextView close = makeText("CLOSE FLOATING WINDOW", 13, Color.RED);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(v -> stopSelf());
        content.addView(close);

        scroll.addView(content);
        box.addView(scroll);
        panel = box;

        panelParams = new WindowManager.LayoutParams(
                dp(290), dp(430), overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        panelParams.gravity = Gravity.TOP | Gravity.START;

        // Restore the last position, or use the original default position.
        SharedPreferences prefs = getSharedPreferences("floating_window", MODE_PRIVATE);
        panelParams.x = prefs.getInt("panel_x", dp(15));
        panelParams.y = prefs.getInt("panel_y", dp(250));

        windowManager.addView(panel, panelParams);
        panelOpen = true;
        loadData();
    }

    private void savePanelPosition() {
        if (panelParams == null) return;
        getSharedPreferences("floating_window", MODE_PRIVATE)
                .edit()
                .putInt("panel_x", panelParams.x)
                .putInt("panel_y", panelParams.y)
                .apply();
    }

    private void closePanel() {
        if (panel != null) {
            try {
                windowManager.removeView(panel);
            } catch (Exception ignored) { }
            panel = null;
        }
        panelOpen = false;
    }

    private void loadData() {
        new Thread(() -> {
            JSONObject health = request("/health");
            JSONObject prediction = request("/api/prediction");
            JSONObject history = request("/api/history?source=lynx_metrics&limit=1");
            JSONObject stats = request("/api/prediction/stats");

            String server = "● SERVER OFFLINE";
            int serverColor = Color.RED;

            if (health != null && health.optBoolean("success", false)) {
                String db = health.optString("database", "unknown");
                if ("connected".equalsIgnoreCase(db)) {
                    server = "● SERVER ONLINE | DATABASE CONNECTED";
                    serverColor = Color.rgb(83, 230, 155);
                } else {
                    server = "● SERVER ONLINE | DATABASE " + db;
                    serverColor = Color.YELLOW;
                }
            }

            String signal = "Waiting for signal";
            if (prediction != null && prediction.optBoolean("success", false)) {
                signal = prediction.optString("suggestion", "No qualified AI signal");
                if (signal.isEmpty() || "null".equals(signal)) {
                    signal = "No qualified AI signal";
                }

                // Include model identity and confidence when returned by LAEEQ AI.
                String model = prediction.optString("modelVersion", "");
                double confidence = prediction.optDouble("confidence", -1);
                double margin = prediction.optDouble("margin", -1);
                if (!model.isEmpty() && !"null".equals(model)) {
                    signal = model + "\n" + signal;
                }
                if (confidence >= 0) {
                    signal += "\nConfidence: " + String.format(java.util.Locale.US, "%.1f%%", confidence);
                }
                if (margin >= 0) {
                    signal += "\nMargin: " + String.format(java.util.Locale.US, "%.1f%%", margin);
                }

                JSONArray ranked = prediction.optJSONArray("ranked");
                if (ranked != null && ranked.length() > 0) {
                    StringBuilder probabilities = new StringBuilder("\n\nAI PROBABILITIES");
                    for (int i = 0; i < ranked.length(); i++) {
                        JSONObject row = ranked.optJSONObject(i);
                        if (row == null) continue;
                        String category = row.optString("category", row.optString("label", "Category"));
                        double probability = row.optDouble("probability", row.optDouble("probabilityPercent", -1));
                        probabilities.append("\n").append(category.replace("_", " "));
                        if (probability >= 0) probabilities.append(": ").append(String.format(java.util.Locale.US, "%.1f%%", probability));
                    }
                    signal += probabilities.toString();
                }

                signal += "\nSamples: " + prediction.optInt("sampleSize", 0)
                        + " | Training: " + prediction.optInt("trainingSamples", 0);
            }

            String last = "Not available";
            JSONArray data = findArray(history);
            if (data != null && data.length() > 0) {
                JSONObject item = data.optJSONObject(0);
                if (item != null) last = getCategory(item);
            }

            String accuracy = formatStats(stats);
            final String finalServer = server;
            final int finalServerColor = serverColor;
            final String finalSignal = signal;
            final String finalLast = last;
            final String finalAccuracy = accuracy;

            handler.post(() -> {
                if (statusText != null) {
                    statusText.setText(finalServer);
                    statusText.setTextColor(finalServerColor);
                }
                if (predictionText != null) {
                    predictionText.setText("LIVE AI PREDICTION:\n" + finalSignal.replace("_", " "));
                }
                if (resultText != null) {
                    resultText.setText("LAST RESULT:\n" + finalLast.replace("_", " "));
                }
                if (accuracyText != null) accuracyText.setText(finalAccuracy);
            });
        }).start();
    }

    private String formatStats(JSONObject data) {
        if (data == null || !data.optBoolean("success", false)) {
            return "PREDICTION PERFORMANCE:\nStatistics unavailable";
        }

        int total = data.optInt("total", 0);
        int correct = data.optInt("correct", 0);
        int wrong = data.optInt("wrong", 0);
        int pending = data.optInt("pending", 0);
        int evaluated = data.optInt("evaluated", 0);

        String accuracy = data.isNull("accuracy")
                ? "Not available yet"
                : data.optDouble("accuracy", 0) + "%";

        return "CUMULATIVE PREDICTION PERFORMANCE\n\n"
                + "CORRECT: " + correct + "\n"
                + "WRONG: " + wrong + "\n"
                + "PENDING: " + pending + "\n"
                + "TOTAL: " + total + "\n"
                + "EVALUATED: " + evaluated + "\n"
                + "ACCURACY: " + accuracy;
    }

    private JSONArray findArray(JSONObject data) {
        if (data == null) return null;
        String[] keys = {"data", "results", "history", "records"};
        for (String key : keys) {
            JSONArray array = data.optJSONArray(key);
            if (array != null) return array;
        }
        return null;
    }

    private String getCategory(JSONObject item) {
        String[] keys = {"category", "result", "type", "name"};
        for (String key : keys) {
            String value = item.optString(key, "");
            if (!value.isEmpty() && !"null".equals(value)) return value;
        }
        return "Unknown";
    }

    private JSONObject request(String path) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(SERVER.replaceAll("/+$", "") + path);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("Accept", "application/json");

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream())
            );
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) response.append(line);
            reader.close();
            return new JSONObject(response.toString());
        } catch (Exception e) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(refreshTask);
        closePanel();
        if (floatingButton != null) {
            try {
                windowManager.removeView(floatingButton);
            } catch (Exception ignored) { }
            floatingButton = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
