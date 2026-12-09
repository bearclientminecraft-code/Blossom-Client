package dev.blossom.aura;

import java.util.regex.Pattern;

/** Name heuristics for Bot Check. They are heuristics: tune them for the server you play on. Pure. */
public final class AuraNames {
    private static final Pattern JAVA_NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

    private AuraNames() {}

    /** A Java Edition username: 3 to 16 characters of A-Z, a-z, 0-9, underscore. Bedrock-prefixed names (".name") do not match. */
    public static boolean looksLikePlayerName(String name) { return name != null && JAVA_NAME.matcher(name).matches(); }
}
