package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.util.Log;

import uk.org.fancy.AndroidTvHomeKit.ApplicationInputSourceInterface;

public class AppInputSource extends InputSource implements ApplicationInputSourceInterface {
    private static final String TAG = "HomeKit:AppInput";
    private final InputSourceManager inputSourceManager;
    private final String packageName;
    private final String label;

    public AppInputSource(InputSourceManager inputSourceManager, String packageName, String label) {
        super(inputSourceManager);
        this.inputSourceManager = inputSourceManager;
        this.packageName = packageName;
        this.label = label;
    }

    @Override
    public String getId() {
        return "APP:" + packageName;
    }

    @Override
    public String getApplicationId() {
        return packageName;
    }

    @Override
    public String getName() {
        return label;
    }

    @Override
    public InputSourceTypes getInputSourceType() {
        return InputSourceTypes.APPLICATION;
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
        PackageManager pm = inputSourceManager.television.service.getPackageManager();
        Intent launch = pm.getLeanbackLaunchIntentForPackage(packageName);
        if (launch == null) {
            launch = pm.getLaunchIntentForPackage(packageName);
        }
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            inputSourceManager.television.service.startActivity(launch);
        } else {
            Log.w(TAG, "No launch intent for " + packageName);
        }
    }
}
