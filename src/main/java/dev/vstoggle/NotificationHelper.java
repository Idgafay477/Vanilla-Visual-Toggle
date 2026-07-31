package dev.vstoggle;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.text.Text;

import java.util.List;

/** Sends a compact action-bar notice and a wrapped Minecraft-style toast. */
public final class NotificationHelper {
    private static final SystemToast.Type PROFILE_TOAST = new SystemToast.Type(6500L);

    private NotificationHelper() {
    }

    public static void profile(MinecraftClient client, Text title, List<String> details) {
        show(client, PROFILE_TOAST, title, details);
    }

    public static void warning(MinecraftClient client, String detail) {
        show(client, PROFILE_TOAST, Text.translatable("toast.vanilla_settings_toggle.warning"), List.of(detail));
    }

    public static void status(MinecraftClient client, String detail) {
        show(client, PROFILE_TOAST, Text.literal(detail), List.of(detail));
    }

    private static void show(MinecraftClient client, SystemToast.Type type, Text title, List<String> details) {
        if (!client.isOnThread()) {
            client.execute(() -> show(client, type, title, details));
            return;
        }

        if (client.player != null) client.player.sendMessage(title, true);
        Text body = Text.literal(String.join(" • ", details));
        client.getToastManager().add(SystemToast.create(client, type, title, body));
    }
}
