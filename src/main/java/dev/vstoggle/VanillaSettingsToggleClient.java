package dev.vstoggle;

import dev.vstoggle.config.ConfigManager;
import dev.vstoggle.config.ModConfig;
import dev.vstoggle.render.LowFireModels;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client entrypoint for Vanilla-Visual-Toggle. */
public final class VanillaSettingsToggleClient implements ClientModInitializer {
    public static final String MOD_ID = "vanilla_settings_toggle";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final ConfigManager CONFIG_MANAGER = new ConfigManager();
    private static final ProfileManager PROFILES = new ProfileManager();
    private static final FullbrightController FULLBRIGHT = new FullbrightController();
    private static final VisualController VISUALS = new VisualController();
    private static final KeybindManager KEYBINDS = new KeybindManager();
    private static ModConfig config;

    @Override
    public void onInitializeClient() {
        config = CONFIG_MANAGER.load();
        VISUALS.initializeFromConfig();
        LowFireModels.register();
        KEYBINDS.register();
        ClientTickEvents.END_CLIENT_TICK.register(PROFILES::tick);
        ClientTickEvents.END_CLIENT_TICK.register(client -> LowFireModels.verifyBundledSpritesAfterReload());

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            PROFILES.handleStartup(client);
            FULLBRIGHT.recompute(client);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> saveConfig());
    }

    public static ModConfig config() {
        return config;
    }

    public static boolean saveConfig() {
        return config != null && CONFIG_MANAGER.save(config);
    }

    public static ProfileManager profiles() {
        return PROFILES;
    }

    public static FullbrightController fullbright() {
        return FULLBRIGHT;
    }

    public static VisualController visuals() {
        return VISUALS;
    }
}
