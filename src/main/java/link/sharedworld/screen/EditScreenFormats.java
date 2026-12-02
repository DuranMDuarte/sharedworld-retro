package link.sharedworld.screen;


import link.sharedworld.util.J8;import link.sharedworld.SharedWorldText;
import link.sharedworld.api.SharedWorldModels.StorageUsageSummaryDto;
import link.sharedworld.api.SharedWorldModels.WorldDetailsDto;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Pure display formatting for the edit screen's detail panels. */
final class EditScreenFormats {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private EditScreenFormats() {
    }

    static String formatRole(String role) {
        return SharedWorldText.string("owner".equalsIgnoreCase(role)
                ? "screen.sharedworld.role_owner"
                : "screen.sharedworld.role_member");
    }

    static String blankOr(String value, String fallback) {
        return value == null || J8.isBlank(value) ? fallback : value;
    }

    static String formatTimestamp(String value) {
        if (value == null || J8.isBlank(value)) {
            return "";
        }
        try {
            return DATE_FORMAT.format(Instant.parse(value).atZone(ZoneId.systemDefault()));
        } catch (Exception ignored) {
            return value;
        }
    }

    /** "3 h ago"-style age of an ISO instant, or null when unparseable. */
    static String formatAgo(String value) {
        if (value == null || J8.isBlank(value)) {
            return null;
        }
        try {
            long seconds = Math.max(0L, (System.currentTimeMillis() - Instant.parse(value).toEpochMilli()) / 1000L);
            if (seconds < 60L) {
                return SharedWorldText.string("screen.sharedworld.ret_ago_now");
            }
            if (seconds < 3600L) {
                return SharedWorldText.string("screen.sharedworld.ret_ago_min", String.valueOf(seconds / 60L));
            }
            if (seconds < 86400L) {
                return SharedWorldText.string("screen.sharedworld.ret_ago_hour", String.valueOf(seconds / 3600L));
            }
            if (seconds < 86400L * 30L) {
                return SharedWorldText.string("screen.sharedworld.ret_ago_day", String.valueOf(seconds / 86400L));
            }
            if (seconds < 86400L * 365L) {
                return SharedWorldText.string("screen.sharedworld.ret_ago_month", String.valueOf(seconds / (86400L * 30L)));
            }
            return SharedWorldText.string("screen.sharedworld.ret_ago_year", String.valueOf(seconds / (86400L * 365L)));
        } catch (Exception ignored) {
            return null;
        }
    }

    static String formatBytes(long value) {
        if (value >= 1024L * 1024L * 1024L) {
            return SharedWorldText.string("screen.sharedworld.size_gb", String.format(Locale.ROOT, "%.1f", value / (1024.0 * 1024.0 * 1024.0)));
        }
        if (value >= 1024L * 1024L) {
            return SharedWorldText.string("screen.sharedworld.size_mb", String.format(Locale.ROOT, "%.1f", value / (1024.0 * 1024.0)));
        }
        if (value >= 1024L) {
            return SharedWorldText.string("screen.sharedworld.size_kb", String.format(Locale.ROOT, "%.1f", value / 1024.0));
        }
        return SharedWorldText.string("screen.sharedworld.size_b", value);
    }

    /** Quota fill fraction (0..1+), or null when the provider reported no quota. */
    static Double quotaFraction(StorageUsageSummaryDto usage) {
        if (usage == null || usage.quotaTotalBytes() == null || usage.quotaTotalBytes() <= 0 || usage.quotaUsedBytes() == null) {
            return null;
        }
        return usage.quotaUsedBytes() / (double) usage.quotaTotalBytes();
    }

    static String formatQuota(StorageUsageSummaryDto usage) {
        if (usage == null || usage.quotaTotalBytes() == null || usage.quotaTotalBytes() <= 0) {
            return SharedWorldText.string("screen.sharedworld.unknown");
        }
        return formatBytes(usage.quotaUsedBytes() == null ? 0L : usage.quotaUsedBytes()) + " / " + formatBytes(usage.quotaTotalBytes());
    }

    static String formatUsedByWorld(StorageUsageSummaryDto usage) {
        if (usage == null) {
            return SharedWorldText.string("screen.sharedworld.unknown");
        }
        return formatBytes(usage.usedBytes());
    }

    static String formatStorageProvider(WorldDetailsDto details) {
        if (details == null || details.storageProvider() == null || J8.isBlank(details.storageProvider())) {
            return SharedWorldText.string("screen.sharedworld.unknown");
        }
        if ("google-drive".equalsIgnoreCase(details.storageProvider())) {
            return SharedWorldText.string("screen.sharedworld.storage_provider_google_drive");
        }
        if ("s3".equalsIgnoreCase(details.storageProvider())) {
            return SharedWorldText.string("screen.sharedworld.storage_provider_s3");
        }
        return details.storageProvider();
    }

    static String formatStorageAccount(WorldDetailsDto details, StorageUsageSummaryDto usage) {
        String account = details != null && details.storageLinked()
                ? blankOr(details.storageAccountEmail(), SharedWorldText.string("screen.sharedworld.storage_linked"))
                : null;
        if ((account == null || J8.isBlank(account)) && usage != null && usage.accountEmail() != null && !J8.isBlank(usage.accountEmail())) {
            account = usage.accountEmail();
        }
        return blankOr(account, SharedWorldText.string("screen.sharedworld.storage_not_linked"));
    }
}
