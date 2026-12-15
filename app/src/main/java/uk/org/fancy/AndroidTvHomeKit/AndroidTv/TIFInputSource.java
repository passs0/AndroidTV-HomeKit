package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.net.Uri;
import android.util.Log;

import uk.org.fancy.AndroidTvHomeKit.TIFInputSourceInterface;

public class TIFInputSource extends InputSource implements TIFInputSourceInterface {
    private static final String TAG = "HomeKit:TIFInputSource";
    private final InputSourceManager inputSourceManager;
    public final TvInputInfo tvInputInfo;

    public TIFInputSource(InputSourceManager inputSourceManager, TvInputInfo tvInputInfo) {
        super(inputSourceManager);
        this.inputSourceManager = inputSourceManager;
        this.tvInputInfo = tvInputInfo;
    }

    @Override
    public String getId() {
        return "TIF:" + getTifId();
    }

    @Override
    public String getTifId() {
        return tvInputInfo.getId();
    }

    @Override
    public String getName() {
        CharSequence customLabel = tvInputInfo.loadCustomLabel(inputSourceManager.television.service);
        if (customLabel != null && customLabel.length() > 0) {
            return customLabel.toString();
        }
        CharSequence label = tvInputInfo.loadLabel(inputSourceManager.television.service);
        return label != null ? label.toString() : tvInputInfo.getId();
    }

    @Override
    public InputSourceTypes getInputSourceType() {
        switch (tvInputInfo.getType()) {
            case TvInputInfo.TYPE_COMPONENT:
            case TvInputInfo.TYPE_SCART:
                return InputSourceTypes.COMPONENT_VIDEO;
            case TvInputInfo.TYPE_COMPOSITE:
            case TvInputInfo.TYPE_VGA:
                return InputSourceTypes.COMPOSITE_VIDEO;
            case TvInputInfo.TYPE_DISPLAY_PORT:
            case TvInputInfo.TYPE_DVI:
                return InputSourceTypes.DVI;
            case TvInputInfo.TYPE_HDMI:
                return InputSourceTypes.HDMI;
            case TvInputInfo.TYPE_SVIDEO:
                return InputSourceTypes.S_VIDEO;
            case TvInputInfo.TYPE_TUNER:
                return InputSourceTypes.TUNER;
            case TvInputInfo.TYPE_OTHER:
            default:
                return InputSourceTypes.OTHER;
        }
    }

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public boolean getCurrentVisibilityState() {
        return true;
    }

    @Override
    public String getConfiguredName() {
        return getName();
    }

    @Override
    public void setConfiguredName(String name) {
        Log.i(TAG, "Set configured name " + getName() + " to " + name);
    }

    @Override
    public void activate() {
        Log.i(TAG, "Activate TIF " + getName());
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Uri uri = tvInputInfo.getType() == TvInputInfo.TYPE_TUNER
            ? TvContract.buildChannelsUriForInput(tvInputInfo.getId())
            : TvContract.buildChannelUriForPassthroughInput(tvInputInfo.getId());
        intent.setData(uri);
        inputSourceManager.television.service.startActivity(intent);
    }
}
