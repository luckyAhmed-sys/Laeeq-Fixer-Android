package com.laeq.fixer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends Activity {

    // Leave blank rather than using an expired Back4App temporary URL.
    // Enter the current server URL once in SERVER SETTINGS.
    private static final String DEFAULT_URL = "";

    private String serverUrl;
    private LinearLayout root;
    private TextView serverStatus, lastResult, prediction, history, accuracy, updatedAt;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile boolean loading = false;

    private final Runnable autoRefresh = new Runnable() {
        @Override public void run() {
            loadDashboard();
            handler.postDelayed(this, 15000);
        }
    };

    private final int bg = Color.rgb(5, 17, 32);
    private final int cardBg = Color.rgb(13, 31, 50);
    private final int blue = Color.rgb(91, 220, 255);
    private final int white = Color.WHITE;
    private final int muted = Color.rgb(160, 184, 202);

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        serverUrl = getPreferences(0).getString("server_url", DEFAULT_URL);
        buildDashboard();
        if (serverUrl == null || serverUrl.trim().isEmpty()) {
            serverStatus.setText("● SERVER URL REQUIRED  |  Open Server Settings");
            serverStatus.setTextColor(Color.rgb(255, 190, 90));
            prediction.setText("Enter your current Back4App URL in SERVER SETTINGS to connect LAEEQ AI 2.0.");
        } else {
            loadDashboard();
        }
        handler.postDelayed(autoRefresh, 15000);
    }

    private void buildDashboard() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(25));
        scroll.addView(root);
        setContentView(scroll);

        TextView brand = text("❄  LAEEQ FIXER", 27, blue, true);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand, params(-1, -2));

        TextView subtitle = text("ICE FISHING  •  LIVE AI PREDICTOR", 11, muted, true);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(5), 0, dp(18));
        root.addView(subtitle);
        root.addView(new IceArt(this), params(-1, dp(145)));

        TextView welcome = text("LIVE CONTROL CENTER", 18, white, true);
        welcome.setPadding(0, dp(20), 0, dp(12));
        root.addView(welcome);

        serverStatus = addCard("SERVER CONNECTION", "Connecting to server...");
        lastResult = addCard("LATEST RESULT", "Waiting for data...");
        prediction = addCard("LAEEQ AI 2.0 — NEXT ROUND SIGNAL", "Waiting for AI prediction...");
        history = addCard("RECENT RESULTS", "Loading...");
        accuracy = addCard("PREDICTION TRACKING — CUMULATIVE", "Loading tracking statistics...");

        updatedAt = text("Last update: --", 11, muted, false);
        updatedAt.setGravity(Gravity.CENTER);
        updatedAt.setPadding(0, dp(15), 0, dp(10));
        root.addView(updatedAt);

        Button refresh = button("↻  REFRESH NOW");
        root.addView(refresh, params(-1, dp(48)));
        refresh.setOnClickListener(v -> loadDashboard());

        Button settings = button("⚙  SERVER SETTINGS");
        LinearLayout.LayoutParams settingParams = params(-1, dp(48));
        settingParams.topMargin = dp(10);
        root.addView(settings, settingParams);
        settings.setOnClickListener(v -> showSettings());

        Button floating = button("◉  FLOATING WINDOW");
        LinearLayout.LayoutParams floatingParams = params(-1, dp(48));
        floatingParams.topMargin = dp(10);
        root.addView(floating, floatingParams);
        floating.setOnClickListener(v -> startFloatingWindow());

        TextView footer = text("LAEEQ FIXER  •  LAEEQ AI 2.0", 10, muted, true);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(22), 0, dp(5));
        root.addView(footer);
    }

    private TextView addCard(String title, String value) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.setBackground(background(cardBg, 18));
        LinearLayout.LayoutParams cp = params(-1, -2);
        cp.bottomMargin = dp(12);
        root.addView(card, cp);
        card.addView(text(title, 12, blue, true));
        TextView content = text(value, 16, white, true);
        content.setPadding(0, dp(10), 0, 0);
        card.addView(content);
        return content;
    }

    private void loadDashboard() {
        if (loading) return;
        if (serverUrl == null || serverUrl.trim().isEmpty()) {
            serverStatus.setText("● SERVER URL REQUIRED");
            serverStatus.setTextColor(Color.rgb(255, 190, 90));
            return;
        }
        loading = true;
        new Thread(() -> {
            JSONObject health = request("/health");
            JSONObject pred = request("/api/prediction");
            String source = pred == null ? "casino_scores" : pred.optString("source", "casino_scores");
            if (!"lynx_metrics".equals(source) && !"casino_scores".equals(source)) source = "casino_scores";
            JSONObject hist = request("/api/history?source=" + source + "&limit=8");
            JSONObject stats = request("/api/prediction/stats");

            runOnUiThread(() -> {
                loading = false;
                updateServer(health);
                updatePrediction(pred);
                updateLastResult(hist);
                updateHistory(hist);
                updateCumulativeStats(stats);
                updatedAt.setText("Last update: " + android.text.format.DateFormat.format("hh:mm:ss a", System.currentTimeMillis()));
            });
        }).start();
    }

    private JSONObject request(String path) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(serverUrl.replaceAll("/+$", "") + path);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("Accept", "application/json");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), "UTF-8"));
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

    private void updateServer(JSONObject data) {
        if (data != null && data.optBoolean("success", false)) {
            String db = data.optString("database", "unknown");
            if ("connected".equalsIgnoreCase(db)) {
                serverStatus.setText("● ONLINE  |  Database connected");
                serverStatus.setTextColor(Color.rgb(83, 230, 155));
            } else {
                serverStatus.setText("● SERVER ONLINE  |  Database " + db);
                serverStatus.setTextColor(Color.rgb(255, 190, 90));
            }
        } else {
            serverStatus.setText("● OFFLINE  |  Check URL or server");
            serverStatus.setTextColor(Color.rgb(255, 100, 100));
        }
    }

    private void updatePrediction(JSONObject data) {
        if (data == null || !data.optBoolean("success", false)) {
            prediction.setText("AI prediction unavailable.\nCheck server connection and database.");
            return;
        }

        String model = data.optString("modelVersion", data.optString("engine", "LAEEQ_AI_2.0"));
        String signal = data.optString("signal", "insufficient_data");
        String suggestion = data.optString("suggestion", "");
        String latest = data.optString("latestCategory", "");
        int samples = data.optInt("sampleSize", 0);
        int training = data.optInt("trainingSamples", 0);
        double confidence = data.optDouble("confidence", Double.NaN);
        double margin = data.optDouble("margin", Double.NaN);

        StringBuilder out = new StringBuilder();
        out.append("MODEL: ").append(model).append("\n");
        out.append("STATUS: ").append(signal.replace("_", " ").toUpperCase()).append("\n");
        if (!latest.isEmpty() && !"null".equals(latest)) out.append("LATEST: ").append(pretty(latest)).append("\n");

        if (!suggestion.isEmpty() && !"null".equals(suggestion)) {
            out.append("\nAI SUGGESTION: ").append(pretty(suggestion)).append("\n");
        } else {
            out.append("\nAI SUGGESTION: NO QUALIFIED SIGNAL\n");
        }

        if (!Double.isNaN(confidence)) out.append("Confidence: ").append(format(confidence)).append("%\n");
        if (!Double.isNaN(margin)) out.append("Top-two margin: ").append(format(margin)).append("%\n");
        out.append("History samples: ").append(samples).append("\n");
        out.append("Training samples: ").append(training).append("\n");

        JSONObject probabilities = data.optJSONObject("probabilities");
        JSONArray ranked = data.optJSONArray("ranked");
        out.append("\nCATEGORY PROBABILITIES\n");
        String[] categories = {"WHITE_LEAF", "GRAY_LEAF", "LIL_BLUES", "BIG_ORANGES", "HUGE_REDS"};
        for (String category : categories) {
            double value = Double.NaN;
            if (probabilities != null && probabilities.has(category)) {
                value = probabilities.optDouble(category, Double.NaN);
            }
            if (Double.isNaN(value) && ranked != null) {
                for (int i = 0; i < ranked.length(); i++) {
                    JSONObject row = ranked.optJSONObject(i);
                    if (row != null && category.equals(row.optString("category"))) {
                        value = row.optDouble("probability", Double.NaN);
                        break;
                    }
                }
            }
            out.append(pretty(category)).append(": ");
            out.append(Double.isNaN(value) ? "--" : format(value) + "%").append("\n");
        }

        String note = data.optString("note", "Experimental estimates only. No result is guaranteed.");
        if (!note.isEmpty() && !"null".equals(note)) out.append("\n").append(note);
        prediction.setText(out.toString());
    }

    private void updateLastResult(JSONObject data) {
        JSONArray array = findArray(data);
        if (array == null || array.length() == 0) {
            lastResult.setText("No results available for selected AI source");
            return;
        }
        JSONObject item = array.optJSONObject(0);
        lastResult.setText(item == null ? "Result data unavailable" : pretty(getCategory(item)));
    }

    private void updateHistory(JSONObject data) {
        JSONArray array = findArray(data);
        if (array == null || array.length() == 0) {
            history.setText("No recent results available");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.optJSONObject(i);
            if (item != null) {
                if (out.length() > 0) out.append("\n");
                out.append(i + 1).append(". ").append(pretty(getCategory(item)));
            }
        }
        history.setText(out.toString());
    }

    private void updateCumulativeStats(JSONObject data) {
        if (data == null || !data.optBoolean("success", false)) {
            accuracy.setText("Cumulative tracking statistics unavailable.");
            return;
        }
        int total = data.optInt("total", 0);
        int correct = data.optInt("correct", 0);
        int wrong = data.optInt("wrong", 0);
        int pending = data.optInt("pending", 0);
        int evaluated = data.optInt("evaluated", correct + wrong);
        String acc = data.isNull("accuracy") ? "Not available" : format(data.optDouble("accuracy", 0)) + "%";

        accuracy.setText("Correct: " + correct +
                "\nWrong: " + wrong +
                "\nPending: " + pending +
                "\nTotal: " + total +
                "\nEvaluated: " + evaluated +
                "\nCumulative accuracy: " + acc +
                "\n\nIMPORTANT: These are all-time server totals, NOT the new 60-minute test result. The 60-minute test must be assessed separately.");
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
        return "Unknown result";
    }

    private String pretty(String value) {
        return value == null ? "" : value.replace("_", " ").replace("WHITE LEAF", "WHITE LEAF")
                .replace("GRAY LEAF", "GRAY LEAF");
    }

    private String format(double value) {
        return String.format(java.util.Locale.US, "%.2f", value);
    }

    private void showSettings() {
        EditText input = new EditText(this);
        input.setText(serverUrl);
        input.setSingleLine(true);
        input.setTextColor(white);
        input.setHintTextColor(muted);
        input.setHint("https://your-current-app.back4.app");

        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(10), dp(20), dp(5));
        box.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Server Settings")
                .setMessage("Paste your current Back4App server URL (temporary URLs can expire).")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String value = input.getText().toString().trim().replaceAll("/+$", "");
                    if (value.startsWith("https://") || value.startsWith("http://")) {
                        serverUrl = value;
                        getPreferences(0).edit().putString("server_url", serverUrl).apply();
                        Toast.makeText(this, "Server URL saved", Toast.LENGTH_SHORT).show();
                        loadDashboard();
                    } else {
                        Toast.makeText(this, "Enter a valid URL starting with https://", Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void startFloatingWindow() {
        if (serverUrl == null || serverUrl.trim().isEmpty()) {
            showSettings();
            Toast.makeText(this, "First enter your current server URL", Toast.LENGTH_LONG).show();
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Intent permissionIntent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(permissionIntent);
            Toast.makeText(this, "Allow display over other apps, then tap FLOATING WINDOW again", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            Intent serviceIntent = new Intent(this, FloatingWindowService.class);
            serviceIntent.putExtra("server_url", serverUrl);
            startService(serviceIntent);
            Toast.makeText(this, "Floating window started", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not start floating window: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.rgb(5, 25, 40));
        b.setTextSize(13);
        b.setTypeface(null, Typeface.BOLD);
        b.setBackground(background(blue, 14));
        return b;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(autoRefresh);
        super.onDestroy();
    }

    private class IceArt extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(3);
        IceArt(Activity activity) { super(activity); }

        @Override protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            paint.setShader(new android.graphics.LinearGradient(0, 0, w, h,
                    new int[]{Color.rgb(10, 45, 75), Color.rgb(15, 105, 145), Color.rgb(5, 25, 48)},
                    null, android.graphics.Shader.TileMode.CLAMP));
            canvas.drawRoundRect(0, 0, w, h, dp(18), dp(18), paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(150, 235, 255));
            paint.setStrokeWidth(dp(2));
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            for (int i = 0; i < 5; i++) {
                float x = w * (0.15f + i * 0.17f);
                canvas.drawLine(x, h * 0.15f, x, h * 0.85f, paint);
                canvas.drawCircle(x, h * 0.5f, dp(5), paint);
            }
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setTextSize(dp(18));
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            canvas.drawText("ICE FISHING", w * 0.28f, h * 0.55f, paint);
        }
    }
}

