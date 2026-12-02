package link.sharedworld;


import link.sharedworld.util.J8;

import java.util.Objects;
import java.util.UUID;

public final class RuntimePlayerIdentity {
    private RuntimePlayerIdentity() {
    }

    public static String resolveBackendPlayerUuidWithHyphens(UUID profileId) {
        Objects.requireNonNull(profileId, "profileId");
        return resolveBackendPlayerUuidWithHyphens(System.getProperty("sharedworld.devPlayerUuid"), profileId);
    }

    static String resolveBackendPlayerUuidWithHyphens(String configuredDevPlayerUuid, UUID runtimeProfileUuid) {
        Objects.requireNonNull(runtimeProfileUuid, "runtimeProfileUuid");
        if (configuredDevPlayerUuid == null || J8.isBlank(configuredDevPlayerUuid)) {
            return runtimeProfileUuid.toString();
        }

        String normalizedDevUuid = CanonicalPlayerIdentity.normalizeUuidWithHyphens(
                configuredDevPlayerUuid,
                "dev player UUID"
        );
        String runtimeUuid = runtimeProfileUuid.toString();
        if (!CanonicalPlayerIdentity.sameUuid(normalizedDevUuid, runtimeUuid)) {
            throw new IllegalStateException(
                    "SharedWorld dev player UUID override does not match the running Minecraft profile UUID. "
                            + "Launch the dev client with --uuid=" + normalizedDevUuid
                            + " so backend auth and in-game playerdata use the same identity."
            );
        }
        return normalizedDevUuid;
    }
}
