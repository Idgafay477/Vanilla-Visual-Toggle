package dev.vstoggle.gui;

import dev.vstoggle.VanillaSettingsToggleClient;
import dev.vstoggle.config.ModConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Dependency-free Mod Menu screen built entirely from vanilla widgets. */
public final class ConfigScreen extends Screen {
    private final Screen parent;
    private Page page = Page.PROFILES;

    public ConfigScreen(Screen parent) {
        super(Text.translatable("screen.vanilla_settings_toggle.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        rebuild();
    }

    private void rebuild() {
        clearChildren();
        int tabWidth = Math.min(130, Math.max(75, (width - 32) / 3));
        int tabsLeft = (width - tabWidth * 3) / 2;
        addDrawableChild(ButtonWidget.builder(Text.translatable("screen.vanilla_settings_toggle.profiles"), b -> setPage(Page.PROFILES))
            .dimensions(tabsLeft, 27, tabWidth, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("screen.vanilla_settings_toggle.crystal"), b -> setPage(Page.CRYSTAL))
            .dimensions(tabsLeft + tabWidth, 27, tabWidth, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("screen.vanilla_settings_toggle.overlays"), b -> setPage(Page.OVERLAYS))
            .dimensions(tabsLeft + tabWidth * 2, 27, tabWidth, 20).build());

        switch (page) {
            case PROFILES -> addProfileOptions();
            case CRYSTAL -> addCrystalOptions();
            case OVERLAYS -> addOverlayOptions();
        }

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close())
            .dimensions(width / 2 - 100, height - 28, 200, 20).build());
    }

    private void addProfileOptions() {
        ModConfig config = VanillaSettingsToggleClient.config();
        addDrawableChild(ButtonWidget.builder(toggleText("config.vanilla_settings_toggle.appleskin", config.cleanProfile.appleSkin), b -> {
            VanillaSettingsToggleClient.profiles().setAppleSkinIntegration(client, !config.cleanProfile.appleSkin);
            rebuild();
        }).dimensions(columnX(0), rowY(0), columnWidth(), 20).build());
        addToggle(0, 1, "config.vanilla_settings_toggle.fullbright", () -> config.cleanProfile.fullbright, value -> config.cleanProfile.fullbright = value, false);
        addToggle(1, 0, "config.vanilla_settings_toggle.resource_packs", () -> config.cleanProfile.resourcePacks, value -> config.cleanProfile.resourcePacks = value, false);
        addToggle(1, 1, "config.vanilla_settings_toggle.view_bobbing", () -> config.cleanProfile.viewBobbing, value -> config.cleanProfile.viewBobbing = value, false);
        addToggle(2, 0, "config.vanilla_settings_toggle.damage_tilt", () -> config.cleanProfile.damageTilt, value -> config.cleanProfile.damageTilt = value, false);
        addToggle(2, 1, "config.vanilla_settings_toggle.dynamic_fov", () -> config.cleanProfile.dynamicFov, value -> config.cleanProfile.dynamicFov = value, false);
        addToggle(3, 0, "config.vanilla_settings_toggle.keybinds", () -> config.cleanProfile.enableKeybinds, value -> config.cleanProfile.enableKeybinds = value, false);
        addDrawableChild(ButtonWidget.builder(startupText(config.cleanProfile.startupProfile), b -> {
            config.cleanProfile.startupProfile = config.cleanProfile.startupProfile.next();
            VanillaSettingsToggleClient.saveConfig();
            rebuild();
        }).dimensions(columnX(1), rowY(3), columnWidth(), 20).build());

        addDrawableChild(new SliderWidget(
            columnX(0), rowY(4), columnWidth(), 20, Text.empty(), config.fullbright.strength
        ) {
            {
                updateMessage();
            }

            @Override
            protected void updateMessage() {
                setMessage(Text.translatable("config.vanilla_settings_toggle.fullbright_strength", Math.round(value * 100.0D)));
            }

            @Override
            protected void applyValue() {
                config.fullbright.strength = value;
                VanillaSettingsToggleClient.saveConfig();
                VanillaSettingsToggleClient.fullbright().recompute(client);
            }
        });

        addDrawableChild(new SliderWidget(
            columnX(1), rowY(4), columnWidth(), 20, Text.empty(), (config.fullbright.transitionSeconds - 0.1D) / 4.9D
        ) {
            {
                updateMessage();
            }

            @Override
            protected void updateMessage() {
                double seconds = 0.1D + value * 4.9D;
                setMessage(Text.translatable("config.vanilla_settings_toggle.transition", String.format(java.util.Locale.ROOT, "%.2f", seconds)));
            }

            @Override
            protected void applyValue() {
                config.fullbright.transitionSeconds = 0.1D + value * 4.9D;
                VanillaSettingsToggleClient.saveConfig();
                VanillaSettingsToggleClient.fullbright().recompute(client);
            }
        });
    }

    private void addCrystalOptions() {
        ModConfig config = VanillaSettingsToggleClient.config();
        addDrawableChild(ButtonWidget.builder(toggleText("config.vanilla_settings_toggle.crystal_master", config.crystalPvp.enabled), b -> {
            VanillaSettingsToggleClient.visuals().toggle(client);
            rebuild();
        }).dimensions(columnX(0), rowY(0), columnWidth(), 20).build());
        addToggle(0, 1, "config.vanilla_settings_toggle.crystal_fullbright", () -> config.crystalPvp.fullbright, value -> config.crystalPvp.fullbright = value, true);
        addToggle(1, 0, "config.vanilla_settings_toggle.low_fire", () -> config.crystalPvp.lowFire, value -> config.crystalPvp.lowFire = value, true);
        addToggle(1, 1, "config.vanilla_settings_toggle.low_shield", () -> config.crystalPvp.lowShield, value -> config.crystalPvp.lowShield = value, true);
        addToggle(2, 0, "config.vanilla_settings_toggle.explosion_particles", () -> config.crystalPvp.disableExplosionParticles, value -> config.crystalPvp.disableExplosionParticles = value, true);
        addToggle(2, 1, "config.vanilla_settings_toggle.explosion_flash", () -> config.crystalPvp.disableExplosionFlash, value -> config.crystalPvp.disableExplosionFlash = value, true);
        addToggle(3, 0, "config.vanilla_settings_toggle.explosion_smoke", () -> config.crystalPvp.disableExplosionSmoke, value -> config.crystalPvp.disableExplosionSmoke = value, true);
        addToggle(3, 1, "config.vanilla_settings_toggle.block_break_particles", () -> config.crystalPvp.disableBlockBreakParticles, value -> config.crystalPvp.disableBlockBreakParticles = value, true);
        addToggle(4, 0, "config.vanilla_settings_toggle.small_totem_animation", () -> config.crystalPvp.smallTotemAnimation, value -> config.crystalPvp.smallTotemAnimation = value, true);
        addToggle(4, 1, "config.vanilla_settings_toggle.totem_animation", () -> config.crystalPvp.disableTotemAnimation, value -> config.crystalPvp.disableTotemAnimation = value, true);
        addToggle(5, 0, "config.vanilla_settings_toggle.disable_damage_tilt", () -> config.crystalPvp.disableDamageTilt, value -> config.crystalPvp.disableDamageTilt = value, true);
        addToggle(5, 1, "config.vanilla_settings_toggle.disable_fov", () -> config.crystalPvp.disableFovEffects, value -> config.crystalPvp.disableFovEffects = value, true);
        addToggle(6, 0, "config.vanilla_settings_toggle.disable_view_bobbing", () -> config.crystalPvp.disableViewBobbing, value -> config.crystalPvp.disableViewBobbing = value, true);
        addDrawableChild(new SliderWidget(
            columnX(1), rowY(6), columnWidth(), 20, Text.empty(), config.crystalPvp.explosionSoundVolume
        ) {
            {
                updateMessage();
            }

            @Override
            protected void updateMessage() {
                setMessage(Text.translatable("config.vanilla_settings_toggle.explosion_volume", Math.round(value * 100.0D)));
            }

            @Override
            protected void applyValue() {
                config.crystalPvp.explosionSoundVolume = value;
                VanillaSettingsToggleClient.saveConfig();
            }
        });
    }

    private void addOverlayOptions() {
        ModConfig config = VanillaSettingsToggleClient.config();
        addToggle(0, 0, "config.vanilla_settings_toggle.remove_fire", () -> config.crystalPvp.removeFireOverlay, value -> config.crystalPvp.removeFireOverlay = value, true);
        addToggle(0, 1, "config.vanilla_settings_toggle.remove_water", () -> config.crystalPvp.removeWaterOverlay, value -> config.crystalPvp.removeWaterOverlay = value, true);
        addToggle(1, 0, "config.vanilla_settings_toggle.remove_lava", () -> config.crystalPvp.removeLavaOverlay, value -> config.crystalPvp.removeLavaOverlay = value, true);
        addToggle(1, 1, "config.vanilla_settings_toggle.remove_powder_snow", () -> config.crystalPvp.removePowderSnowOverlay, value -> config.crystalPvp.removePowderSnowOverlay = value, true);
        addToggle(2, 0, "config.vanilla_settings_toggle.remove_pumpkin", () -> config.crystalPvp.removePumpkinOverlay, value -> config.crystalPvp.removePumpkinOverlay = value, true);
        addToggle(2, 1, "config.vanilla_settings_toggle.remove_portal", () -> config.crystalPvp.removePortalOverlay, value -> config.crystalPvp.removePortalOverlay = value, true);
        addToggle(3, 0, "config.vanilla_settings_toggle.remove_nausea", () -> config.crystalPvp.removeNauseaOverlay, value -> config.crystalPvp.removeNauseaOverlay = value, true);
    }

    private void addToggle(
        int row,
        int column,
        String translationKey,
        BooleanSupplier getter,
        Consumer<Boolean> setter,
        boolean visual
    ) {
        addDrawableChild(ButtonWidget.builder(toggleText(translationKey, getter.getAsBoolean()), b -> {
            boolean lowFireBefore = VanillaSettingsToggleClient.visuals().lowFire();
            setter.accept(!getter.getAsBoolean());
            VanillaSettingsToggleClient.saveConfig();
            if (visual) VanillaSettingsToggleClient.visuals().onConfigChanged(client, lowFireBefore);
            rebuild();
        }).dimensions(columnX(column), rowY(row), columnWidth(), 20).build());
    }

    private Text toggleText(String key, boolean value) {
        return Text.translatable(key).append(": ").append(Text.translatable(value ? "options.on" : "options.off"));
    }

    private Text startupText(ModConfig.StartupProfile profile) {
        return Text.translatable("config.vanilla_settings_toggle.startup")
            .append(": ")
            .append(Text.translatable("config.vanilla_settings_toggle.startup." + profile.name().toLowerCase(java.util.Locale.ROOT)));
    }

    private int columnWidth() {
        return Math.min(190, Math.max(90, (width - 24) / 2));
    }

    private int columnX(int column) {
        int total = columnWidth() * 2 + 4;
        return (width - total) / 2 + column * (columnWidth() + 4);
    }

    private int rowY(int row) {
        return 54 + row * 22;
    }

    private void setPage(Page page) {
        this.page = page;
        rebuild();
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
    }

    private enum Page {
        PROFILES,
        CRYSTAL,
        OVERLAYS
    }
}
