package eu.mikart.asetus.serializer;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Type;

public interface TypeSerializer<T> {

    @Nullable
    Object serialize(@NotNull T value);

    @Nullable
    T deserialize(@Nullable Object value, @NotNull Type type);
}

