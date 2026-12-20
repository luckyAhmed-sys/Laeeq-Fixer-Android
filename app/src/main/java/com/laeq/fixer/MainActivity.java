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
    private TextView serverStatus, lastResult, prediction, history, accuracy;
    private TextView updatedAt;
    private final Handler handler = new Handler(Looper.getMainLooper());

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
        root.setPadding(dp(18), dp(20), dp(18), dp(25));

        scroll.addView(root);
        setContentView(scroll);

        TextView brand = text("❄  LAEEQ FIXER", 27, blue, true);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand, params(-1, -2));

        TextView subtitle = text(
                "ICE FISHING  •  LIVE PREDICTOR",
                11, muted, true
        );
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(5), 0, dp(18));
        root.addView(subtitle);

        root.addView(new IceArt(this),
                params(-1, dp(145)));

        TextView welcome = text(
                "LIVE CONTROL CENTER", 18, white, true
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
                "Tracking not available yet"
        );

        updatedAt = text("Last update: --", 11, muted, false);
        updatedAt.setGravity(Gravity.CENTER);
        updatedAt.setPadding(0, dp(15), 0, dp(10));
        root.addView(updatedAt);

        Button refresh = button("↻  REFRESH NOW");
        root.addView(refresh, params(-1, dp(48)));
        refresh.setOnClickListener(v -> loadDashboard());

        Button settings = button("⚙  SERVER
