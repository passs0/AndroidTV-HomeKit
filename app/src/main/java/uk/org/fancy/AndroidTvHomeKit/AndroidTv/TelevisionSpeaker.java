package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.content.Context;
import android.media.AudioManager;
import android.util.Log;

import java.util.concurrent.CompletableFuture;

import io.github.hapjava.HomekitCharacteristicChangeCallback;
import uk.org.fancy.AndroidTvHomeKit.PollThread;
import uk.org.fancy.AndroidTvHomeKit.TelevisionSpeakerInterface;

public class TelevisionSpeaker implements TelevisionSpeakerInterface,
        TelevisionSpeakerInterface.RelativeVolumeInterface,
        TelevisionSpeakerInterface.AbsoluteVolumeInterface {
    private static final String TAG = "HomeKit:TvSpeaker";
    private final Television television;

    private HomekitCharacteristicChangeCallback muteCallback = null;
    private boolean lastMuteState = false;
    private final PollThread.PollInterface pollMute = () -> {
        boolean mute = getMute().get();
        if (mute != lastMuteState) {
            Log.i(TAG, "Mute state changed: " + mute);
            if (muteCallback != null) muteCallback.changed();
            lastMuteState = mute;
        }
    };

    private HomekitCharacteristicChangeCallback volumeCallback = null;
    private int lastVolume = 0;
    private final PollThread.PollInterface pollVolume = () -> {
        int volume = getVolume().get();
        if (volume != lastVolume) {
            Log.i(TAG, "Volume changed: " + volume);
            if (volumeCallback != null) volumeCallback.changed();
            lastVolume = volume;
        }
    };

    public TelevisionSpeaker(Television television) {
        this.television = television;
    }

    private AudioManager getAudioManager() {
        return (AudioManager) television.service.getSystemService(Context.AUDIO_SERVICE);
    }

    @Override
    public CompletableFuture<Boolean> getMute() {
        boolean muted = false;
        AudioManager am = getAudioManager();
        if (am != null) {
            muted = am.isStreamMute(AudioManager.STREAM_MUSIC);
        }
        lastMuteState = muted;
        return CompletableFuture.completedFuture(muted);
    }

    @Override
    public void setMute(boolean mute) {
        Log.i(TAG, "Set mute: " + mute);
        AudioManager am = getAudioManager();
        if (am != null) {
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                mute ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE,
                AudioManager.FLAG_SHOW_UI
            );
        }
    }

    @Override
    public void onMuteSubscribe(HomekitCharacteristicChangeCallback callback) {
        muteCallback = callback;
        television.service.pollThread.add(pollMute);
    }

    @Override
    public void onMuteUnsubscribe() {
        television.service.pollThread.remove(pollMute);
        muteCallback = null;
    }

    @Override
    public VolumeControlType getVolumeControlType() {
        return VolumeControlType.RELATIVE_WITH_CURRENT;
    }

    @Override
    public void incrementVolume() {
        AudioManager am = getAudioManager();
        if (am != null) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
        }
    }

    @Override
    public void decrementVolume() {
        AudioManager am = getAudioManager();
        if (am != null) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
        }
    }

    @Override
    public CompletableFuture<Integer> getVolume() {
        int pct = lastVolume;
        AudioManager am = getAudioManager();
        if (am != null) {
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (max > 0) {
                pct = Math.max(0, Math.min(100, (cur * 100) / max));
            }
        }
        lastVolume = pct;
        return CompletableFuture.completedFuture(pct);
    }

    @Override
    public void setVolume(int volume) {
        AudioManager am = getAudioManager();
        if (am != null) {
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int target = Math.max(0, Math.min(max, Math.round((volume / 100.0f) * max)));
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI);
        }
    }

    @Override
    public void onVolumeSubscribe(HomekitCharacteristicChangeCallback callback) {
        volumeCallback = callback;
        television.service.pollThread.add(pollVolume);
    }

    @Override
    public void onVolumeUnsubscribe() {
        television.service.pollThread.remove(pollVolume);
        volumeCallback = null;
    }
}
