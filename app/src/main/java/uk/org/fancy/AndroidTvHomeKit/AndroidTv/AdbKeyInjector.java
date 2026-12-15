package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.hardware.input.InputManager;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

/**
 * Runs inside the local ADB shell process (UID 2000, which holds INJECT_EVENTS)
 * via app_process so each keypress is injected in-memory without spawning a new JVM.
 */
public class AdbKeyInjector {
    private static final int INJECT_INPUT_EVENT_MODE_ASYNC = 0;

    public static void main(String[] args) {
        try {
            Method getInstance = InputManager.class.getMethod("getInstance");
            InputManager im = (InputManager) getInstance.invoke(null);
            Method injectInputEvent = InputManager.class.getMethod(
                "injectInputEvent", InputEvent.class, int.class
            );

            System.out.println("READY");
            System.out.flush();

            BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                try {
                    int keyCode = Integer.parseInt(line);
                    long now = SystemClock.uptimeMillis();
                    KeyEvent down = new KeyEvent(
                        now, now, KeyEvent.ACTION_DOWN, keyCode, 0, 0,
                        KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD
                    );
                    KeyEvent up = new KeyEvent(
                        now, now, KeyEvent.ACTION_UP, keyCode, 0, 0,
                        KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD
                    );
                    injectInputEvent.invoke(im, down, INJECT_INPUT_EVENT_MODE_ASYNC);
                    injectInputEvent.invoke(im, up, INJECT_INPUT_EVENT_MODE_ASYNC);
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (Throwable t) {
            t.printStackTrace(System.err);
            System.exit(1);
        }
    }
}
