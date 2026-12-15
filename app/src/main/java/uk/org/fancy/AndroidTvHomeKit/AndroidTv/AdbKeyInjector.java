package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.hardware.input.InputManager;
import android.os.SystemClock;
import android.util.Base64;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/**
 * Runs inside the local ADB shell process (UID 2000, which holds INJECT_EVENTS)
 * via app_process so keycodes and text are injected in-memory without spawning a new JVM.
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
            KeyCharacterMap kcm = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD);

            System.out.println("READY");
            System.out.flush();

            BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                if (line.startsWith("TEXT_B64:")) {
                    String b64 = line.substring("TEXT_B64:".length());
                    String text = new String(Base64.decode(b64, Base64.NO_WRAP), StandardCharsets.UTF_8);
                    injectText(im, injectInputEvent, kcm, text);
                    continue;
                }

                try {
                    int keyCode = Integer.parseInt(line);
                    injectKey(im, injectInputEvent, keyCode);
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (Throwable t) {
            t.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private static void injectKey(InputManager im, Method injectInputEvent, int keyCode) throws Exception {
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
    }

    private static void injectText(InputManager im, Method injectInputEvent, KeyCharacterMap kcm, String text) throws Exception {
        if (text == null || text.isEmpty()) return;
        KeyEvent[] events = kcm.getEvents(text.toCharArray());
        if (events != null) {
            for (KeyEvent event : events) {
                long now = SystemClock.uptimeMillis();
                KeyEvent timed = KeyEvent.changeTimeRepeat(event, now, 0);
                injectInputEvent.invoke(im, timed, INJECT_INPUT_EVENT_MODE_ASYNC);
            }
        }
    }
}
