package com.laeq.fixer;

import android.app.Service;
import android.content.Intent;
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
import android.widget.TextView;

import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;

public class FloatingWindowService extends Service {

    private final String SERVER =
            "https://icefishingpredictornative-pny4kvn6.back4.app";

    private WindowManager windowManager;
    private View floatingButton;
    private View panel;

    private TextView predictionText;
    private TextView resultText;
    private TextView statusText;

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private boolean panelOpen = false;

    private WindowManager.LayoutParams buttonParams;
    private WindowManager.LayoutParams panelParams;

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

        windowManager =
                (WindowManager) getSystemService(WINDOW_SERVICE);

        createFloatingButton();

        handler.post(refreshTask);
    }

    private int overlayType() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        }

        return WindowManager.LayoutParams.TYPE_PHONE;
    }

    private GradientDrawable background(
            int color,
            int radius
    ) {
        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(color);
        drawable.setCornerRadius(radius);

        drawable.setStroke(
                2,
                Color.rgb(45, 115, 155)
        );

        return drawable;
    }

    private TextView makeText(
            String value,
            int size,
            int color
    ) {
        TextView text = new TextView(this);

        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setPadding(12, 10, 12, 10);

        return text;
    }

    private void createFloatingButton() {

        TextView button =
                makeText("LF", 18, Color.WHITE);

        button.setGravity(Gravity.CENTER);
        button.setTypeface(null, Typeface.BOLD);
        button.setBackground(
                background(Color.rgb(0, 105, 170), 100)
        );

        floatingButton = button;

        buttonParams =
                new WindowManager.LayoutParams(
                        dp(58),
                        dp(58),
                        overlayType(),
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                        PixelFormat.TRANSLUCENT
                );

        buttonParams.gravity =
                Gravity.TOP | Gravity.START;

        buttonParams.x = dp(15);
        buttonParams.y = dp(180);

        windowManager.addView(
                floatingButton,
                buttonParams
        );

        button.setOnTouchListener(
                new View.OnTouchListener() {

                    private int startX;
                    private int startY;
                    private float touchX;
                    private float touchY;
                    private boolean moved;

                    @Override
                    public boolean onTouch(
                            View view,
                            MotionEvent event
                    ) {

                        switch (event.getAction()) {

                            case MotionEvent.ACTION_DOWN:

                                startX = buttonParams.x;
                                startY = buttonParams.y;

                                touchX = event.getRawX();
                                touchY = event.getRawY();

                                moved = false;

                                return true;

                            case MotionEvent.ACTION_MOVE:

                                int dx =
                                        (int) (event.getRawX() - touchX);

                                int dy =
                                        (int) (event.getRawY() - touchY);

                                if (Math.abs(dx) > 8 ||
                                        Math.abs(dy) > 8) {
                                    moved = true;
                                }

                                buttonParams.x = startX + dx;
                                buttonParams.y = startY + dy;

                                windowManager.updateViewLayout(
                                        floatingButton,
                                        buttonParams
                                );

                                return true;

                            case MotionEvent.ACTION_UP:

                                if (!moved) {
                                    togglePanel();
                                }

                                return true;
                        }

                        return false;
                    }
                }
        );
    }

    private void togglePanel() {

        if (panelOpen) {
            closePanel();
        } else {
            openPanel();
        }
    }

    private void openPanel() {

        LinearLayout box =
                new LinearLayout(this);

        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(12, 12, 12, 12);

        box.setBackground(
                background(Color.rgb(7, 23, 40), 22)
        );

        TextView heading =
                makeText("LAEEQ FIXER", 19, Color.CYAN);

        heading.setTypeface(null, Typeface.BOLD);

        box.addView(heading);

        statusText =
                makeText("Checking server...", 13, Color.YELLOW);

        box.addView(statusText);

        predictionText =
                makeText("Prediction: Loading...", 15, Color.WHITE);

        box.addView(predictionText);

        resultText =
                makeText("Last result: Loading...", 14, Color.WHITE);

        box.addView(resultText);

        TextView refresh =
                makeText("REFRESH", 14, Color.CYAN);

        refresh.setGravity(Gravity.CENTER);

        refresh.setOnClickListener(v -> loadData());

        box.addView(refresh);

        TextView minimize =
                makeText("MINIMIZE", 14, Color.WHITE);

        minimize.setGravity(Gravity.CENTER);

        minimize.setOnClickListener(v -> closePanel());

        box.addView(minimize);

        TextView close =
                makeText("CLOSE", 14, Color.RED);

        close.setGravity(Gravity.CENTER);

        close.setOnClickListener(v -> stopSelf());

        box.addView(close);

        panel = box;

        panelParams =
                new WindowManager.LayoutParams(
                        dp(270),
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        overlayType(),
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                        PixelFormat.TRANSLUCENT
                );

        panelParams.gravity =
                Gravity.TOP | Gravity.START;

        panelParams.x = dp(15);
        panelParams.y = dp(250);

        windowManager.addView(
                panel,
                panelParams
        );

        panelOpen = true;

        loadData();
    }

    private void closePanel() {

        if (panel != null) {

            try {
                windowManager.removeView(panel);
            } catch (Exception ignored) {
            }

            panel = null;
        }

        panelOpen = false;
    }

    private void loadData() {

        new Thread(() -> {

            JSONObject health =
                    request("/health");

            JSONObject prediction =
                    request("/api/prediction");

            JSONObject history =
                    request("/api/history?limit=1&offset=0");

            String server =
                    health != null &&
                    health.optBoolean("success", false)
                            ? "SERVER ONLINE"
                            : "SERVER OFFLINE";

            String signal = "Not available";

            if (prediction != null) {

                signal = prediction.optString(
                        "suggestion",
                        prediction.optString(
                                "prediction",
                                prediction.optString(
                                        "nextCategory",
                                        "Waiting for signal"
                                )
                        )
                );
            }

            String last = "Not available";

            if (history != null) {

                org.json.JSONArray data =
                        history.optJSONArray("data");

                if (data != null && data.length() > 0) {

                    JSONObject item =
                            data.optJSONObject(0);

                    if (item != null) {
                        last = item.optString(
                                "category",
                                "Unknown"
                        );
                    }
                }
            }

            final String finalServer = server;
            final String finalSignal = signal;
            final String finalLast = last;

            handler.post(() -> {

                if (statusText != null) {
                    statusText.setText(finalServer);
                }

                if (predictionText != null) {
                    predictionText.setText(
                            "NEXT PREDICTION: " + finalSignal
                    );
                }

                if (resultText != null) {
                    resultText.setText(
                            "LAST RESULT: " + finalLast
                    );
                }
            });

        }).start();
    }

    private JSONObject request(String path) {

        HttpURLConnection connection = null;

        try {

            URL url = new URL(
                    SERVER + path
            );

            connection =
                    (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);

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

            return new JSONObject(response.toString());

        } catch (Exception e) {

            return null;

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private int dp(int value) {
        return (int) (
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    @Override
    public void onDestroy() {

        handler.removeCallbacks(refreshTask);

        closePanel();

        if (floatingButton != null) {

            try {
                windowManager.removeView(floatingButton);
            } catch (Exception ignored) {
            }
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
