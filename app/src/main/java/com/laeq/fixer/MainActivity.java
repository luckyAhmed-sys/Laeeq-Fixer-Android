package com.laeq.fixer;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.Color;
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
            "https://icefishingpredictornative-rqf026rt.back4.app";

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

    private int bg = Color.rgb(5, 17, 32);
    private int cardBg = Color.rgb(13, 31, 50);
    private int blue = Color.rgb(91, 220, 255);
    private int white = Color.WHITE;
    private int muted = Color.rgb(160, 184, 202);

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
        root.setPadding(
                dp(18),
                dp(20),
                dp(18),
                dp(25)
        );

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

        root.addView(
                new IceArt(this),
                params(-1, dp(145))
        );

        TextView welcome = text(
                "LIVE CONTROL CENTER",
                18,
                white,
                true
        );

        welcome.setPadding(
                0,
                dp(20),
                0,
                dp(12)
        );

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
                "Tracking not available yet"
        );

        updatedAt = text(
                "Last update: --",
                11,
                muted,
                false
        );

        updatedAt.setGravity(Gravity.CENTER);
        updatedAt.setPadding(
                0,
                dp(15),
                0,
                dp(10)
        );

        root.addView(updatedAt);

        Button refresh = button("↻  REFRESH NOW");

        root.addView(
                refresh,
                params(-1, dp(48))
        );

        refresh.setOnClickListener(
                v -> loadDashboard()
        );

        Button settings = button("⚙  SERVER SETTINGS");

        LinearLayout.LayoutParams settingParams =
                params(-1, dp(48));

        settingParams.topMargin = dp(10);

        root.addView(settings, settingParams);

        settings.setOnClickListener(
                v -> showSettings()
        );

        TextView footer = text(
                "LAEEQ FIXER  •  VERSION 1.0",
                10,
                muted,
                true
        );

        footer.setGravity(Gravity.CENTER);
        footer.setPadding(
                0,
                dp(22),
                0,
                dp(5)
        );

        root.addView(footer);
    }

    private TextView addCard(
            String title,
            String value
    ) {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);

        card.setPadding(
                dp(16),
                dp(14),
                dp(16),
                dp(16)
        );

        card.setBackground(
                background(cardBg, 18)
        );

        LinearLayout.LayoutParams cardParams =
                params(-1, -2);

        cardParams.bottomMargin = dp(12);

        root.addView(card, cardParams);

        TextView heading = text(
                title,
                12,
                blue,
                true
        );

        card.addView(heading);

        TextView content = text(
                value,
                17,
                white,
                true
        );

        content.setPadding(
                0,
                dp(10),
                0,
                0
        );

        card.addView(content);

        return content;
    }

    private void loadDashboard() {

        new Thread(() -> {

            JSONObject health = request("/health");

            JSONObject hist = request(
                    "/api/history?limit=8&offset=0"
            );

            JSONObject pred = request(
                    "/api/prediction"
            );

            runOnUiThread(() -> {

                // SERVER STATUS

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

                // LAST RESULT

                updateLastResult(hist);

                // RECENT HISTORY

                updateHistory(hist);

                // PREDICTION SIGNAL

                updatePrediction(pred);

                // ACCURACY

                accuracy.setText(
                        "Verified accuracy tracking is not configured yet."
                );

                // LAST UPDATE TIME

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

            StringBuilder response =
                    new StringBuilder();

            String line;

            while ((line = reader.readLine()) != null) {

                response.append(line);
            }

            reader.close();

            return new JSONObject(
                    response.toString()
            );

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

            lastResult.setText(
                    "No results available"
            );

            return;
        }

        JSONObject item =
                array.optJSONObject(0);

        if (item == null) {

            lastResult.setText(
                    "Result data unavailable"
            );

            return;
        }

        String result = getCategory(item);

        lastResult.setText(result);
    }

    private void updateHistory(JSONObject data) {

        JSONArray array = findArray(data);

        if (array == null || array.length() == 0) {

            history.setText(
                    "No history available"
            );

            return;
        }

        StringBuilder output =
                new StringBuilder();

        for (int i = 0; i < array.length(); i++) {

            JSONObject item =
                    array.optJSONObject(i);

            if (item != null) {

                if (output.length() > 0) {
                    output.append("\n");
                }

                output.append("• ")
                        .append(getCategory(item));
            }
        }

        history.setText(
                output.toString()
        );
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

        int samples = data.optInt(
                "sampleSize",
                0
        );

        int transitions = data.optInt(
                "transitionSamples",
                0
        );

        StringBuilder output =
                new StringBuilder();

        output.append("SIGNAL: ")
                .append(
                        signal.replace("_", " ")
                                .toUpperCase()
                );

        if (!latest.isEmpty() &&
                !"null".equals(latest)) {

            output.append("\nLatest result: ")
                    .append(
                            latest.replace("_", " ")
                    );
        }

        if (!suggested.isEmpty() &&
                !"null".equals(suggested)) {

            output.append("\n\nHistorical indicator: ")
                    .append(
                            suggested.replace("_", " ")
                    );

        } else {

            output.append(
                    "\n\nNo reliable indicator available yet."
            );
        }

        output.append("\n\nSample size: ")
                .append(samples);

        output.append("\nTransition samples: ")
                .append(transitions);

        output.append(
                "\n\nHistorical statistics only."
        );

        output.append(
                "\nNo result is guaranteed."
        );

        prediction.setText(
                output.toString()
        );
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

            JSONArray array =
                    data.optJSONArray(key);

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

            String value =
                    item.optString(key, "");

            if (!value.isEmpty() &&
                    !"null".equals(value)) {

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

        LinearLayout box =
                new LinearLayout(this);

        box.setPadding(
                dp(20),
                dp(10),
                dp(20),
                dp(5)
        );

        box.addView(input);

        new AlertDialog.Builder(this)

                .setTitle("Server Settings")

                .setMessage(
                        "Enter your Back4App server URL"
                )

                .setView(box)

                .setNegativeButton(
                        "Cancel",
                        null
                )

                .setPositiveButton(
                        "Save",
                        (dialog, which) -> {

                            String value =
                                    input.getText()
                                            .toString()
                                            .trim();

                            if (value.startsWith("https://") ||
                                    value.startsWith("http://")) {

                                serverUrl =
                                        value.replaceAll("/+$", "");

                                getPreferences(0)
                                        .edit()
                                        .putString(
                                                "server_url",
                                                serverUrl
                                        )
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
                        }
                )

                .show();
    }

    private Button button(String label) {

        Button b = new Button(this);

        b.setText(label);

        b.setTextColor(
                Color.rgb(5, 25, 40)
        );

        b.setTextSize(13);

        b.setTypeface(
                null,
                Typeface.BOLD
        );

        b.setBackground(
                background(blue, 14)
        );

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

            t.setTypeface(
                    null,
                    Typeface.BOLD
            );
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

        drawable.setCornerRadius(
                dp(radius)
        );

        return drawable;
    }

    private LinearLayout.LayoutParams params(
            int width,
            int height
    ) {

        return new LinearLayout.LayoutParams(
                width,
                height
        );
    }

    private int dp(int value) {

        return (int) (
                value *
                getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    @Override
    protected void onDestroy() {

        handler.removeCallbacks(autoRefresh);

        super.onDestroy();
    }

    // ICE THEMED ARTWORK

    private class IceArt extends View {

        private Paint paint = new Paint(3);

        IceArt(Activity activity) {
            super(activity);
        }

        @Override
        protected void onDraw(Canvas canvas) {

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
                                    Color.rgb(15, 65, 96),
                                    Color.rgb(5, 25, 48),
                                    Color.rgb(10, 100, 130)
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

            paint.setColor(
                    Color.rgb(125, 220, 245)
            );

            Path mountain = new Path();
            mountain.moveTo(
                    0,
                    h * 0.75f
            );

            mountain.lineTo(
                    w * 0.25f,
                    h * 0.18f
            );

            mountain.lineTo(
                    w * 0.43f,
                    h * 0.62f
            );

            mountain.lineTo(
                    w * 0.65f,
                    h * 0.25f
            );

            mountain.lineTo(
                    w,
                    h * 0.78f
            );

            mountain.close();

            canvas.drawPath(
                    mountain,
                    paint
            );

            paint.setColor(
                    Color.rgb(190, 240, 255)
            );

            canvas.drawRect(
                    0,
                    h * 0.78f,
                    w,
                    h,
                    paint
            );

            paint.setColor(
                    Color.rgb(10, 55, 85)
            );

            canvas.drawCircle(
                    w * 0.78f,
                    h * 0.35f,
                    dp(18),
                    paint
            );

            paint.setColor(Color.WHITE);

            paint.setTextSize(dp(19));

            paint.setTypeface(
                    Typeface.DEFAULT_BOLD
            );

            canvas.drawText(
                    "ICE FISHING",
                    dp(18),
                    h - dp(18),
                    paint
            );

            paint.setTextSize(dp(10));

            paint.setColor(
                    Color.rgb(20, 65, 90)
            );

            canvas.drawText(
                    "LIVE DATA  •  SMART SIGNALS",
                    dp(18),
                    h - dp(5),
                    paint
            );
        }
    }
}
