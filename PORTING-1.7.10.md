# Port 1.12.2 -> 1.7.10 (Forge 10.13.4.1614, GTNH RetroFuturaGradle)

Branch `forge-1.7.10`, created from `forge-1.12.2`. **Nothing here has been compiled yet**: the work was
done without a Gradle/JDK environment, only against knowledge of the 1.7.10 MCP stable_12 API. Expect the first
`./gradlew build` to report errors; the list below says where.

## Done

| Area | Files |
|---|---|
| Build | `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `dependencies.gradle`, `repositories.gradle`, `addon.gradle` (lang rename `xx_yy.lang` -> `xx_YY.lang`), `.java-version`, `gradle/*`, `src/main/resources/mcmod.info` |
| Entry/events | `SharedWorldMod`, `SharedWorldForgeEvents` (handlers registered on both `MinecraftForge.EVENT_BUS` and `FMLCommonHandler.bus()`) |
| Seam | `platform/ForgePlatform`, `versioned/*` (`ClientCompat`, `ServerTaskCompat`, `HostPermissionsCompat`, `ServerSettingsCompat`, `ServerPublishCompat`, `WorldFlushCompat`, `ConnectCompat`, `FileDialogCompat`, `CommandPermissionCompat`, new `Reflect`) |
| Other | `SharedWorldClient`, `command/SharedWorldCommands`, `integration/E4mcDomainTracker`, `text/LangFallback`, `host/WorldSettingsApplier`, `host/WorldSettingsReader`, `host/WorldSnapshotCaptureCoordinator`, `host/SharedWorldPublishedJoinModePolicy` |

Unchanged on purpose (same API in 1.7.10): `NbtCompat`, `EntityFlushCompat`, `WorldOpenCompat`, everything under `api/`,
`sync/`, `realtime/`, `util/`, `progress/`, `HostGameRulesSync`, `HostWorldBootstrap`, `HostEnvironmentCheck`, `SharedWorldServerIdentity`.

Build note: `gradle-wrapper.jar` is still the one from the 1.12.2 branch (binary, cannot be pushed through the API).
If `./gradlew` complains, copy `gradle/wrapper/gradle-wrapper.jar` from GTNewHorizons/ExampleMod1.7.10.

## Still on 1.12.2 API (will not compile yet)

Needs the substitutions in the cheat sheet below. Edits are mechanical but touch large files.

`host/SharedWorldHostingManager` (100 KB) - only these spots:
- `MinecraftClientWorldGate`: `minecraft.world` -> `minecraft.theWorld` (x3), `minecraft.getConnection()` -> `minecraft.getNetHandler()` (x2),
  `minecraft.addScheduledTask(...)` -> `ClientCompat.runOnClientThread(...)`
- `isClientReadyForPublish`: `player` -> `thePlayer`, `world` -> `theWorld`, `getConnection()` -> `getNetHandler()`
- `MinecraftWorldOpenController.openExistingWorld`: `Minecraft.getMinecraft().addScheduledTask(...)` -> `ClientCompat.runOnClientThread(...)`
- `uploadSnapshot`: nothing to change; remove the unused `net.minecraft.util.HttpUtil` import if the compiler complains

`host/SharedWorldReleaseCoordinator` (80 KB), `SharedWorldSessionCoordinator` (53 KB), `SharedWorldPlaySessionTracker`,
`SharedWorldPresenceManager`, `SharedWorldClientLifecycleRouter`, `SharedWorldDisconnectFlow`, `SharedWorldDisconnectHook`,
`SharedWorldGuestRuntimeWatcher`, `SharedWorldGuestCacheWarmer`, `SharedWorldCustomIconStore`, `SharedWorldText`, `text/Component`:
not read yet; look for `Minecraft` members, `TextComponent*`, `GameType`, `getConnection()`, `addScheduledTask`.

`screen/*` (all 27 files, ~190 KB): GUI layer, see GUI notes below.

`stubs/` and `tools/check.sh` still describe the 1.12.2 API; the 1.7.10 equivalent has to be written (or use the real Gradle build).

## API cheat sheet 1.12.2 -> 1.7.10

Client
- `mc.world` -> `mc.theWorld`, `mc.player` -> `mc.thePlayer`, `mc.getConnection()` -> `mc.getNetHandler()`, `mc.gameDir` -> `mc.mcDataDir`
- `mc.addScheduledTask(r)` -> `ClientCompat.runOnClientThread(r)`; `mc.isCallingFromMinecraftThread()` -> `ClientCompat.isClientThread()`
- `mc.getSession().getProfile().getId()` -> `ClientCompat.playerUuid()`, `getToken()` -> `ClientCompat.accessToken()`
- `sender.sendMessage(ITextComponent)` -> `addChatMessage(IChatComponent)`

Server
- `server.getPlayerList()` -> `server.getConfigurationManager()`, `server.worlds` -> `server.worldServers`, `getWorld(0)` -> `worldServerForDimension(0)`
- `server.addScheduledTask(r)` -> `ServerTaskCompat.run(server, r)`; `submit` -> `ServerTaskCompat.submit(server, supplier)`
- `player.connection.disconnect(...)` -> `player.playerNetServerHandler.kickPlayerFromServer(String)`
- `world.provider.getDimension()` -> `world.provider.dimensionId`

Text
- `ITextComponent` -> `IChatComponent`, `TextComponentString` -> `ChatComponentText`, `TextComponentTranslation` -> `ChatComponentTranslation`,
  `TextFormatting` -> `EnumChatFormatting`, `getStyle()` -> `getChatStyle()`
- `net.minecraft.world.GameType` -> `net.minecraft.world.WorldSettings.GameType`

GUI (screen/*)
- `GuiTextField(id, font, x, y, w, h)` -> `GuiTextField(font, x, y, w, h)` (no id)
- `GlStateManager.*` does not exist: use `org.lwjgl.opengl.GL11`
- `new ScaledResolution(mc)` -> `new ScaledResolution(mc, mc.displayWidth, mc.displayHeight)`
- button click sound: `mc.getSoundHandler().playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F))`
- `buttonList` is a raw `List` (GTNH generic injection may type it as `List<GuiButton>`)
- `mouseClicked`, `keyTyped`, `actionPerformed`, `drawScreen`, `initGui`, `drawRect`, `drawCenteredString` keep their 1.12.2 signatures

Events (already applied in `SharedWorldForgeEvents`)
- Package `net.minecraftforge.fml.*` -> `cpw.mods.fml.*`; tick/login/network events live on `FMLCommonHandler.instance().bus()`
- Event fields are public (`event.gui`, `event.button`, `event.message`, `event.command`), not getters

## Things to verify at the first run

1. `Loader.instance().getConfigDir()` exists (used by `ForgePlatform`).
2. `Session.getSessionID()` really returns `token:<accessToken>:<uuid>` (used by `ClientCompat.accessToken()`).
3. SRG names reached through `Reflect`: `func_152605_a` (op), `func_152610_b` (deop), `func_152596_g` (is op), `func_152608_h` (ban list),
   `func_152692_d`/`func_152684_c` (UserList has/remove), `func_72371_a` (whitelist on/off).
4. `WorldServer.levelSaving` means "saving disabled" (used by `WorldFlushCompat`).
5. `World.difficultySetting` is writable and the integrated server does not overwrite it from the client options each tick.
6. `ServerTickEvent` keeps firing while the integrated server is LAN-published (needed by `ServerTaskCompat`); it does not fire while the game is paused.
7. `ClientConnectedToServerEvent` fires early enough that `getNetHandler()` is non-null one tick later.
8. `DATA_VERSION = 0` in `ClientCompat` (1.7.10 level.dat has no DataVersion): check how `WorldVersionGatePolicy` treats it.
9. Requires Java 8+ at runtime (CompletableFuture, java.nio.file); GTNH packs satisfy this.
