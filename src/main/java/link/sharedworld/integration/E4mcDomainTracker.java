package link.sharedworld.integration;

import link.sharedworld.util.J8;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

import java.lang.reflect.Field;
import java.util.List;

/**
 * Captures the public join target of the e4all tunnel (legacy 1.12.2 build) and hides its chat
 * announcement, which carries a clickable Stop. The domain is read from the running e4all session
 * (public static E4mcClient.session / QuiclimeSession.assignedDomain) and, as a fallback, from the
 * announcement line ("[e4all] World hosted! Domain: x.e4mc.link ...") in the chat history.
 */
public final class E4mcDomainTracker {
    static final String DOMAIN_ASSIGNED_KEY = "text.e4mc_minecraft.domainAssigned";

    private static volatile String currentJoinTarget;
    private static volatile boolean pinned;
    private static ChatLine lastSeenLine;
    private static Field chatLinesField;
    private static Field drawnLinesField;
    private static boolean reflectionFailed;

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

    /** Custom-join-address hosting: fixes the join target so a running e4mc tunnel cannot overwrite it. */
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

    /** Client-tick entry (only needed while an e4mc-retro tunnel may be starting). */
    public static void tick(Minecraft minecraft) {
        if (reflectionFailed || minecraft.ingameGUI == null) {
            return;
        }
        String sessionDomain = sessionDomain();
        if (sessionDomain != null) {
            captureAssignedDomain(sessionDomain);
        }
        List<ChatLine> lines = chatLines(minecraft.ingameGUI.getChatGUI());
        if (lines == null || lines.isEmpty()) {
            return;
        }
        // chatLines is newest-first.
        java.util.List<ChatLine> found = new java.util.ArrayList<ChatLine>();
        for (ChatLine line : lines) {
            if (line == lastSeenLine) {
                break;
            }
            ITextComponent component = line.getChatComponent();
            String domain = extractDomain(component);
            if (domain != null) {
                captureAssignedDomain(domain);
            }
            if (domain != null || isE4mcNoise(component)) {
                found.add(line);
            }
        }
        for (ChatLine line : found) {
            hideAnnouncement(minecraft.ingameGUI.getChatGUI(), lines, line);
        }
        lastSeenLine = lines.isEmpty() ? null : lines.get(0);
        sweepDrawn(minecraft.ingameGUI.getChatGUI());
    }

    /** Safety net: drop any wrapped, drawn line that still carries the e4mc announcement. */
    @SuppressWarnings("unchecked")
    private static void sweepDrawn(GuiNewChat chat) {
        try {
            if (drawnLinesField == null) {
                drawnLinesField = findField(GuiNewChat.class, "drawnChatLines", "field_146253_i");
            }
            List<ChatLine> drawn = (List<ChatLine>) drawnLinesField.get(chat);
            for (int i = drawn.size() - 1; i >= 0; i--) {
                if (isE4mcNoise(drawn.get(i).getChatComponent())) {
                    drawn.remove(i);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            // best effort
        }
    }

    /**
     * Removes the e4mc announcement (it carries a clickable Stop) from the chat history and from the
     * already wrapped, drawn lines, so nobody can click it by accident.
     */
    @SuppressWarnings("unchecked")
    private static void hideAnnouncement(GuiNewChat chat, List<ChatLine> lines, ChatLine announcement) {
        String full = plain(announcement.getChatComponent());
        int stamp = announcement.getUpdatedCounter();
        lines.remove(announcement);
        try {
            if (drawnLinesField == null) {
                drawnLinesField = findField(GuiNewChat.class, "drawnChatLines", "field_146253_i");
            }
            List<ChatLine> drawn = (List<ChatLine>) drawnLinesField.get(chat);
            java.util.Iterator<ChatLine> iterator = drawn.iterator();
            while (iterator.hasNext()) {
                ChatLine piece = iterator.next();
                if (piece.getUpdatedCounter() == stamp
                        && full.contains(plain(piece.getChatComponent()).trim())) {
                    iterator.remove();
                }
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            // the history line is already gone; the wrapped copy fades out on its own
        }
    }

    /** Chat-event path: when the announcement arrives as a received message, take the domain and swallow it. */
    public static boolean consumeAnnouncement(ITextComponent component) {
        String domain = extractDomain(component);
        if (domain != null) {
            captureAssignedDomain(domain);
            return true;
        }
        return isE4mcNoise(component);
    }

    private static final java.util.regex.Pattern E4ALL_DOMAIN =
            java.util.regex.Pattern.compile("Domain:\\s*([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+)");

    private static Field sessionField;
    private static boolean sessionReflectionFailed;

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

    private static boolean isE4allAnnouncement(String text) {
        return text.contains("[e4all]") && text.contains("World hosted");
    }

    private static final java.util.regex.Pattern BRACKET =
            java.util.regex.Pattern.compile("\\[([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+)\\]");

    private static String plain(ITextComponent component) {
        return component.getUnformattedText().replaceAll("\u00a7.", "");
    }

    /** Warning line e4mc prints for cloudflared tunnels. */
    static boolean isE4mcNoise(ITextComponent component) {
        String text = plain(component);
        return isE4allAnnouncement(text) || text.contains("cloudflared://") || text.contains(".e4mc.link");
    }

    static String extractDomain(ITextComponent component) {
        if (component instanceof TextComponentTranslation
                && DOMAIN_ASSIGNED_KEY.equals(((TextComponentTranslation) component).getKey())) {
            Object[] args = ((TextComponentTranslation) component).getFormatArgs();
            if (args.length > 0) {
                String text = args[0] instanceof ITextComponent
                        ? ((ITextComponent) args[0]).getUnformattedText()
                        : String.valueOf(args[0]);
                return J8.isBlank(text) ? null : text.trim();
            }
        }
        String text = plain(component);
        if (isE4allAnnouncement(text)) {
            java.util.regex.Matcher domain = E4ALL_DOMAIN.matcher(text);
            return domain.find() ? domain.group(1) : null;
        }
        // e4mc-style plain string: "Local game hosted on domain [x.e4mc.link] ..."
        java.util.regex.Matcher matcher = BRACKET.matcher(text);
        while (matcher.find()) {
            String candidate = matcher.group(1);
            if (candidate.endsWith(".e4mc.link") || text.toLowerCase().contains("e4mc")) {
                return candidate;
            }
        }
        return null;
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
