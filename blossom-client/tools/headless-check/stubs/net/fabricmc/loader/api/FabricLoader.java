package net.fabricmc.loader.api;
import java.nio.file.Path; import java.util.Optional;
public interface FabricLoader {
    static FabricLoader getInstance() { return null; }
    Path getConfigDir(); boolean isDevelopmentEnvironment(); Optional<Mod> getModContainer(String id);
    interface Mod { Meta getMetadata(); }
    interface Meta { Ver getVersion(); }
    interface Ver { String getFriendlyString(); }
}
