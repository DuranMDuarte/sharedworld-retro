package link.sharedworld.screen;

import link.sharedworld.text.Component;

/** One-line status message (info/success/error) drawn by screens. */
public final class SharedWorldStatusBanner {
    public enum Kind { INFO, SUCCESS, ERROR }

    private Kind kind = Kind.INFO;
    private Component message;

    public void set(Kind kind, Component message) {
        this.kind = kind;
        this.message = message;
    }

    public void clear() {
        this.message = null;
    }

    public boolean isEmpty() {
        return this.message == null;
    }

    public String text() {
        return this.message == null ? "" : this.message.getString();
    }

    public int color() {
        switch (this.kind) {
            case ERROR: return 0xFF5555;
            case SUCCESS: return 0x55FF55;
            default: return 0xFFFFFF;
        }
    }
}
