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

    private final String DEFAULT_URL =
            "https://icefishingpredictornative-rrgbbazv.back4.app";

    private String serverUrl;
    private LinearLayout root;

    private TextView serverStatus;
    private TextView lastResult;
    private TextView prediction;
    private TextView history;
    private TextView accuracy;
    private TextView updatedAt;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final Runnable autoRefresh = new Runnable() {
        @Override
        public void run() {
            loadDashboard();
            handler.postDelayed(this, 15000);
        }
    };

    private final int bg = Color.rgb(5, 17, 32);
    private final int cardBg = Color.rgb(13, 31, 50);
    private final int blue = Color.rgb(91, 220, 255);
    private final int white = Color.WHITE;
    private final int muted = Color.rgb(160, 184, 202);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        serverUrl = getPreferences(0)
                .getString("server_url", DEFAULT_URL);

        buildDashboard();
        loadDashboard();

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

        TextView brand = text(
                "❄  LAEEQ FIXER",
                27,
                blue,
                true
        );

        brand.setGravity(Gravity.CENTER);
        root.addView(brand, params(-1, -2));

        TextView subtitle = text(
                "ICE FISHING  •  LIVE PREDICTOR",
                11,
                muted,
                true
        );

        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(5), 0, dp(18));
        root.addView(subtitle);

        root.addView(new IceArt(this), params(-1, dp(145)));

        TextView welcome = text(
                "LIVE CONTROL CENTER",
                18,
                white,
                true
        );

        welcome.setPadding(0, dp(20), 0, dp(12));
        root.addView(welcome);

        serverStatus = addCard(
                "SERVER CONNECTION",
                "Connecting to server..."
        );

        lastResult = addCard(
                "LAST RESULT",
                "Waiting for data..."
        );

        prediction = addCard(
                "NEXT ROUND SIGNAL",
                "Checking available data..."
        );

        history = addCard(
                "RECENT HISTORY",
                "Loading results..."
        );

        accuracy = addCard(
                "PREDICTION ACCURACY",
                "Loading prediction statistics..."
        );

        updatedAt = text(
                "Last update: --",
                11,
                muted,
                false
        );

        updatedAt.setGravity(Gravity.CENTER);
        updatedAt.setPadding(0, dp(15), 0, dp(10));
        root.addView(updatedAt);

        Button refresh = button("↻  REFRESH NOW");
        root.addView(refresh, params(-1, dp(48)));
        refresh.setOnClickListener(v -> loadDashboard());

        Button settings = button("⚙  SERVER SETTINGS");

        LinearLayout.LayoutParams settingParams =
                params(-1, dp(48));

        settingParams.topMargin = dp(10);
        root.addView(settings, settingParams);
        settings.setOnClickListener(v -> showSettings());

        Button floating = button("◉  FLOATING WINDOW");

        LinearLayout.LayoutParams floatingParams =
                params(-1, dp(48));

        floatingParams.topMargin = dp(10);
        root.addView(floating, floatingParams);

        floating.setOnClickListener(v -> startFloatingWindow());

        TextView footer = text(
                "LAEEQ FIXER  •  VERSION 1.0",
                10,
                muted,
                true
        );

        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(22), 0, dp(5));
        root.addView(footer);
    }

    private TextView addCard(String title, String value) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);

        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.setBackground(background(cardBg, 18));

        LinearLayout.LayoutParams cardParams =
                params(-1, -2);

        cardParams.bottomMargin = dp(12);
        root.addView(card, cardParams);

        TextView heading = text(title, 12, blue, true);
        card.addView(heading);

        TextView content = text(value, 17, white, true);
        content.setPadding(0, dp(10), 0, 0);
        card.addView(content);

        return content;
    }

    private void loadDashboard() {

        new Thread(() -> {

            JSONObject health = request("/health");

            JSONObject hist = request(
                    "/api/history?source=lynx_metrics&limit=8"
            );

            JSONObject pred = request("/api/prediction");

            JSONObject stats = request(
                    "/api/prediction/stats"
            );

            runOnUiThread(() -> {

                if (health != null &&
                        health.optBoolean("success", false)) {

                    String db = health.optString(
                            "database",
                            "unknown"
                    );

                    if ("connected".equalsIgnoreCase(db)) {
                        serverStatus.setText(
                                "● ONLINE  |  Database connected"
                        );
                        serverStatus.setTextColor(
                                Color.rgb(83, 230, 155)
                        );
                    } else {
                        serverStatus.setText(
                                "● SERVER ONLINE  |  Database " + db
                        );
                        serverStatus.setTextColor(
                                Color.rgb(255, 190, 90)
                        );
                    }

                } else {
                    serverStatus.setText(
                            "● OFFLINE  |  Connection unavailable"
                    );
                    serverStatus.setTextColor(
                            Color.rgb(255, 100, 100)
                    );
                }

                updateLastResult(hist);
                updateHistory(hist);
                updatePrediction(pred);
                updateAccuracy(stats);

                updatedAt.setText(
                        "Last update: " +
                        android.text.format.DateFormat.format(
                                "hh:mm:ss a",
                                System.currentTimeMillis()
                        )
                );
            });

        }).start();
    }

    private JSONObject request(String path) {

        HttpURLConnection connection = null;

        try {

            URL url = new URL(
                    serverUrl.replaceAll("/+$", "") + path
            );

            connection =
                    (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);

            connection.setRequestProperty(
                    "Accept",
                    "application/json"
            );

            BufferedReader reader =
                    new BufferedReader(
                            new InputStreamReader(
                                    connection.getInputStream()
                            )
                    );

            StringBuilder response = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                response.append(line);
            }

            reader.close();

            return new JSONObject(response.toString());

        } catch (Exception e) {
            return null;

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void updateLastResult(JSONObject data) {

        JSONArray array = findArray(data);

        if (array == null || array.length() == 0) {
            lastResult.setText("No results available");
            return;
        }

        JSONObject item = array.optJSONObject(0);

        if (item == null) {
            lastResult.setText("Result data unavailable");
            return;
        }

        lastResult.setText(getCategory(item));
    }

    private void updateHistory(JSONObject data) {

        JSONArray array = findArray(data);

        if (array == null || array.length() == 0) {
            history.setText("No history available");
            return;
        }

        StringBuilder output = new StringBuilder();

        for (int i = 0; i < array.length(); i++) {

            JSONObject item = array.optJSONObject(i);

            if (item != null) {

                if (output.length() > 0) {
                    output.append("\n");
                }

                output.append("• ").append(getCategory(item));
            }
        }

        history.setText(output.toString());
    }

    private void updatePrediction(JSONObject data) {

        if (data == null ||
                !data.optBoolean("success", false)) {

            prediction.setText(
                    "Prediction service unavailable"
            );
            return;
        }

        String signal = data.optString(
                "signal",
                "insufficient_data"
        );

        String suggested = data.optString(
                "suggestion",
                ""
        );

        String latest = data.optString(
                "latestCategory",
                ""
        );

        int samples = data.optInt("sampleSize", 0);
        int transitions = data.optInt("transitionSamples", 0);

        StringBuilder output = new StringBuilder();

        output.append("SIGNAL: ")
                .append(signal.replace("_", " ").toUpperCase());

        if (!latest.isEmpty() && !"null".equals(latest)) {
            output.append("\nLatest result: ")
                    .append(latest.replace("_", " "));
        }

        if (!suggested.isEmpty() && !"null".equals(suggested)) {
            output.append("\n\nHistorical indicator: ")
                    .append(suggested.replace("_", " "));
        } else {
            output.append("\n\nNo reliable indicator available yet.");
        }

        output.append("\n\nSample size: ").append(samples);
        output.append("\nTransition samples: ").append(transitions);
        output.append("\n\nHistorical statistics only.");
        output.append("\nNo result is guaranteed.");

        prediction.setText(output.toString());
    }

    private void updateAccuracy(JSONObject data) {

        if (data == null ||
                !data.optBoolean("success", false)) {

            accuracy.setText("Accuracy data unavailable");
            return;
        }

        int total = data.optInt("total", 0);
        int correct = data.optInt("correct", 0);
        int wrong = data.optInt("wrong", 0);
        int pending = data.optInt("pending", 0);
        int evaluated = data.optInt("evaluated", 0);

        String accuracyValue;

        if (data.isNull("accuracy")) {
            accuracyValue = "Not available yet";
        } else {
            accuracyValue =
                    data.optDouble("accuracy", 0) + "%";
        }

        String output =
                "CORRECT: " + correct +
                "\nWRONG: " + wrong +
                "\nPENDING: " + pending +
                "\nTOTAL: " + total +
                "\nEVALUATED: " + evaluated +
                "\nACCURACY: " + accuracyValue;

        accuracy.setText(output);
    }

    private JSONArray findArray(JSONObject data) {

        if (data == null) {
            return null;
        }

        String[] keys = {
                "data",
                "results",
                "history",
                "records"
        };

        for (String key : keys) {

            JSONArray array = data.optJSONArray(key);

            if (array != null) {
                return array;
            }
        }

        return null;
    }

    private String getCategory(JSONObject item) {

        String[] keys = {
                "category",
                "result",
                "type",
                "name"
        };

        for (String key : keys) {

            String value = item.optString(key, "");

            if (!value.isEmpty() && !"null".equals(value)) {
                return value.replace("_", " ");
            }
        }

        return "Unknown result";
    }

    private void showSettings() {

        EditText input = new EditText(this);

        input.setText(serverUrl);
        input.setSingleLine(true);
        input.setTextColor(white);
        input.setHintTextColor(muted);
        input.setHint("Enter server URL");

        LinearLayout box = new LinearLayout(this);

        box.setPadding(dp(20), dp(10), dp(20), dp(5));
        box.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Server Settings")
                .setMessage("Enter your Back4App server URL")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {

                    String value = input.getText()
                            .toString()
                            .trim();

                    if (value.startsWith("https://") ||
                            value.startsWith("http://")) {

                        serverUrl = value.replaceAll("/+$", "");

                        getPreferences(0)
                                .edit()
                                .putString("server_url", serverUrl)
                                .apply();

                        Toast.makeText(
                                this,
                                "Server URL saved",
                                Toast.LENGTH_SHORT
                        ).show();

                        loadDashboard();

                    } else {

                        Toast.makeText(
                                this,
                                "Enter a valid server URL",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                })
                .show();
    }

    private void startFloatingWindow() {

        if (android.os.Build.VERSION.SDK_INT >= 23 &&
                !Settings.canDrawOverlays(this)) {

            Intent permissionIntent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
            );

            startActivity(permissionIntent);

            Toast.makeText(
                    this,
                    "Allow display over other apps, then tap FLOATING WINDOW again",
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        try {

            Intent serviceIntent = new Intent(
                    this,
                    FloatingWindowService.class
            );

            serviceIntent.putExtra("server_url", serverUrl);

            startService(serviceIntent);

            Toast.makeText(
                    this,
                    "Floating window started",
                    Toast.LENGTH_SHORT
            ).show();

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "Could not start floating window: " + e.getMessage(),
                    Toast.LENGTH_LONG
            ).show();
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

    private TextView text(
            String value,
            int size,
            int color,
            boolean bold
    ) {

        TextView t = new TextView(this);

        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);

        if (bold) {
            t.setTypeface(null, Typeface.BOLD);
        }

        return t;
    }

    private GradientDrawable background(
            int color,
            int radius
    ) {

        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));

        return drawable;
    }

    private LinearLayout.LayoutParams params(
            int width,
            int height
    ) {

        return new LinearLayout.LayoutParams(width, height);
    }

    private int dp(int value) {

        return (int) (
                value *
                getResources().getDisplayMetrics().density
        );
    }

    @Override
    protected void onDestroy() {

        handler.removeCallbacks(autoRefresh);
        super.onDestroy();
    }

    private class IceArt extends View {

        private android.graphics.Paint paint =
                new android.graphics.Paint(3);

        IceArt(Activity activity) {
            super(activity);
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {

            super.onDraw(canvas);

            float w = getWidth();
            float h = getHeight();

            paint.setShader(
                    new android.graphics.LinearGradient(
                            0,
                            0,
                            w,
                            h,
                            new int[]{
                                    Color.rgb(10, 45, 75),
                                    Color.rgb(15, 105, 145),
                                    Color.rgb(5, 25, 48)
                            },
                            null,
                            android.graphics.Shader.TileMode.CLAMP
                    )
            );

            canvas.drawRoundRect(
                    0,
                    0,
                    w,
                    h,
                    dp(18),
                    dp(18),
                    paint
            );

            paint.setShader(null);
            paint.setColor(Color.rgb(150, 235, 255));
            paint.setStrokeWidth(dp(2));
            paint.setStyle(android.graphics.Paint.Style.STROKE);

            for (int i = 0; i < 5; i++) {

                float x = w * (0.15f + i * 0.17f);

                canvas.drawLine(
                        x,
                        h * 0.15f,
                        x,
                        h * 0.85f,
                        paint
                );

                canvas.drawCircle(
                        x,
                        h * 0.5f,
                        dp(5),
                        paint
                );
            }

            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setTextSize(dp(18));
            paint.setTypeface(Typeface.DEFAULT_BOLD);

            canvas.drawText(
                    "ICE FISHING",
                    w * 0.28f,
                    h * 0.55f,
                    paint
            );
        }
    }
}
    
