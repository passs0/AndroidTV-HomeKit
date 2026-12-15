package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import uk.org.fancy.AndroidTvHomeKit.InputSourceInterface;

public abstract class InputSource implements InputSourceInterface {
    private final InputSourceManager inputSourceManager;

    public InputSource(InputSourceManager inputSourceManager) {
        this.inputSourceManager = inputSourceManager;
    }

    public abstract String getId();

    public int getIdentifier() {
        return inputSourceManager.getInputIdentifier(this);
    }
}
