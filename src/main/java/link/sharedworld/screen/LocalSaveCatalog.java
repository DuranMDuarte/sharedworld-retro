package link.sharedworld.screen;


import link.sharedworld.util.J8;import net.minecraft.client.Minecraft;
import link.sharedworld.text.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

final class LocalSaveCatalog {
    private LocalSaveCatalog() {
    }

    static List<LocalSaveOption> discover() {
        // 1.12.2 has no async level-summary API; the saves folder is listed directly, which is also
        // what the modern build falls back to.
        Minecraft minecraft = Minecraft.getMinecraft();
        Path savesRoot = minecraft.mcDataDir.toPath().resolve("saves");
        if (!Files.isDirectory(savesRoot)) {
            return J8.listOf();
        }

        List<LocalSaveOption> saves = new ArrayList<>();
        try (Stream<Path> stream = Files.list(savesRoot)) {
            for (Path candidate : stream.collect(java.util.stream.Collectors.toList())) {
                if (!Files.isDirectory(candidate) || !Files.exists(candidate.resolve("level.dat"))) {
                    continue;
                }
                try {
                    saves.add(new LocalSaveOption(
                            candidate.getFileName().toString(),
                            candidate.getFileName().toString(),
                            candidate,
                            Files.getLastModifiedTime(candidate).toMillis(),
                            Files.isRegularFile(candidate.resolve("icon.png")) ? candidate.resolve("icon.png") : null,
                            Component.literal("")
                    ));
                } catch (IOException ignored) {
                }
            }
        } catch (IOException ignored) {
            return J8.listOf();
        }

        saves.sort(Comparator.comparingLong(LocalSaveOption::lastModifiedMillis).reversed());
        return saves;
    }

    static final class LocalSaveOption {
        private final String id;
        private final String displayName;
        private final Path directory;
        private final long lastModifiedMillis;
        private final Path iconPath;
        private final Component metadata;

        public LocalSaveOption(String id, String displayName, Path directory, long lastModifiedMillis, Path iconPath, Component metadata) {
            this.id = id;
            this.displayName = displayName;
            this.directory = directory;
            this.lastModifiedMillis = lastModifiedMillis;
            this.iconPath = iconPath;
            this.metadata = metadata;
        }

        public String id() {
            return this.id;
        }

        public String displayName() {
            return this.displayName;
        }

        public Path directory() {
            return this.directory;
        }

        public long lastModifiedMillis() {
            return this.lastModifiedMillis;
        }

        public Path iconPath() {
            return this.iconPath;
        }

        public Component metadata() {
            return this.metadata;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            LocalSaveOption other = (LocalSaveOption) o;
            return java.util.Objects.equals(this.id, other.id) && java.util.Objects.equals(this.displayName, other.displayName) && java.util.Objects.equals(this.directory, other.directory) && this.lastModifiedMillis == other.lastModifiedMillis && java.util.Objects.equals(this.iconPath, other.iconPath) && java.util.Objects.equals(this.metadata, other.metadata);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(this.id, this.displayName, this.directory, this.lastModifiedMillis, this.iconPath, this.metadata);
        }

        @Override
        public String toString() {
            return "LocalSaveOption[" + "id=" + this.id + ", " + "displayName=" + this.displayName + ", " + "directory=" + this.directory + ", " + "lastModifiedMillis=" + this.lastModifiedMillis + ", " + "iconPath=" + this.iconPath + ", " + "metadata=" + this.metadata + "]";
        }

    
    }
}
