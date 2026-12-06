package dev.blossom.client.gui.profile;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Named config files in one directory (NAME.properties). Every failure is reported as a {@link ProfileException}
 * or as an invalid {@link Entry}; one damaged file never affects the others or the client.
 */
public final class ProfileStore {
    public static final String EXTENSION = ".properties";
    public static final int MAX_ENTRIES = 200;
    public static final long MAX_FILE_BYTES = 256L * 1024L;

    /** @param valid false when the file exists but is unreadable or not a Blossom config; @param error detail for tooltips/logs */
    public record Entry(String name, boolean valid, String error, long modifiedMillis) {}

    private final Path dir;

    public ProfileStore(Path dir) { this.dir = dir; }

    public Path directory() { return dir; }

    private Path file(String name) { return dir.resolve(name + EXTENSION); }

    /** Never throws; an unreadable directory yields an empty list. Sorted by name, case-insensitive. */
    public List<Entry> list() {
        List<Entry> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*" + EXTENSION)) {
            for (Path p : ds) {
                if (out.size() >= MAX_ENTRIES) break;
                String fn = p.getFileName().toString();
                String name = fn.substring(0, fn.length() - EXTENSION.length());
                if (!ConfigName.validate(name).ok() || !name.equals(name.trim()) || !Files.isRegularFile(p)) continue;
                long modified = 0L;
                try { modified = Files.getLastModifiedTime(p).toMillis(); } catch (IOException ignored) { }
                try {
                    ProfileCodec.decode(read(p));
                    out.add(new Entry(name, true, "", modified));
                } catch (ProfileException e) {
                    out.add(new Entry(name, false, e.getMessage(), modified));
                }
            }
        } catch (IOException | RuntimeException e) {
            // Listing is best effort; whatever was collected is returned.
        }
        out.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return out;
    }

    public boolean exists(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (Entry e : list()) if (e.name().toLowerCase(Locale.ROOT).equals(lower)) return true;
        return false;
    }

    public void save(String name, Properties props) throws ProfileException {
        ConfigName.Result r = ConfigName.validate(name);
        if (!r.ok()) throw new ProfileException(r.errorKey(), "");
        try {
            AtomicFiles.writeProperties(file(r.name()), props, "Blossom Client config");
        } catch (IOException | RuntimeException e) {
            throw new ProfileException("config.err.write", e.toString());
        }
    }

    public ProfileData load(String name) throws ProfileException {
        ConfigName.Result r = ConfigName.validate(name);
        if (!r.ok()) throw new ProfileException(r.errorKey(), "");
        Path f = file(r.name());
        if (!Files.isRegularFile(f)) throw new ProfileException("config.err.missing", r.name());
        return ProfileCodec.decode(read(f));
    }

    public void delete(String name) throws ProfileException {
        ConfigName.Result r = ConfigName.validate(name);
        if (!r.ok()) throw new ProfileException(r.errorKey(), "");
        try {
            Files.deleteIfExists(file(r.name()));
        } catch (IOException | RuntimeException e) {
            throw new ProfileException("config.err.delete", e.toString());
        }
    }

    private static Properties read(Path f) throws ProfileException {
        try {
            if (Files.size(f) > MAX_FILE_BYTES) throw new ProfileException("config.err.too_large", f.getFileName().toString());
            Properties p = new Properties();
            try (Reader r = new InputStreamReader(Files.newInputStream(f), StandardCharsets.UTF_8)) {
                p.load(r);
            }
            return p;
        } catch (IOException | IllegalArgumentException e) {
            throw new ProfileException("config.err.read", e.toString());
        }
    }
}
