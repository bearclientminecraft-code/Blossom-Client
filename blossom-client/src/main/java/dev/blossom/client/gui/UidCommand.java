package dev.blossom.client.gui;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The {@code .uid <number>} chat command (Minecraft-free, so it is covered by the self-test). The text is matched
 * case-insensitively ({@code .UID 123} works too); the UID is digits only, 1..9 of them, and is stored in
 * {@code GuiConfig} so it survives restarts. {@code .uid} without an argument reports the current value.
 * The caller cancels the chat message when {@link Result#handled()} is true and shows {@link Result#message()} to the player.
 */
public final class UidCommand {
    private static final Pattern COMMAND = Pattern.compile("^\\.uid(?:\\s+(.*))?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DIGITS = Pattern.compile("\\d{1,9}");

    public record Result(boolean handled, String message) {
        static final Result IGNORED = new Result(false, "");
    }

    private UidCommand() {}

    public static Result handle(String chatText, GuiContext ctx) {
        if (chatText == null) return Result.IGNORED;
        Matcher m = COMMAND.matcher(chatText.strip());
        if (!m.matches()) return Result.IGNORED;
        String arg = m.group(1) == null ? "" : m.group(1).strip();
        if (arg.isEmpty()) {
            int cur = ctx.uid();
            return new Result(true, ctx.loc().format("uid.usage", cur < 0 ? ctx.loc().tr("uid.unset") : Integer.toString(cur)));
        }
        if (!DIGITS.matcher(arg).matches() || !ctx.setUid(Integer.parseInt(arg))) {
            return new Result(true, ctx.loc().format("uid.bad", arg.toLowerCase(Locale.ROOT)));
        }
        return new Result(true, ctx.loc().format("uid.ok", Integer.toString(ctx.uid())));
    }
}
