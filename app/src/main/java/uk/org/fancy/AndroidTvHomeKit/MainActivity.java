package uk.org.fancy.AndroidTvHomeKit;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import uk.org.fancy.AndroidTvHomeKit.AndroidTv.KeyboardWebServer;
import uk.org.fancy.AndroidTvHomeKit.AndroidTv.LocalAdbController;
import uk.org.fancy.AndroidTvHomeKit.AndroidTv.Television;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ImageView qrImageView;
    private TextView pinTextView;
    private TextView statusTitleView;
    private TextView statusDetailsView;
    private TextView adbStatusView;
    private String lastRenderedPin = null;

    private final Runnable pollUiRunnable = new Runnable() {
        @Override
        public void run() {
            updateStatusUi();
            handler.postDelayed(this, 2000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        startHomeKitService();
        setContentView(buildDashboardView());
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(pollUiRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(pollUiRunnable);
    }

    private void startHomeKitService() {
        Intent serviceIntent = new Intent(this, HomeKitService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            getResources().getDisplayMetrics()
        );
    }

    private View buildDashboardView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(48), dp(36), dp(48), dp(36));

        // Left Card: QR Code & Setup PIN
        LinearLayout leftCard = new LinearLayout(this);
        leftCard.setOrientation(LinearLayout.VERTICAL);
        leftCard.setGravity(Gravity.CENTER);
        leftCard.setPadding(dp(28), dp(28), dp(28), dp(28));
        GradientDrawable leftBg = new GradientDrawable();
        leftBg.setColor(Color.parseColor("#161B22"));
        leftBg.setCornerRadius(dp(20));
        leftBg.setStroke(dp(1), Color.parseColor("#30363D"));
        leftCard.setBackground(leftBg);

        TextView qrHeader = new TextView(this);
        qrHeader.setText("Apple HomeKit Setup");
        qrHeader.setTextColor(Color.WHITE);
        qrHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        qrHeader.setTypeface(Typeface.DEFAULT_BOLD);
        qrHeader.setGravity(Gravity.CENTER);
        leftCard.addView(qrHeader);

        TextView qrSub = new TextView(this);
        qrSub.setText("Open the Home app on your iPhone or iPad,\ntap '+' -> Add Accessory, and scan this QR code");
        qrSub.setTextColor(Color.parseColor("#8B949E"));
        qrSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        qrSub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        subLp.topMargin = dp(6);
        subLp.bottomMargin = dp(16);
        leftCard.addView(qrSub, subLp);

        qrImageView = new ImageView(this);
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(dp(220), dp(220));
        leftCard.addView(qrImageView, qrLp);

        pinTextView = new TextView(this);
        pinTextView.setText("031-45-154");
        pinTextView.setTextColor(Color.parseColor("#58A6FF"));
        pinTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        pinTextView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        pinTextView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        pinLp.topMargin = dp(14);
        leftCard.addView(pinTextView, pinLp);

        renderQrForPin("031-45-154");

        LinearLayout.LayoutParams leftCardLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f);
        leftCardLp.rightMargin = dp(28);
        root.addView(leftCard, leftCardLp);

        // Right Card: Status & Controls
        LinearLayout rightCard = new LinearLayout(this);
        rightCard.setOrientation(LinearLayout.VERTICAL);
        rightCard.setGravity(Gravity.CENTER_VERTICAL);
        rightCard.setPadding(dp(32), dp(28), dp(32), dp(28));
        GradientDrawable rightBg = new GradientDrawable();
        rightBg.setColor(Color.parseColor("#161B22"));
        rightBg.setCornerRadius(dp(20));
        rightBg.setStroke(dp(1), Color.parseColor("#30363D"));
        rightCard.setBackground(rightBg);

        statusTitleView = new TextView(this);
        statusTitleView.setText("Android TV HomeKit");
        statusTitleView.setTextColor(Color.WHITE);
        statusTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        statusTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        rightCard.addView(statusTitleView);

        statusDetailsView = new TextView(this);
        statusDetailsView.setText("Checking HomeKit service...");
        statusDetailsView.setTextColor(Color.parseColor("#C9D1D9"));
        statusDetailsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams detailsLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        detailsLp.topMargin = dp(12);
        rightCard.addView(statusDetailsView, detailsLp);

        adbStatusView = new TextView(this);
        adbStatusView.setText("Local Remote Control (ADB): Connecting...");
        adbStatusView.setTextColor(Color.parseColor("#7EE787"));
        adbStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams adbLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        adbLp.topMargin = dp(8);
        adbLp.bottomMargin = dp(20);
        rightCard.addView(adbStatusView, adbLp);

        Button reconnectAdbButton = createActionButton("Reconnect Local Remote (ADB)", "#238636");
        reconnectAdbButton.setOnClickListener(v -> {
            HomeKitService svc = HomeKitService.instance;
            if (svc != null && svc.implementation instanceof Television) {
                ((Television) svc.implementation).adb.reconnectAsync();
                Toast.makeText(this, "Reconnecting local ADB remote...", Toast.LENGTH_SHORT).show();
                handler.postDelayed(this::updateStatusUi, 1000);
            }
        });
        rightCard.addView(reconnectAdbButton, createButtonLayoutParams());

        Button resetHomeKitButton = createActionButton("Reset HomeKit Pairing", "#1F6FEB");
        resetHomeKitButton.setOnClickListener(v -> {
            if (HomeKitService.instance != null) {
                HomeKitService.instance.resetHomeKitPairings();
                Toast.makeText(this, "HomeKit pairing reset. You can re-add the TV in the Home app.", Toast.LENGTH_LONG).show();
                updateStatusUi();
            }
        });
        rightCard.addView(resetHomeKitButton, createButtonLayoutParams());

        Button restartServiceButton = createActionButton("Restart / Refresh Service", "#30363D");
        restartServiceButton.setOnClickListener(v -> {
            startHomeKitService();
            updateStatusUi();
            Toast.makeText(this, "HomeKit service refreshed.", Toast.LENGTH_SHORT).show();
        });
        rightCard.addView(restartServiceButton, createButtonLayoutParams());

        LinearLayout.LayoutParams rightCardLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.35f);
        root.addView(rightCard, rightCardLp);

        reconnectAdbButton.requestFocus();
        return root;
    }

    private LinearLayout.LayoutParams createButtonLayoutParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.topMargin = dp(10);
        return lp;
    }

    private Button createActionButton(String text, String hexColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        btn.setPadding(dp(18), dp(12), dp(18), dp(12));
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(true);

        GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(Color.parseColor(hexColor));
        normalBg.setCornerRadius(dp(10));

        GradientDrawable focusedBg = new GradientDrawable();
        focusedBg.setColor(Color.parseColor(hexColor));
        focusedBg.setCornerRadius(dp(10));
        focusedBg.setStroke(dp(3), Color.WHITE);

        btn.setBackground(normalBg);
        btn.setOnFocusChangeListener((v, hasFocus) -> v.setBackground(hasFocus ? focusedBg : normalBg));
        return btn;
    }

    private void renderQrForPin(String pin) {
        if (pin == null || pin.equals(lastRenderedPin)) return;
        lastRenderedPin = pin;
        pinTextView.setText(pin);
        try {
            String uri = HomeKitSetupPayload.generateSetupUri(pin, 31, HomeKitSetupPayload.DEFAULT_SETUP_ID);
            Bitmap bmp = Qr.encode(uri).toBitmap(dp(220));
            qrImageView.setImageBitmap(bmp);
        } catch (Exception ignored) {
        }
    }

    private void updateStatusUi() {
        HomeKitService svc = HomeKitService.instance;
        if (svc == null) {
            statusDetailsView.setText("Status: Starting HomeKit service...");
            return;
        }

        AuthInfo auth = svc.getAuthInfo();
        String pin = auth != null ? auth.getPin() : "031-45-154";
        String mac = auth != null ? auth.getMac() : "-";
        boolean paired = auth != null && auth.isPaired();
        int pairedUsers = auth != null ? auth.getPairedUserCount() : 0;

        renderQrForPin(pin);

        String tvName = svc.implementation != null ? svc.implementation.getName() : "Android TV";
        String tvModel = svc.implementation != null ? svc.implementation.getModel() : "-";
        String tvSerial = svc.implementation != null ? svc.implementation.getSerialNumber() : "-";

        statusTitleView.setText(tvName + " (" + tvModel + ")");

        StringBuilder sb = new StringBuilder();
        sb.append("• HAP Server: ").append(svc.isStarted() ? "Running (Port " + HomeKitService.PORT + ")" : "Starting...").append("\n");
        sb.append("• HomeKit Pairing: ").append(paired ? "Paired (" + pairedUsers + " iOS device" + (pairedUsers == 1 ? "" : "s") + ")" : "Ready to Pair (Add in Apple Home)").append("\n");
        sb.append("• Accessory ID (MAC): ").append(mac).append("  |  Serial: ").append(tvSerial).append("\n");
        sb.append("• Web Keyboard: http://").append(getLocalIpAddress()).append(":").append(KeyboardWebServer.PORT).append("\n");
        sb.append("• Controls: Power, Volume & Mute, D-Pad Navigation, Playback, Inputs");
        statusDetailsView.setText(sb.toString());

        if (svc.implementation instanceof Television) {
            Television tv = (Television) svc.implementation;
            LocalAdbController.Status adbStatus = tv.adb.getStatus();
            switch (adbStatus) {
                case CONNECTED:
                    adbStatusView.setText("• Local Remote (ADB): Connected");
                    adbStatusView.setTextColor(Color.parseColor("#7EE787"));
                    break;
                case WAITING_AUTHORIZATION:
                    adbStatusView.setText("• Local Remote (ADB): Waiting — tap 'Always allow' on TV prompt");
                    adbStatusView.setTextColor(Color.parseColor("#FFA657"));
                    break;
                case CONNECTING:
                    adbStatusView.setText("• Local Remote (ADB): Connecting to 127.0.0.1:5555...");
                    adbStatusView.setTextColor(Color.parseColor("#58A6FF"));
                    break;
                default:
                    String err = tv.adb.getLastError();
                    adbStatusView.setText("• Local Remote (ADB): Disconnected" + (err.isEmpty() ? "" : " (" + err + ")"));
                    adbStatusView.setTextColor(Color.parseColor("#F85149"));
                    break;
            }
        }
    }

    private String getLocalIpAddress() {
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (wm != null) {
                WifiInfo info = wm.getConnectionInfo();
                int ip = info != null ? info.getIpAddress() : 0;
                if (ip != 0) {
                    return (ip & 0xFF) + "." + ((ip >> 8) & 0xFF) + "." + ((ip >> 16) & 0xFF) + "." + ((ip >> 24) & 0xFF);
                }
            }
        } catch (Exception ignored) {
        }
        return "<TV_IP>";
    }
}
