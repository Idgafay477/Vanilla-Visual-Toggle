# Vanilla-Visual-Toggle

A client-only Fabric mod for Minecraft Java Edition **1.21.11**. It provides a reversible Clean/PvP profile, a separate Crystal PvP visual mode, smooth Fullbright, two configurable profile keys, and a Mod Menu screen.

No server installation is required. The mod does not change packets, reach, hitboxes, collision, timing, damage, or any other gameplay mechanic.

## Requirements

- Minecraft Java Edition 1.21.11
- Java 21
- Fabric Loader 0.19.3 or newer
- Fabric API 0.141.5+1.21.11 or newer
- Optional: Mod Menu 17.0.0 (to open the in-game configuration screen)
- Optional: AppleSkin 3.0.8 for 1.21.11

Copy `Vanilla-Visual-Toggle-1.0.5.jar` and Fabric API into the client `mods` folder. Do not install this mod on the server.

## Keys

- **Right Shift**: toggle Clean Profile (the action occurs on key release so this key can also form the Crystal chord)
- **Ö-position key**: toggle Clean Profile; GLFW calls this the semicolon key, so it displays/acts as Ö on a German layout and `;` on layouts without Ö
- **Shift + Ö-position key**: toggle Crystal PvP Mode immediately

Only the two Clean bindings are registered, both with unique IDs and both editable under Controls. The chord reuses the second binding, avoiding a duplicate/conflicting third registration. A press-cycle latch prevents a chord or two simultaneous keys from toggling Clean twice.

## Clean Profile

On activation, the mod writes a durable restore point before changing anything. Configurable actions are:

- enable AppleSkin's saturation overlay and held-food hunger/saturation preview;
- fade Fullbright in;
- disable every optional resource pack while Fabric/Minecraft keeps required packs enabled;
- enable View Bobbing;
- set Damage Tilt strength to 100%;
- set FOV Effects to 100%.

On restoration, every value that was changed is restored from the snapshot. Resource-pack IDs and their exact enabled order are saved. Missing pack IDs are reported and skipped; pack files are never edited, moved, or deleted. `GameOptions.refreshResourcePacks` is called once after the complete pack change, which is Minecraft's single options-sync/reload path.

The JSON runtime snapshot survives restarts. Startup behavior can be set to Normal, Clean, or Last Used.

## Crystal PvP Mode

Every Crystal visual is a client render toggle and takes effect without a resource reload:

- **Low Fire** starts from the four animated normal/soul-fire sheets supplied in `Lowfire+.zip` (credited in its metadata to rebonok), with the white-hot spots recolored into the matching orange/cyan palette. The animated outer perimeter is reduced by only a few percent, while the crossed middle flame is restored at 60% width and 58% height so it stays smaller than the outer flame. The same slightly smaller look is used for the first-person overlay. The sprites are private to the mod, so other resource-pack textures stay active; switching Low Fire off immediately restores the selected pack's original fire model and sprites. Low Fire also hides ambient smoke while keeping the crackle sound. It changes no fire block state or hitbox and never reloads resources when toggled.
- **Low Shield** translates only an actively blocking shield downward. It never scales the shield and never modifies swords, crystals, obsidian, totems, food, tools, weapons, or other held items.
- **Explosion Particles / Flash / Smoke** skip only the visual calls in the client explosion packet. No replacement smoke is spawned; player knockback still executes. Explosion audio defaults to 25% volume and is configurable from 0-100%.
- **Block-Break Particles** hides the destruction burst and mining-hit chips, but keeps block crack progress.
- **Totem Pop Animation** is reduced to 45% of its normal floating-item size by default, with a separate option to hide it completely. Sound, particles, status effects, and gameplay remain.
- **Overlay Removal** provides separate Fire, Water, Lava, Powder Snow, Pumpkin, Portal, and Nausea switches.
- **View Bobbing** suppresses the render-time bob while Crystal PvP Mode is active without changing the saved Minecraft option.
- **Damage Tilt** makes the hurt-tilt strength render as zero while preserving the death camera roll and underlying option.
- **FOV Effects** makes the render-time FOV-effect strength zero for sprint/speed/bow/item-use and fluid narrowing while preserving the saved option and spyglass zoom.

Minecraft 1.21.11 has no separate lava screen quad; the Lava switch maps lava submersion to normal atmospheric fog. Its result is the expected clear lava view, implemented purely in rendering.

Explosion packets do not expose whether the source was a crystal, TNT, bed, respawn anchor, creeper, or another explosion. Therefore the explosion visual switches necessarily apply to all explosion sources. Large explosion “flash” and explosion sprites also share the same emitter in vanilla, so those two switches overlap for large explosions.

A replacement renderer that bypasses both Fabric Renderer API model emission and vanilla's block-model renderer would need a renderer-specific Low Fire integration. Fabric's default Indigo renderer uses the exact bundled Lowfire+ sprites; the vanilla-renderer fallback uses a half-height animated geometry approximation without adding a renderer-specific dependency.

If Clean Profile and Crystal PvP Mode are active together, Crystal's render-only View Bobbing, Damage Tilt, and FOV suppression takes visual precedence. The saved vanilla options are still restored exactly when Clean Profile ends. Crystal PvP mode changes are intentionally silent and do not create a toast or action-bar message.

## Smooth Fullbright

Fullbright is requested by Clean Profile and, by default, Crystal PvP Mode. If either remains active, it stays on; it fades out only after both release it.

- default transition: 1.25 seconds;
- configurable duration: 0.1–5.0 seconds;
- configurable strength: 0–100%;
- ease-in-out cubic interpolation sampled by the lightmap each rendered frame;
- reversing mid-transition starts from the current visible strength, with no snap;
- no resource reload and no potion/status effect;
- the player's gamma option is never used as the effect and is never overwritten by Fullbright.

Minecraft 1.21.11 validates gamma to the vanilla 0.0–1.0 range, so an unsafe out-of-range gamma hack cannot provide true Fullbright. This mod instead blends a virtual night-vision contribution directly into the client lightmap and fades darkness/world-darkening contributions. Clean Profile persists the exact pre-activation gamma in its crash-safe snapshot; Crystal Fullbright needs no gamma recovery because it never changes the option, even across a restart.

## AppleSkin behavior and limitation

AppleSkin has no public API method that can enable its overlays. The mod uses AppleSkin 3.x's public live configuration object (`showSaturationHudOverlay` and `showFoodValuesHudOverlay`) without reflection, saves both old booleans, and restores them exactly. The integration class is loaded only when Fabric reports AppleSkin installed, and any missing/incompatible class is handled as unavailable.

AppleSkin's overlays render on a vanilla multiplayer server, but AppleSkin documents that exact live saturation/exhaustion synchronization on remote multiplayer requires AppleSkin or a compatible plugin on the server. This limitation belongs to AppleSkin data synchronization; Vanilla-Visual-Toggle itself remains fully client-only and never requires server installation.

AppleSkin only draws restored-hunger preview icons when the held food can add hunger. With a completely full hunger bar, there are no empty hunger icons to preview; this is normal AppleSkin behavior rather than a failed toggle.

If AppleSkin's own configuration is already corrupt badly enough to stop AppleSkin from initializing, Fabric may fail that mod before this integration runs. Vanilla-Visual-Toggle can safely skip a missing or incompatible live AppleSkin instance, but it cannot repair another mod's damaged configuration file.

## Configuration

With Mod Menu installed, open **Mods → Vanilla-Visual-Toggle → Configure**. The vanilla-widget screen has Profiles, Crystal PvP, and Overlays pages. The AppleSkin switch applies its saturation and held-food hunger overlays immediately and reports when AppleSkin is missing. All settings are stored at:

```text
config/vanilla-settings-toggle.json
```

Writes use a temporary file and atomic replacement where supported. A malformed configuration is moved to a timestamped `.broken-*` backup and defaults are regenerated.

Normal restoration is transactional. Its snapshot is retained while a resource reload is in progress and remains retryable if a pack is missing, AppleSkin cannot be restored, the config cannot be committed, or Minecraft falls back after a pack-load failure.

## Build

The project includes the Gradle wrapper. With Java 21 selected:

```powershell
.\gradlew.bat clean build
```

The production artifact is written to `build/libs/Vanilla-Visual-Toggle-1.0.5.jar`. Mod Menu and AppleSkin are compile-only optional dependencies and are not bundled into the JAR.

Pinned build toolchain:

- Gradle 9.2.1
- Fabric Loom Remap 1.14.10
- Yarn 1.21.11+build.6
- Fabric Loader 0.19.3
- Fabric API 0.141.5+1.21.11

## License

MIT
