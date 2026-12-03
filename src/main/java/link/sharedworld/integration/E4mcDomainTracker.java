package link.sharedworld.integration;

import link.sharedworld.util.J8;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;

import java.lang.reflect.Field;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Captures the public join target of the e4all tunnel (legacy 1.12.2 build). The domain is read from
 * the running e4all session (public static E4mcClient.session / QuiclimeSession.assignedDomain) and,
 * as a fallback, from the announcement line ("[e4all] World hosted! Domain: x.e4mc.link ...") in the
 * chat history. The announcement itself is left visible in the chat.
 */
public final class E4mcDomainTracker {
    private static final Pattern E4ALL_DOMAIN =
            Pattern.compile("Domain:\\s*([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+)");
    private static final Pattern BRACKET =
            Pattern.compile("\\[([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+)\\]");

    private static volatile String currentJoinTarget;
    private static volatile boolean pinned;
    private static ChatLine lastSeenLine;
    private static Field chatLinesField;
    private static Field sessionField;
    private static boolean reflectionFailed;
    private static boolean sessionReflectionFailed;

    private E4mcDomainTracker() {
    }

    public static void clear() {
        currentJoinTarget = null;
        pinned = false;
        lastSeenLine = null;
    }

    public static String currentJoinTarget() {
        return currentJoinTarget;
    }

    /** Custom-join-address hosting: fixes the join target so a running tunnel cannot overwrite it. */
    public static void pinJoinTarget(String joinTarget) {
        if (joinTarget == null || J8.isBlank(joinTarget)) {
            return;
        }
        currentJoinTarget = joinTarget.trim();
        pinned = true;
    }

    public static void captureAssignedDomain(String joinTarget) {
        if (pinned || joinTarget == null || J8.isBlank(joinTarget)) {
            return;
        }
        currentJoinTarget = joinTarget.trim();
    }

    /** Client-tick entry (only needed while the tunnel may be starting). */
    public static void tick(Minecraft minecraft) {
        if (pinned) {
            return;
        }
        String sessionDomain = sessionDomain();
        if (sessionDomain != null) {
            captureAssignedDomain(sessionDomain);
            return;
        }
        if (reflectionFailed || minecraft.ingameGUI == null) {
            return;
        }
        List<ChatLine> lines = chatLines(minecraft.ingameGUI.getChatGUI());
        if (lines == null || lines.isEmpty()) {
            return;
        }
        // chatLines is newest-first.
        for (ChatLine line : lines) {
            if (line == lastSeenLine) {
                break;
            }
            String domain = extractDomain(line.getChatComponent().getUnformattedText());
            if (domain != null) {
                captureAssignedDomain(domain);
                break;
            }
        }
        lastSeenLine = lines.get(0);
    }

    static String extractDomain(String rawText) {
        String text = rawText.replaceAll("§.", "");
        if (text.contains("[e4all]") && text.contains("World hosted")) {
            Matcher domain = E4ALL_DOMAIN.matcher(text);
            return domain.find() ? domain.group(1) : null;
        }
        // e4mc-style plain string: "Local game hosted on domain [x.e4mc.link] ..."
        Matcher bracket = BRACKET.matcher(text);
        while (bracket.find()) {
            if (bracket.group(1).endsWith(".e4mc.link")) {
                return bracket.group(1);
            }
        }
        return null;
    }

    /** Domain of the running e4all session, or null while it is still starting. */
    private static String sessionDomain() {
        if (sessionReflectionFailed) {
            return null;
        }
        try {
            if (sessionField == null) {
                sessionField = Class.forName("link.e4mc.E4mcClient").getField("session");
            }
            Object session = sessionField.get(null);
            if (session == null) {
                return null;
            }
            // A stopped session from an earlier world keeps its old domain; only trust a live one.
            Object state = session.getClass().getField("state").get(session);
            if (state == null || !"STARTED".equals(state.toString())) {
                return null;
            }
            Object domain = session.getClass().getField("assignedDomain").get(session);
            return domain instanceof String && !J8.isBlank((String) domain) ? ((String) domain).trim() : null;
        } catch (ClassNotFoundException | NoSuchFieldException exception) {
            sessionReflectionFailed = true;
            return null;
        } catch (IllegalAccessException | RuntimeException exception) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<ChatLine> chatLines(GuiNewChat chat) {
        try {
            if (chatLinesField == null) {
                chatLinesField = findField(GuiNewChat.class, "chatLines", "field_146252_h");
            }
            return (List<ChatLine>) chatLinesField.get(chat);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            reflectionFailed = true;
            return null;
        }
    }

    private static Field findField(Class<?> type, String... names) throws NoSuchFieldException {
        for (String name : names) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // try the next mapping
            }
        }
        throw new NoSuchFieldException(names[0]);
    }
}
