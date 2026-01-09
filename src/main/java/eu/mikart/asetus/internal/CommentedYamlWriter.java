package eu.mikart.asetus.internal;

import eu.mikart.asetus.YamlConfigurationProperties;
import eu.mikart.asetus.annotation.Comment;
import eu.mikart.asetus.annotation.Configuration;
import eu.mikart.asetus.annotation.Ignore;
import eu.mikart.asetus.annotation.YamlKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CommentedYamlWriter {

    private final YamlConfigurationProperties properties;
    private final StringBuilder output;
    private final int indentSize;

    public CommentedYamlWriter(@NotNull YamlConfigurationProperties properties) {
        this.properties = properties;
        this.output = new StringBuilder();
        this.indentSize = properties.getIndentSize();
    }

    /**
     * Writes a configuration object to YAML with comments.
     *
     * @param config the configuration object
     * @return the YAML string with comments
     */
    @NotNull
    public String write(@NotNull Object config) {
        output.setLength(0);

        // Write header
        String header = properties.getHeader();
        if (header != null && !header.isEmpty()) {
            for (String line : header.split("\n")) {
                output.append("# ").append(line).append("\n");
            }
            output.append("\n");
        }

        // Write configuration
        writeObject(config, 0);

        return output.toString();
    }

    private void writeObject(@NotNull Object obj, int indent) {
        Class<?> clazz = obj.getClass();
        List<Field> fields = getAllFields(clazz);

        boolean first = true;
        for (Field field : fields) {
            if (shouldIgnoreField(field)) {
                continue;
            }

            field.setAccessible(true);

            try {
                Object value = field.get(obj);

                // Skip null values unless configured to output them
                if (value == null && !properties.isOutputNulls()) {
                    continue;
                }

                // Add blank line between top-level sections (but not before the first)
                if (!first && indent == 0 && isComplexValue(value)) {
                    output.append("\n");
                }
                first = false;

                // Write comments
                writeComments(field, indent);

                // Write key
                String key = getYamlKey(field);
                writeIndent(indent);
                output.append(key).append(":");

                // Write value
                writeValue(value, field.getGenericType(), indent);

            } catch (IllegalAccessException e) {
                throw new RuntimeException("Failed to access field: " + field.getName(), e);
            }
        }
    }

    private void writeValue(@Nullable Object value, @NotNull java.lang.reflect.Type type, int indent) {
        if (value == null) {
            output.append(" null\n");
            return;
        }

        Class<?> rawType = getRawType(type);

        // Handle custom serializers
        var serializer = properties.getSerializer(rawType);
        if (serializer != null) {
            @SuppressWarnings("unchecked")
            Object serialized = ((eu.mikart.asetus.serializer.TypeSerializer<Object>) serializer).serialize(value);
            writeValue(serialized, serialized != null ? serialized.getClass() : Object.class, indent);
            return;
        }

        // Handle primitives and strings
        if (isPrimitiveOrWrapper(rawType)) {
            output.append(" ").append(value).append("\n");
            return;
        }

        if (rawType == String.class) {
            writeString((String) value, indent);
            return;
        }

        // Handle enums
        if (rawType.isEnum()) {
            output.append(" ").append(((Enum<?>) value).name()).append("\n");
            return;
        }

        // Handle collections
        if (Collection.class.isAssignableFrom(rawType)) {
            writeCollection((Collection<?>) value, type, indent);
            return;
        }

        // Handle maps
        if (Map.class.isAssignableFrom(rawType)) {
            writeMap((Map<?, ?>) value, type, indent);
            return;
        }

        // Handle nested configuration objects
        if (rawType.isAnnotationPresent(Configuration.class)) {
            output.append("\n");
            writeObject(value, indent + 1);
            return;
        }

        // Fallback: convert to string
        output.append(" ").append(value).append("\n");
    }

    private void writeString(@NotNull String value, int indent) {
        // Check if the string needs special handling
        if (value.isEmpty()) {
            output.append(" \"\"\n");
            return;
        }

        // Check for multi-line strings
        if (value.contains("\n")) {
            output.append(" |-\n");
            for (String line : value.split("\n", -1)) {
                writeIndent(indent + 1);
                output.append(line).append("\n");
            }
            return;
        }

        // Check if quoting is needed
        if (needsQuoting(value)) {
            output.append(" \"").append(escapeString(value)).append("\"\n");
            return;
        }

        output.append(" ").append(value).append("\n");
    }

    private void writeCollection(@NotNull Collection<?> collection, @NotNull java.lang.reflect.Type type, int indent) {
        if (collection.isEmpty()) {
            output.append(" []\n");
            return;
        }

        java.lang.reflect.Type elementType = getCollectionElementType(type);
        Class<?> elementRawType = getRawType(elementType);

        // Check if elements are simple (can be on same line)
        boolean simpleElements = isPrimitiveOrWrapper(elementRawType) ||
                                 elementRawType == String.class ||
                                 elementRawType.isEnum();

        if (simpleElements && collection.size() <= 5 && !containsComplexStrings(collection)) {
            // Inline format for simple short lists
            output.append(" [");
            boolean firstItem = true;
            for (Object item : collection) {
                if (!firstItem) output.append(", ");
                firstItem = false;
                if (item instanceof String s) {
                    if (needsQuoting(s)) {
                        output.append("\"").append(escapeString(s)).append("\"");
                    } else {
                        output.append(s);
                    }
                } else if (item instanceof Enum<?> e) {
                    output.append(e.name());
                } else {
                    output.append(item);
                }
            }
            output.append("]\n");
        } else {
            // Block format
            output.append("\n");
            for (Object item : collection) {
                writeIndent(indent + 1);
                output.append("-");

                if (item != null && item.getClass().isAnnotationPresent(Configuration.class)) {
                    output.append("\n");
                    writeObject(item, indent + 2);
                } else if (item instanceof Map<?, ?> map) {
                    output.append("\n");
                    writeMapContents(map, Object.class, indent + 2);
                } else {
                    writeListItemValue(item, elementType, indent + 1);
                }
            }
        }
    }

    private void writeListItemValue(@Nullable Object value, @NotNull java.lang.reflect.Type type, int indent) {
        if (value == null) {
            output.append(" null\n");
            return;
        }

        if (value instanceof String s) {
            if (needsQuoting(s)) {
                output.append(" \"").append(escapeString(s)).append("\"\n");
            } else {
                output.append(" ").append(s).append("\n");
            }
        } else if (value instanceof Enum<?> e) {
            output.append(" ").append(e.name()).append("\n");
        } else if (isPrimitiveOrWrapper(value.getClass())) {
            output.append(" ").append(value).append("\n");
        } else {
            writeValue(value, type, indent);
        }
    }

    private void writeMap(@NotNull Map<?, ?> map, @NotNull java.lang.reflect.Type type, int indent) {
        if (map.isEmpty()) {
            output.append(" {}\n");
            return;
        }

        output.append("\n");
        java.lang.reflect.Type valueType = getMapValueType(type);
        writeMapContents(map, valueType, indent + 1);
    }

    private void writeMapContents(@NotNull Map<?, ?> map, @NotNull java.lang.reflect.Type valueType, int indent) {
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            writeIndent(indent);
            String key = String.valueOf(entry.getKey());
            if (needsQuoting(key)) {
                output.append("\"").append(escapeString(key)).append("\"");
            } else {
                output.append(key);
            }
            output.append(":");

            Object value = entry.getValue();
            if (value instanceof Map<?, ?> nestedMap) {
                output.append("\n");
                writeMapContents(nestedMap, Object.class, indent + 1);
            } else if (value != null && value.getClass().isAnnotationPresent(Configuration.class)) {
                output.append("\n");
                writeObject(value, indent + 1);
            } else {
                writeValue(value, valueType, indent);
            }
        }
    }

    private void writeComments(@NotNull Field field, int indent) {
        Comment comment = field.getAnnotation(Comment.class);
        if (comment == null) {
            return;
        }

        for (String line : comment.value()) {
            // Handle multi-line comments
            for (String part : line.split("\n")) {
                writeIndent(indent);
                output.append("# ").append(part).append("\n");
            }
        }
    }

    private void writeIndent(int level) {
        output.append(" ".repeat(level * indentSize));
    }

    @NotNull
    private String getYamlKey(@NotNull Field field) {
        YamlKey yamlKey = field.getAnnotation(YamlKey.class);
        if (yamlKey != null) {
            return yamlKey.value();
        }
        return properties.getNameFormatter().format(field.getName());
    }

    private boolean shouldIgnoreField(@NotNull Field field) {
        int modifiers = field.getModifiers();
        return Modifier.isStatic(modifiers) ||
               Modifier.isTransient(modifiers) ||
               field.isAnnotationPresent(Ignore.class) ||
               field.isSynthetic();
    }

    @NotNull
    private List<Field> getAllFields(@NotNull Class<?> type) {
        List<Field> fields = new ArrayList<>();
        Class<?> current = type;

        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                fields.add(field);
            }
            current = current.getSuperclass();
        }

        return fields;
    }

    private boolean isComplexValue(@Nullable Object value) {
        if (value == null) return false;
        Class<?> type = value.getClass();
        return type.isAnnotationPresent(Configuration.class) ||
               (Map.class.isAssignableFrom(type) && !((Map<?, ?>) value).isEmpty());
    }

    private boolean containsComplexStrings(@NotNull Collection<?> collection) {
        for (Object item : collection) {
            if (item instanceof String s) {
                if (s.contains("\n") || s.length() > 50 || needsQuoting(s)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean needsQuoting(@NotNull String value) {
        if (value.isEmpty()) return true;

        // Check first character
        char first = value.charAt(0);
        if (first == ' ' || first == '\t' || first == '#' || first == '&' ||
            first == '*' || first == '!' || first == '|' || first == '>' ||
            first == '\'' || first == '"' || first == '%' || first == '@' ||
            first == '`' || first == '{' || first == '[') {
            return true;
        }

        // Check for special patterns
        if (value.contains(": ") || value.contains(" #") || value.endsWith(":")) {
            return true;
        }

        // Check for reserved words
        String lower = value.toLowerCase();
        if (lower.equals("true") || lower.equals("false") ||
            lower.equals("null") || lower.equals("~") ||
            lower.equals("yes") || lower.equals("no") ||
            lower.equals("on") || lower.equals("off")) {
            return true;
        }

        // Check if it looks like a number
        try {
            Double.parseDouble(value);
            return true;
        } catch (NumberFormatException ignored) {
        }

        return false;
    }

    @NotNull
    private static String escapeString(@NotNull String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private static boolean isPrimitiveOrWrapper(@NotNull Class<?> type) {
        return type.isPrimitive() ||
               type == Boolean.class ||
               type == Byte.class ||
               type == Character.class ||
               type == Short.class ||
               type == Integer.class ||
               type == Long.class ||
               type == Float.class ||
               type == Double.class;
    }

    @NotNull
    private static Class<?> getRawType(@NotNull java.lang.reflect.Type type) {
        if (type instanceof Class<?>) {
            return (Class<?>) type;
        }
        if (type instanceof java.lang.reflect.ParameterizedType pt) {
            return (Class<?>) pt.getRawType();
        }
        return Object.class;
    }

    @NotNull
    private static java.lang.reflect.Type getCollectionElementType(@NotNull java.lang.reflect.Type type) {
        if (type instanceof java.lang.reflect.ParameterizedType pt) {
            java.lang.reflect.Type[] args = pt.getActualTypeArguments();
            if (args.length > 0) {
                return args[0];
            }
        }
        return Object.class;
    }

    @NotNull
    private static java.lang.reflect.Type getMapValueType(@NotNull java.lang.reflect.Type type) {
        if (type instanceof java.lang.reflect.ParameterizedType pt) {
            java.lang.reflect.Type[] args = pt.getActualTypeArguments();
            if (args.length > 1) {
                return args[1];
            }
        }
        return Object.class;
    }
}

