package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.os.Build;
import android.util.Log;
import android.view.KeyEvent;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import io.github.hapjava.Service;
import uk.org.fancy.AndroidTvHomeKit.HomeKitService;
import uk.org.fancy.AndroidTvHomeKit.TelevisionInterface;

public class Television implements TelevisionInterface,
        TelevisionInterface.TelevisionSpeakerInterface,
        TelevisionInterface.RemoteInterface,
        TelevisionInterface.AdditionalServices {
    private static final String TAG = "HomeKit:AndroidTv";

    public final HomeKitService service;
    public final LocalAdbController adb;
    public final KeyboardWebServer webKeyboard;
    private final PowerState powerStateManager;
    private final InputSourceManager inputSourceManager;
    private final TelevisionSpeaker speaker;

    private final String name;
    private final String manufacturer;
    private final String model;
    private final String serialNumber;
    private final String firmwareRevision;

    public Television(HomeKitService service) {
        this.service = service;
        this.adb = new LocalAdbController(service);
        this.adb.connectAsync();
        this.webKeyboard = new KeyboardWebServer(this);
        this.webKeyboard.start();

        this.model = (Build.MODEL != null && !Build.MODEL.isEmpty()) ? Build.MODEL : "Android TV";
        this.manufacturer = (Build.MANUFACTURER != null && !Build.MANUFACTURER.isEmpty()) ? Build.MANUFACTURER : "Android";
        this.name = this.model + " HomeKit";
        this.serialNumber = (Build.SERIAL != null && !Build.UNKNOWN.equals(Build.SERIAL))
            ? Build.SERIAL
            : "ATV" + Integer.toHexString(this.model.hashCode()).toUpperCase(Locale.US);
        this.firmwareRevision = (Build.VERSION.RELEASE != null && !Build.VERSION.RELEASE.isEmpty())
            ? "Android " + Build.VERSION.RELEASE
            : "1.0.0";

        this.powerStateManager = new PowerState(this);
        this.inputSourceManager = new InputSourceManager(this);
        this.speaker = new TelevisionSpeaker(this);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getManufacturer() {
        return manufacturer;
    }

    @Override
    public String getModel() {
        return model;
    }

    @Override
    public String getSerialNumber() {
        return serialNumber;
    }

    @Override
    public String getFirmwareRevision() {
        return firmwareRevision;
    }

    @Override
    public List<Service> getAdditionalServices() {
        return Collections.emptyList();
    }

    @Override
    public PowerState getPowerStateManager() {
        return powerStateManager;
    }

    @Override
    public InputSourceManager getInputSourceManager() {
        return inputSourceManager;
    }

    @Override
    public TelevisionSpeaker getSpeaker() {
        return speaker;
    }

    public void sendKeyCode(int keyCode) {
        adb.sendKeyEvent(keyCode);
    }

    @Override
    public void sendRemoteKey(RemoteKey hapkey) {
        if (hapkey == null) return;
        int keyCode = mapRemoteKey(hapkey);
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) {
            Log.w(TAG, "Unmapped remote key: " + hapkey);
            return;
        }
        Log.i(TAG, "Send remote key " + hapkey + " -> keycode " + keyCode);
        sendKeyCode(keyCode);
    }

    private static int mapRemoteKey(RemoteKey key) {
        switch (key) {
            case REWIND:
                return KeyEvent.KEYCODE_MEDIA_REWIND;
            case FAST_FORWARD:
                return KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
            case NEXT_TRACK:
                return KeyEvent.KEYCODE_MEDIA_NEXT;
            case PREVIOUS_TRACK:
                return KeyEvent.KEYCODE_MEDIA_PREVIOUS;
            case ARROW_UP:
                return KeyEvent.KEYCODE_DPAD_UP;
            case ARROW_DOWN:
                return KeyEvent.KEYCODE_DPAD_DOWN;
            case ARROW_LEFT:
                return KeyEvent.KEYCODE_DPAD_LEFT;
            case ARROW_RIGHT:
                return KeyEvent.KEYCODE_DPAD_RIGHT;
            case SELECT:
                return KeyEvent.KEYCODE_DPAD_CENTER;
            case BACK:
                return KeyEvent.KEYCODE_BACK;
            case EXIT:
            case INFORMATION:
                return KeyEvent.KEYCODE_HOME;
            case PLAY_PAUSE:
                return KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
            default:
                return KeyEvent.KEYCODE_UNKNOWN;
        }
    }
}
