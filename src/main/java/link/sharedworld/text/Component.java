package link.sharedworld.text;

import java.util.Arrays;
import java.util.Objects;

/**
 * Minimal text value used by the SharedWorld logic layer. Modern Minecraft's
 * {@code link.sharedworld.text.Component} does not exist on 1.12.2 (it has
 * {@code ITextComponent}), and the logic layer only ever builds translatable or literal
 * text and reads it back as a plain string, so this small value type carries exactly that.
 * Translation goes through {@link Translator}, which the client wires to Minecraft's
 * {@code I18n} at startup; the default echoes the key so headless tests stay deterministic.
 */
public final class Component {
    /** Resolves a language key and its format arguments to display text. */
    public interface Translator {
        String translate(String key, Object... args);
    }

    private static volatile Translator translator = new Translator() {
        @Override
        public String translate(String key, Object... args) {
            return args.length == 0 ? key : key + Arrays.toString(args);
        }
    };

    private static final Component EMPTY = new Component(null, null, "");

    private final String key;
    private final Object[] args;
    private final String literal;

    private Component(String key, Object[] args, String literal) {
        this.key = key;
        this.args = args;
        this.literal = literal;
    }

    public static void setTranslator(Translator newTranslator) {
        translator = Objects.requireNonNull(newTranslator);
    }

    public static Component translatable(String key, Object... args) {
        return new Component(Objects.requireNonNull(key), args == null ? new Object[0] : args.clone(), null);
    }

    public static Component literal(String text) {
        return new Component(null, null, text == null ? "" : text);
    }

    public static Component empty() {
        return EMPTY;
    }

    /** The translation key, or null for a literal. */
    public String key() {
        return this.key;
    }

    public Object[] args() {
        return this.args == null ? new Object[0] : this.args.clone();
    }

    public boolean isTranslatable() {
        return this.key != null;
    }

    /** The display text in the client's current language. */
    public String getString() {
        if (this.key == null) {
            return this.literal;
        }
        Object[] resolved = new Object[this.args.length];
        for (int i = 0; i < this.args.length; i++) {
            Object arg = this.args[i];
            resolved[i] = arg instanceof Component ? ((Component) arg).getString() : arg;
        }
        return translator.translate(this.key, resolved);
    }

    /** Concatenation as a literal of the two resolved strings. */
    public Component append(Component other) {
        return literal(this.getString() + other.getString());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Component)) {
            return false;
        }
        Component other = (Component) o;
        return Objects.equals(this.key, other.key)
                && Arrays.equals(this.args, other.args)
                && Objects.equals(this.literal, other.literal);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.key, Arrays.hashCode(this.args), this.literal);
    }

    @Override
    public String toString() {
        return getString();
    }
}
