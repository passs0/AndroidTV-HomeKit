package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.content.Context;
import android.os.PowerManager;
import android.util.Log;
import android.view.KeyEvent;

import io.github.hapjava.HomekitCharacteristicChangeCallback;
import uk.org.fancy.AndroidTvHomeKit.PollThread;
import uk.org.fancy.AndroidTvHomeKit.PowerStateInterface;

public class PowerState implements PowerStateInterface, PollThread.PollInterface {
    private static final String TAG = "HomeKit:PowerState";
    private final Television television;
    private HomekitCharacteristicChangeCallback callback = null;
    private boolean lastPowerState = false;

    public PowerState(Television television) {
        this.television = television;
    }

    @Override
    public boolean getPowerState() {
        try {
            PowerManager pm = (PowerManager) television.service.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                return pm.isInteractive();
            }
        } catch (Exception e) {
            Log.w(TAG, "Error getting power state", e);
        }
        return true;
    }

    @Override
    public void setPowerState(boolean on) {
        Log.i(TAG, "Set power state: " + on);
        boolean current = getPowerState();
        if (on && !current) {
            television.sendKeyCode(KeyEvent.KEYCODE_WAKEUP);
        } else if (!on && current) {
            television.sendKeyCode(KeyEvent.KEYCODE_SLEEP);
        }
    }

    @Override
    public void onSubscribe(HomekitCharacteristicChangeCallback callback) {
        this.callback = callback;
        this.lastPowerState = getPowerState();
        television.service.pollThread.add(this);
    }

    @Override
    public void onUnsubscribe() {
        television.service.pollThread.remove(this);
        this.callback = null;
    }

    @Override
    public void poll() {
        boolean powerState = getPowerState();
        if (powerState != lastPowerState) {
            Log.i(TAG, "Power state changed to " + powerState);
            if (callback != null) callback.changed();
            lastPowerState = powerState;
        }
    }
}
