package dev.blossom.misc;

/** Bridge to the client's notification system. Implement it once; modules only call notify(). */
public interface Notifier {
    enum Level { INFO, SUCCESS, WARNING, ERROR }

    /** @param title the module name, message a short sentence */
    void notify(Level level, String title, String message);

    Notifier NONE = (level, title, message) -> {
    };
}
