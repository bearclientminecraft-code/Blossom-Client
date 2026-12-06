package dev.blossom.client.gui.profile;

/** A profile/config operation failed. {@code messageKey} is a localization key; {@code detail} fills its {0}. */
public final class ProfileException extends Exception {
    private static final long serialVersionUID = 1L;
    private final String messageKey, detail;

    public ProfileException(String messageKey, String detail) {
        super(messageKey + (detail == null || detail.isEmpty() ? "" : ": " + detail));
        this.messageKey = messageKey;
        this.detail = detail == null ? "" : detail;
    }

    public String messageKey() { return messageKey; }
    public String detail() { return detail; }
}
