package eu.mikart.asetus;

import org.jetbrains.annotations.NotNull;

@FunctionalInterface
public interface PostProcessor<T> {
    /**
     * Process the value after deserialization.
     *
     * @param value the deserialized value
     * @return the processed value
     */
    @NotNull
    T process(@NotNull T value);
}

