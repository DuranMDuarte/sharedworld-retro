# SharedWorld — Progresso do Port para Forge 1.7.10

Branch: `forge-1.7.10` (a `forge-1.12.2` permanece intocada e serve só como referência).
Estado: port completo, commitado na branch `forge-1.7.10` (build e execução validadas pelo mantenedor).

## Estado atual

- `./gradlew build` **conclui com sucesso** (`BUILD SUCCESSFUL`).
- `compileJava` sem erros; `jar`, `reobfJar` e `assemble` executam.
- Artefatos gerados em `build/libs/`:
  - `sharedworld-0.1.0-1.7.10.jar` (mod reobfuscado), além dos `-dev` e `-sources`
- A versão é fixa (`0.1.0-1.7.10`, `gtnh.modules.gitVersion = false`), sem sufixo de hash/`dirty`.
- `addon.gradle` renomeia `xx_yy.lang` para `xx_YY.lang` no empacotamento (1.7.10 é case-sensitive).
- O header `x-sharedworld-version` enviado ao backend é `0.5.4+retro-0.1.0-1.7.10`.
- Infraestrutura GTNH preservada: RetroFuturaGradle, `build.gradle.kts`, `mcmod.info`, Forge
  `10.13.4.1614`, MCP `stable_12`, Java 8 como source/target.
- e4mc Retro preservado (mod id `e4mc_retro_minecraft`); nenhuma troca por e4all.

## O que foi corrigido nesta sessão

| Arquivo / área | Correção |
|---|---|
| `SharedWorldMod` | Removido `clientSideOnly = true` do `@Mod` (atributo inexistente no Forge 1.7.10); entrada continua client-only por checagem de `Side` em `init`. |
| `screen/BaseScreen` | `GuiTextField(font, x, y, w, h)` (sem id); `fontRenderer` → `fontRendererObj`; assinaturas de `actionPerformed`, `keyTyped` e `mouseClicked` sem `throws IOException` (a `GuiScreen` 1.7.10 não declara). |
| `screen/SharedWorldScreen`, `screen/EditSharedWorldScreen` | `handleMouseInput()` sem `throws IOException`. |
| `screen/*` (9 arquivos) | `this.fontRenderer` → `this.fontRendererObj`. |
| `screen/IconRenderer` | `GlStateManager` substituído por `GL11`; `Gui.drawScaledCustomSizeModalRect` → `Gui.func_152125_a` (mesma assinatura). |
| `screen/*`, `SharedWorldCustomIconStore`, `sync/ManagedWorldStore`, `screen/LocalSaveCatalog` | `Minecraft.gameDir` → `Minecraft.mcDataDir`. |
| `SharedWorldCoordinatorSupport`, `SharedWorldPresenceManager`, `SharedWorldGuestCacheWarmer`, `SharedWorldGuestRuntimeWatcher`, `SharedWorldClientLifecycleRouter` | `world` → `theWorld`; `getConnection()` → `getNetHandler()`; `addScheduledTask` → `ClientCompat.runOnClientThread`. |
| `SharedWorldSessionCoordinator`, `host/SharedWorldReleaseCoordinator` | `addScheduledTask` → `ClientCompat.runOnClientThread`. |
| `host/SharedWorldHostingManager` | `theWorld` / `thePlayer` / `getNetHandler()` / `ClientCompat.runOnClientThread` nos pontos de gate, prontidão e abertura de mundo. |
| `realtime/HostRosterReporter` | `PlayerList`/`getPlayers()` → `ServerConfigurationManager.playerEntityList`; `getName()` → `getGameProfile().getName()`. |
| `host/SharedWorldServerIdentity` | `getDataDirectory()` é `protected` em 1.7.10 → `server.getFile("saves")`. |
| `sync/WorldCanonicalizer` | `NBTBase.copy()` retorna `NBTBase` em 1.7.10 → casts explícitos para `NBTTagCompound`. |
| `versioned/ClientCompat` | Nome SRG de `disableAutoRead` corrigido de `func_150434_a` para `func_150721_g` (conferido no `methods.csv` do MCP stable_12). |
| `versioned/ServerSettingsCompat` | `setDifficulty` agora também chama `setAllowedSpawnTypes`, como o `func_147139_a` vanilla, para PEACEFUL parar spawns hostis de imediato. |
| `versioned/ServerPublishCompat` | Sem game mode explícito, usa o game type atual do `WorldInfo` (o `IntegratedServer.getGameType()` lê o `WorldSettings` de lançamento e pode ficar desatualizado após `setDefaultGameMode`). |

## Correções de feedback em runtime (03/12/2026)

| Problema | Correção |
|---|---|
| Ícones apareciam como checkerboard roxo/preto; log: `FileNotFoundException: minecraft:textures/misc/unknown_server.png` | O 1.7.10 não possui esse asset (foi adicionado depois). `IconRenderer` agora gera um placeholder 64x64 via `DynamicTexture` (fundo escuro + "?") na primeira necessidade, em vez de ligar a textura inexistente. |
| Seletor de ícone só abria uma vez | `FileDialogCompat` foi reescrito: usa `invokeLater` (sem bloquear a thread do jogo com `invokeAndWait`), mostra o `JFileChooser` dentro de um `JDialog` modal com owner persistente e `setAlwaysOnTop(true)`, e limpa o guard `OPEN` no `finally` quando o diálogo fecha. Antes o diálogo podia ficar atrás da janela do jogo e o guard ficava travado. |
| A mensagem do e4mc era removida do chat ao abrir o mundo | `E4mcDomainTracker` agora apenas lê o domínio; `hideAnnouncement`/`sweepDrawn` foram removidos e o handler `ClientChatReceivedEvent` não cancela mais a mensagem. O domínio continua sendo capturado para o join target. |

## Verificações de API feitas contra as fontes 1.7.10 decompiladas

- `Session.getSessionID()` retorna `"token:" + token + ":" + playerID`; `getPlayerID()` existe.
- `Minecraft`: `theWorld`, `thePlayer`, `getNetHandler()`, `mcDataDir`, `launchIntegratedServer(String,String,WorldSettings)`,
  `loadWorld(WorldClient)`, `currentScreen`, fila de tarefas em `scheduledTasks`/`field_152351_aB`.
- `MinecraftServer`: `getFile(String)`, `worldServers`, `getConfigurationManager()`, `worldServerForDimension(0)`,
  `isPVPEnabled()`, `setAllowPvp(boolean)`.
- `ServerConfigurationManager`: `playerEntityList`, `func_152605_a` (`addOp`), `func_152610_b` (`removeOp`),
  `func_152596_g` (`canSendCommands`), `func_152608_h` (`getBannedPlayers`), `func_72371_a` (`setWhiteListEnabled`).
- `UserList`: `func_152692_d` (`hasEntry`) e `func_152684_c` (`removeEntry`); `UserListBans` converte `GameProfile` para UUID.
- `WorldServer.levelSaving`: `true` = **salvamento desabilitado** (`/save-off`), confirmado em `CommandSaveOff`/`CommandSaveOn`;
  `WorldFlushCompat` zera durante o flush e restaura.
- `WorldServer.difficultySetting` é público e gravável; o servidor integrado o inicializa a partir da opção do cliente
  e o SharedWorld reaplica os settings do backend depois.
- `ThreadedFileIOBase.threadedIOInstance.waitForFinish()` existe e é público.
- `IntegratedServer`: `getPublic()`, `shareToLAN(WorldSettings.GameType, boolean)`, `getGameType()`;
  `MinecraftServer.getServerPort()` e `NetworkSystem.addLanEndpoint(InetAddress,int)` existem.
- `GuiScreenWorking`, `GuiMainMenu`, `GuiConnecting(GuiScreen, Minecraft, ServerData)` e `ServerData(String,String)` existem.
- `GuiNewChat`: `chatLines` (`field_146252_h`) e a lista desenhada `field_146253_i`; `ChatLine` expõe o componente
  por um getter sem argumentos que retorna `IChatComponent` (`func_151461_a`/`getChatComponent`) — o tracker procura por tipo.
- Eventos FML 1.7.10: `TickEvent.ServerTickEvent`, `TickEvent.ClientTickEvent`,
  `FMLNetworkEvent.ClientConnectedToServerEvent` e `PlayerEvent.PlayerLoggedInEvent` no `FMLCommonHandler.bus()`;
  `GuiScreenEvent`, `ClientChatReceivedEvent` e `CommandEvent` no `MinecraftForge.EVENT_BUS`.
- `FMLCommonHandler.getEffectiveSide()` usa o nome da thread (`"Server thread"` → `SERVER`), o que valida o
  `ServerTaskCompat.isServerThread()`.

### e4mc Retro 1.7.x

- Fonte conferida na branch `1.7.x` de `xhyrom/e4mc-retro`:
  - mod id `e4mc_retro_minecraft`;
  - chave `text.e4mc_minecraft.domainAssigned`;
  - mixin em `NetworkSystem.addLanEndpoint`, criando um relay local e uma `QuiclimeSession`;
  - requer Java 8.
- O caminho normal de publicação (`requestedPort == 0`, modo E4MC) chama `shareToLAN` uma única vez, portanto
  cria exatamente uma sessão e4mc.
- O anúncio do e4mc **não** é mais ocultado: `E4mcDomainTracker` só lê o domínio (tick + `ClientChatReceivedEvent`), a mensagem continua no chat.

## Pontos de atenção / riscos conhecidos

1. **Endereço de join customizado + e4mc instalado**: `ServerPublishCompat` precisa abrir o port fixo *e* o
   `shareToLAN` abre outro endpoint; o mixin do e4mc cria uma sessão por chamada de `addLanEndpoint`.
   Funcionalmente o port fixo é aberto (que é o que o endereço customizado usa), mas a primeira sessão e4mc
   pode ficar órfã e gerar um anúncio extra. Isso só afeta quem usa endereço customizado com e4mc instalado;
   não afeta o modo E4MC normal. Testar em runtime antes de considerar fechado.
2. **`ServerTickEvent` não dispara com o jogo pausado**. Em singleplayer o servidor só continua tickando depois
   que `shareToLAN` marca `isPublic`; tarefas de `ServerTaskCompat` enfileiradas antes da publicação rodam
   quando o servidor voltar a tickar (logo após a publicação). Não há fila nativa em `MinecraftServer` 1.7.10.
3. **Dificuldade no 1.7.10**: `WorldInfo` não guarda dificuldade (diferente de 1.12.2); o servidor integrado
   parte da opção local do cliente e o SharedWorld reaplica o valor do backend após o host ficar live.
   Testar reabertura de mundo e troca de dificuldade pelo painel.
4. **`DATA_VERSION = 0`**: snapshots de 1.7.10 não têm DataVersion (introduzido no 1.9). O gate
   `WorldVersionGatePolicy` só bloqueia snapshots com data version maior; snapshots antigos/desconhecidos
   continuam permitidos. Testar host de mundo criado em versão mais nova (deve bloquear com mensagem clara).
5. **Java 8+ em runtime** é necessário (CompletableFuture, `java.nio.file`); o pack GTNH já fornece.
6. **Mixin loader**: o e4mc Retro 1.7.x depende de um loader de Mixin compatível (ex.: UniMixins/GTNHMixins).
   O SharedWorld não empacota nem substitui esse loader; validar no pack de teste.

## Próximos passos (dependem de executar o jogo)

Não foi possível rodar `runClient` neste ambiente (sem sessão gráfica). A build foi validada, mas os fluxos
abaixo ainda precisam de teste manual:

- [ ] Subir cliente Forge 1.7.10 com o jar + e4mc Retro e abrir o botão SharedWorld no multiplayer.
- [ ] Criar mundo compartilhado, publicar, entrar com um segundo cliente pelo domínio e4mc.
- [ ] Testar host handoff (host sai e outro membro assume), reconexão de guest e tela de recuperação.
- [ ] Testar Save and Quit no menu de pausa (release gracioso) e fechamento abrupto.
- [ ] Testar endereço customizado (VPN/Tailscale) com e4mc instalado e sem e4mc.
- [ ] Testar permissões: owner/operator/member, `/ban`, `/pardon`, `/whitelist`, ops via reflection.
- [ ] Testar settings: dificuldade, game mode, PvP, keepInventory, mobGriefing, doDaylightCycle e weather cycle.
- [ ] Testar snapshot/flush: upload inicial, download por guest, backup e restauração.
- [ ] Verificar logs de SRG em produção (jar reobfuscado) para `func_152605_a`, `func_152608_h`,
      `func_152692_d`, `func_72371_a`, `func_150721_g`.

## Arquivos alterados no port (commit 41a807d)

`SharedWorldMod`, `SharedWorldCoordinatorSupport`, `SharedWorldPresenceManager`,
`SharedWorldGuestCacheWarmer`, `SharedWorldGuestRuntimeWatcher`, `SharedWorldClientLifecycleRouter`,
`SharedWorldSessionCoordinator`, `SharedWorldCustomIconStore`, `SharedWorldForgeEvents` (já portado),
`host/SharedWorldHostingManager`, `host/SharedWorldReleaseCoordinator`, `host/SharedWorldServerIdentity`,
`realtime/HostRosterReporter`, `sync/ManagedWorldStore`, `sync/WorldCanonicalizer`,
`screen/Async`, `screen/BaseScreen`, `screen/CreateSharedWorldScreen`, `screen/EditSharedWorldScreen`,
`screen/HostEnvironmentWarningScreen`, `screen/IconRenderer`, `screen/LocalChangesConflictScreen`,
`screen/LocalSaveCatalog`, `screen/RedeemInviteScreen`, `screen/ReleaseDriveReconnectScreen`,
`screen/SharedWorldOptionsScreen`, `screen/SharedWorldSavingScreen`, `screen/SharedWorldScreen`,
`versioned/ClientCompat`, `versioned/ServerPublishCompat`, `versioned/ServerSettingsCompat`.

## Como reproduzir a build

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
.\gradlew.bat build --console=plain
```

O Gradle 9.7.1 provisiona o daemon JDK 25 automaticamente; o source/target do mod continua Java 8.
