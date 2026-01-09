package eu.mikart.asetus;

import eu.mikart.asetus.annotation.PostProcess;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Field;
import java.util.function.Predicate;

@FunctionalInterface
public interface ConfigurationElementFilter extends Predicate<Field> {

    static ConfigurationElementFilter byPostProcessKey(@NotNull String key) {
        return field -> {
            PostProcess annotation = field.getAnnotation(PostProcess.class);
            return annotation != null && key.equals(annotation.value());
        };
    }

    static ConfigurationElementFilter byFieldName(@NotNull String fieldName) {
        return field -> fieldName.equals(field.getName());
    }

    /**
     * Creates a filter that matches fields by type.
     *
     * @param type the type to match
     * @return a filter that matches fields of the given type
     */
    static ConfigurationElementFilter byType(@NotNull Class<?> type) {
        return field -> type.isAssignableFrom(field.getType());
    }

    /**
     * Creates a filter that matches all fields.
     *
     * @return a filter that matches all fields
     */
    static ConfigurationElementFilter all() {
        return field -> true;
    }
}

