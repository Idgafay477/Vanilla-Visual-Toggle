package dev.vstoggle.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.vstoggle.VanillaSettingsToggleClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/** Loads and atomically saves {@code config/vanilla-settings-toggle.json}. */
public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder()
        .setPrettyPrinting()
        .disableHtmlEscaping()
        .create();

    private final Path path = FabricLoader.getInstance().getConfigDir().resolve("vanilla-settings-toggle.json");

    public ModConfig load() {
        if (!Files.exists(path)) {
            ModConfig defaults = new ModConfig();
            save(defaults);
            return defaults;
        }

        try {
            ModConfig config = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), ModConfig.class);
            if (config == null) throw new IOException("Configuration contained JSON null");
            config.normalize();
            return config;
        } catch (Exception exception) {
            Path backup = path.resolveSibling(path.getFileName() + ".broken-" + System.currentTimeMillis());
            try {
                Files.move(path, backup, StandardCopyOption.REPLACE_EXISTING);
                VanillaSettingsToggleClient.LOGGER.error(
                    "Could not read configuration; moved the damaged file to {} and loaded defaults", backup, exception
                );
            } catch (IOException moveException) {
                VanillaSettingsToggleClient.LOGGER.error("Could not read or back up configuration at {}", path, exception);
                exception.addSuppressed(moveException);
            }

            ModConfig defaults = new ModConfig();
            save(defaults);
            return defaults;
        }
    }

    public synchronized boolean save(ModConfig config) {
        config.normalize();
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");

        try {
            Files.createDirectories(path.getParent());
            Files.writeString(
                temporary,
                GSON.toJson(config) + System.lineSeparator(),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE
            );

            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException atomicMoveFailure) {
                // Windows can reject replacement-style atomic moves even when
                // the same-volume non-atomic replacement is available.
                try {
                    Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException replacementFailure) {
                    replacementFailure.addSuppressed(atomicMoveFailure);
                    throw replacementFailure;
                }
            }
            return true;
        } catch (IOException exception) {
            VanillaSettingsToggleClient.LOGGER.error("Could not save configuration to {}", path, exception);
            return false;
        }
    }

    public Path getPath() {
        return path;
    }
}
