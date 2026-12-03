package link.sharedworld.integration;

import link.sharedworld.util.J8;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Captures the public join target of an e4mc-retro tunnel. e4mc-retro only announces its
 * domain as a chat line (translation key text.e4mc_minecraft.domainAssigned) and exposes
 * no event, so the client chat history is scanned each tick while hosting.
 */
public final class E4mcDomainTracker {
    static final String DOMAIN_ASSIGNED_KEY = "text.e4mc_minecraft.domainAssigned";

    private static volatile String currentJoinTarget;
    private static volatile boolean pinned;
    private static ChatLine lastSeenLine;
    private static Field chatLinesField;
    private static Method chatComponentGetter;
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
        List<ChatLine> lines = chatLines(minecraft.ingameGUI.getChatGUI());
        if (lines == null || lines.isEmpty()) {
            return;
        }
        // chatLines is newest-first. Only read the new lines; the e4mc message stays visible in chat.
        for (ChatLine line : lines) {
            if (line == lastSeenLine) {
                break;
            }
            String domain = extractDomain(component(line));
            if (domain != null) {
                captureAssignedDomain(domain);
            }
        }
        lastSeenLine = lines.get(0);
    }

    /**
     * Chat-event path: read the domain out of an incoming e4mc message but leave the message in the chat.
     * The old implementation swallowed it (and its clickable Stop), which hid useful connection info.
     */
    public static void observeChat(IChatComponent component) {
        String domain = extractDomain(component);
        if (domain != null) {
            captureAssignedDomain(domain);
        }
    }

    private static final java.util.regex.Pattern BRACKET =
            java.util.regex.Pattern.compile("\\[([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+)\\]");

    private static String plain(IChatComponent component) {
        return component.getUnformattedText().replaceAll("\u00a7.", "");
    }

    static String extractDomain(IChatComponent component) {
        if (component instanceof ChatComponentTranslation
                && DOMAIN_ASSIGNED_KEY.equals(((ChatComponentTranslation) component).getKey())) {
            Object[] args = ((ChatComponentTranslation) component).getFormatArgs();
            if (args.length > 0) {
                String text = args[0] instanceof IChatComponent
                        ? ((IChatComponent) args[0]).getUnformattedText()
                        : String.valueOf(args[0]);
                return J8.isBlank(text) ? null : text.trim();
            }
        }
        // e4mc-retro prints a pre-translated plain string: "Local game hosted on domain [x.e4mc.link] ..."
        String text = plain(component);
        java.util.regex.Matcher matcher = BRACKET.matcher(text);
        while (matcher.find()) {
            String candidate = matcher.group(1);
            if (candidate.endsWith(".e4mc.link") || text.toLowerCase().contains("e4mc")) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * ChatLine's component getter is func_151461_a in 1.7.10 (getChatComponent in later versions):
     * the no-argument method returning an IChatComponent, found by type so naming does not matter.
     */
    private static IChatComponent component(ChatLine line) {
        try {
            if (chatComponentGetter == null) {
                for (Method method : ChatLine.class.getDeclaredMethods()) {
                    if (method.getParameterTypes().length == 0 && IChatComponent.class.isAssignableFrom(method.getReturnType())) {
                        method.setAccessible(true);
                        chatComponentGetter = method;
                        break;
                    }
                }
            }
            return (IChatComponent) chatComponentGetter.invoke(line);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            reflectionFailed = true;
            return new ChatComponentText("");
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
