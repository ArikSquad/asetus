package eu.mikart.asetus;

import org.jetbrains.annotations.NotNull;

@FunctionalInterface
public interface NameFormatter {
    /**
     * Formats a Java field name to a YAML key name.
     *
     * @param fieldName the Java field name
     * @return the formatted YAML key name
     */
    @NotNull
    String format(@NotNull String fieldName);
}

