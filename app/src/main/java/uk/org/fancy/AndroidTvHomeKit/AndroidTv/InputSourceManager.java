package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.util.Log;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import io.github.hapjava.HomekitCharacteristicChangeCallback;
import uk.org.fancy.AndroidTvHomeKit.InputSourceInterface;
import uk.org.fancy.AndroidTvHomeKit.InputSourceManagerInterface;

public class InputSourceManager implements InputSourceManagerInterface {
    private static final String TAG = "HomeKit:InputSourceMgr";
    private static final String PREFS_NAME = "homekit_input_ids";

    private static final List<String> MEDIA_APPS = Arrays.asList(
        "com.google.android.youtube.tv",
        "com.netflix.ninja",
        "com.amazon.amazonvideo.livingroom",
        "com.disney.disneyplus",
        "com.apple.atve.androidtv.appletv",
        "com.spotify.tv.android",
        "com.wbd.stream",
        "com.hbo.hbonow",
        "com.google.android.youtube.tvunplugged"
    );

    public final Television television;
    private final Collection<InputSourceInterface> inputSources = new LinkedList<>();
    private final HomeScreenInputSource homeScreenInputSource;
    private InputSourceInterface activeInput;
    private HomekitCharacteristicChangeCallback callback = null;

    public InputSourceManager(Television television) {
        this.television = television;
        this.homeScreenInputSource = new HomeScreenInputSource(this);
        this.activeInput = this.homeScreenInputSource;
        this.inputSources.add(this.homeScreenInputSource);

        TvInputManager tvInputManager = (TvInputManager) television.service.getSystemService(Context.TV_INPUT_SERVICE);
        if (tvInputManager != null) {
            for (TvInputInfo info : tvInputManager.getTvInputList()) {
                String id = info.getId();
                if (info.isHidden(television.service)) continue;
                if (info.getType() == TvInputInfo.TYPE_HDMI && info.getParentId() != null) continue;
                if (info.getType() != TvInputInfo.TYPE_HDMI && !id.contains("TunerInputService/HW0")) continue;
                Log.i(TAG, "Registering TIF input: " + id);
                inputSources.add(new TIFInputSource(this, info));
            }
        }

        PackageManager pm = television.service.getPackageManager();
        for (String pkg : MEDIA_APPS) {
            try {
                ApplicationInfo appInfo = pm.getApplicationInfo(pkg, 0);
                if (pm.getLeanbackLaunchIntentForPackage(pkg) != null || pm.getLaunchIntentForPackage(pkg) != null) {
                    String label = pm.getApplicationLabel(appInfo).toString();
                    Log.i(TAG, "Registering app input: " + label + " (" + pkg + ")");
                    inputSources.add(new AppInputSource(this, pkg, label));
                }
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
    }

    public int getInputIdentifier(InputSource inputSource) {
        SharedPreferences prefs = television.service.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String key = "input_" + inputSource.getId();
        int existing = prefs.getInt(key, -1);
        if (existing > 0) return existing;

        int next = prefs.getInt("next_id", 1);
        prefs.edit().putInt(key, next).putInt("next_id", next + 1).apply();
        return next;
    }

    @Override
    public Collection<InputSourceInterface> getInputSources() {
        return inputSources;
    }

    @Override
    public CompletableFuture<InputSourceInterface> getActiveInput() {
        return CompletableFuture.completedFuture(activeInput != null ? activeInput : homeScreenInputSource);
    }

    @Override
    public void setActiveInput(InputSourceInterface inputSource) {
        if (inputSource == null) return;
        Log.i(TAG, "Switching input to " + inputSource.getName());
        activeInput = inputSource;
        inputSource.activate();
        if (callback != null) callback.changed();
    }

    @Override
    public void onSubscribe(HomekitCharacteristicChangeCallback callback) {
        this.callback = callback;
    }

    @Override
    public void onUnsubscribe() {
        this.callback = null;
    }
}
