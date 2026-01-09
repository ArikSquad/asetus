package eu.mikart.asetus;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ConfigurationException extends RuntimeException {

    public ConfigurationException(@NotNull String message) {
        super(message);
    }

    public ConfigurationException(@NotNull String message, @Nullable Throwable cause) {
        super(message, cause);
    }

    public ConfigurationException(@Nullable Throwable cause) {
        super(cause);
    }
}

