package link.sharedworld.platform;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import link.sharedworld.api.SharedWorldModels.HostModDto;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Forge 1.7.10 implementation of the loader seam. */
public final class ForgePlatform implements SharedWorldPlatform {
    /**
     * Mods that are the game/loader themselves or SharedWorld, never recorded as gameplay mods.
     * Compared lower-case: 1.7.10 registers them as "mcp", "FML" and "Forge".
     */
    private static final Set<String> EXCLUDED = new HashSet<String>(java.util.Arrays.asList(
            "minecraft", "mcp", "fml", "forge", "sharedworld", "sharedworld-retro"));

    @Override
    public Path configDir() {
        return Loader.instance().getConfigDir().toPath();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return Loader.isModLoaded(modId);
    }

    @Override
    public Optional<String> modVersion(String modId) {
        ModContainer container = Loader.instance().getIndexedModList().get(modId);
        return container == null ? Optional.<String>empty() : Optional.ofNullable(container.getVersion());
    }

    @Override
    public List<HostModDto> gameplayMods() {
        List<HostModDto> mods = new ArrayList<HostModDto>();
        for (ModContainer container : Loader.instance().getActiveModList()) {
            if (EXCLUDED.contains(container.getModId().toLowerCase(Locale.ROOT))) {
                continue;
            }
            mods.add(new HostModDto(container.getModId(), container.getName()));
        }
        Collections.sort(mods, new Comparator<HostModDto>() {
            @Override
            public int compare(HostModDto a, HostModDto b) {
                return a.id().compareTo(b.id());
            }
        });
        return mods;
    }
}
