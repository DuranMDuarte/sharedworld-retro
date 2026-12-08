package link.sharedworld.platform;

import link.sharedworld.api.SharedWorldModels.HostModDto;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Forge 1.12.2 implementation of the loader seam. */
public final class ForgePlatform implements SharedWorldPlatform {
    /** Mods that are the game/loader themselves or SharedWorld, never recorded as gameplay mods. */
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
            if (EXCLUDED.contains(container.getModId())) {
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
