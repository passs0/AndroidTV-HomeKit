package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.content.Intent;
import android.util.Log;

public class HomeScreenInputSource extends InputSource {
    private static final String TAG = "HomeKit:HomeScreen";
    private final InputSourceManager inputSourceManager;

    public HomeScreenInputSource(InputSourceManager inputSourceManager) {
        super(inputSourceManager);
        this.inputSourceManager = inputSourceManager;
    }

    @Override
    public String getId() {
        return "HomeScreen";
    }

    @Override
    public String getName() {
        return "Home Screen";
    }

    @Override
    public InputSourceTypes getInputSourceType() {
        return InputSourceTypes.HOME_SCREEN;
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
        Log.i(TAG, "Set configured name to " + name);
    }

    @Override
    public void activate() {
        Intent homeIntent = new Intent(Intent.ACTION_MAIN);
        homeIntent.addCategory(Intent.CATEGORY_HOME);
        homeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        inputSourceManager.television.service.startActivity(homeIntent);
    }
}
