package eu.mikart.asetus.internal;

import eu.mikart.asetus.ConfigurationElementFilter;
import eu.mikart.asetus.ConfigurationException;
import eu.mikart.asetus.NameFormatter;
import eu.mikart.asetus.PostProcessor;
import eu.mikart.asetus.YamlConfigurationProperties;
import eu.mikart.asetus.annotation.Comment;
import eu.mikart.asetus.annotation.Configuration;
import eu.mikart.asetus.annotation.Ignore;
import eu.mikart.asetus.annotation.YamlKey;
import eu.mikart.asetus.serializer.TypeSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ConfigurationSerializer {

    private final YamlConfigurationProperties properties;

    public ConfigurationSerializer(@NotNull YamlConfigurationProperties properties) {
        this.properties = properties;
    }

    /**
     * Serializes a configuration object to a Map suitable for YAML output.
     *
     * @param config the configuration object
     * @return the serialized map
     */
    @NotNull
    public Map<String, Object> serialize(@NotNull Object config) {
        return serializeObject(config);
    }

    /**
     * Deserializes a Map from YAML into a configuration object.
     *
     * @param data the YAML data map
     * @param type the target configuration class
     * @param <T> the configuration type
     * @return the deserialized configuration object
     */
    @NotNull
    public <T> T deserialize(@NotNull Map<String, Object> data, @NotNull Class<T> type) {
        return deserializeObject(data, type);
    }

    /**
     * Creates a default instance of a configuration class.
     *
     * @param type the configuration class
     * @param <T> the configuration type
     * @return a new instance with default values
     */
    @NotNull
    public <T> T createDefault(@NotNull Class<T> type) {
        return createInstance(type);
    }

    @NotNull
    private Map<String, Object> serializeObject(@NotNull Object obj) {
        Map<String, Object> result = new LinkedHashMap<>();
        Class<?> clazz = obj.getClass();

        for (Field field : getAllFields(clazz)) {
            if (shouldIgnoreField(field)) {
                continue;
            }

            field.setAccessible(true);
            String key = getYamlKey(field);

            try {
                Object value = field.get(obj);
                Object serialized = serializeValue(value, field.getGenericType());

                if (serialized != null || properties.isOutputNulls()) {
                    result.put(key, serialized);
                }
            } catch (IllegalAccessException e) {
                throw new ConfigurationException("Failed to access field: " + field.getName(), e);
            }
        }

        return result;
    }

    @Nullable
    private Object serializeValue(@Nullable Object value, @NotNull Type type) {
        if (value == null) {
            return null;
        }

        Class<?> rawType = getRawType(type);

        // Check for custom serializer
        @SuppressWarnings("unchecked")
        TypeSerializer<Object> serializer = (TypeSerializer<Object>) properties.getSerializer(rawType);
        if (serializer != null) {
            return serializer.serialize(value);
        }

        // Handle primitives and strings
        if (isPrimitiveOrWrapper(rawType) || rawType == String.class) {
            return value;
        }

        // Handle enums
        if (rawType.isEnum()) {
            return ((Enum<?>) value).name();
        }

        // Handle collections
        if (Collection.class.isAssignableFrom(rawType)) {
            return serializeCollection((Collection<?>) value, type);
        }

        // Handle maps
        if (Map.class.isAssignableFrom(rawType)) {
            return serializeMap((Map<?, ?>) value, type);
        }

        // Handle nested configuration objects
        if (rawType.isAnnotationPresent(Configuration.class)) {
            return serializeObject(value);
        }

        // Fallback: try to serialize as is
        return value;
    }

    @NotNull
    private List<Object> serializeCollection(@NotNull Collection<?> collection, @NotNull Type type) {
        List<Object> result = new ArrayList<>();
        Type elementType = getCollectionElementType(type);

        for (Object item : collection) {
            result.add(serializeValue(item, elementType));
        }

        return result;
    }

    @NotNull
    private Map<String, Object> serializeMap(@NotNull Map<?, ?> map, @NotNull Type type) {
        Map<String, Object> result = new LinkedHashMap<>();
        Type valueType = getMapValueType(type);

        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String key = String.valueOf(entry.getKey());
            result.put(key, serializeValue(entry.getValue(), valueType));
        }

        return result;
    }

    @NotNull
    private <T> T deserializeObject(@NotNull Map<String, Object> data, @NotNull Class<T> type) {
        T instance = createInstance(type);

        for (Field field : getAllFields(type)) {
            if (shouldIgnoreField(field)) {
                continue;
            }

            field.setAccessible(true);
            String key = getYamlKey(field);

            if (data.containsKey(key)) {
                Object value = data.get(key);
                Object deserialized = deserializeValue(value, field.getGenericType());
                deserialized = applyPostProcessors(field, deserialized);

                try {
                    field.set(instance, deserialized);
                } catch (IllegalAccessException e) {
                    throw new ConfigurationException("Failed to set field: " + field.getName(), e);
                }
            }
        }

        return instance;
    }

    @Nullable
    private Object deserializeValue(@Nullable Object value, @NotNull Type type) {
        if (value == null) {
            return null;
        }

        Class<?> rawType = getRawType(type);

        // Check for custom serializer
        @SuppressWarnings("unchecked")
        TypeSerializer<Object> serializer = (TypeSerializer<Object>) properties.getSerializer(rawType);
        if (serializer != null) {
            return serializer.deserialize(value, type);
        }

        // Handle primitives and wrappers
        if (isPrimitiveOrWrapper(rawType)) {
            return convertPrimitive(value, rawType);
        }

        // Handle strings
        if (rawType == String.class) {
            return String.valueOf(value);
        }

        // Handle enums
        if (rawType.isEnum()) {
            return deserializeEnum(value, rawType);
        }

        // Handle collections
        if (Collection.class.isAssignableFrom(rawType)) {
            return deserializeCollection(value, type, rawType);
        }

        // Handle maps
        if (Map.class.isAssignableFrom(rawType)) {
            return deserializeMap(value, type);
        }

        // Handle nested configuration objects
        if (rawType.isAnnotationPresent(Configuration.class) && value instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> mapValue = (Map<String, Object>) value;
            return deserializeObject(mapValue, rawType);
        }

        return value;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @NotNull
    private Object deserializeEnum(@NotNull Object value, @NotNull Class<?> enumType) {
        String name = String.valueOf(value);
        try {
            return Enum.valueOf((Class<Enum>) enumType, name);
        } catch (IllegalArgumentException e) {
            // Try case-insensitive match
            for (Object constant : enumType.getEnumConstants()) {
                if (((Enum<?>) constant).name().equalsIgnoreCase(name)) {
                    return constant;
                }
            }
            throw new ConfigurationException("Invalid enum value '" + name + "' for " + enumType.getName(), e);
        }
    }

    @NotNull
    private Collection<?> deserializeCollection(@NotNull Object value, @NotNull Type type, @NotNull Class<?> rawType) {
        if (!(value instanceof Collection<?> sourceCollection)) {
            throw new ConfigurationException("Expected collection but got: " + value.getClass().getName());
        }

        Type elementType = getCollectionElementType(type);
        Collection<Object> result = createCollection(rawType);

        for (Object item : sourceCollection) {
            result.add(deserializeValue(item, elementType));
        }

        return result;
    }

    @NotNull
    private Map<?, ?> deserializeMap(@NotNull Object value, @NotNull Type type) {
        if (!(value instanceof Map<?, ?> sourceMap)) {
            throw new ConfigurationException("Expected map but got: " + value.getClass().getName());
        }

        Type keyType = getMapKeyType(type);
        Type valueType = getMapValueType(type);
        Map<Object, Object> result = new LinkedHashMap<>();

        for (Map.Entry<?, ?> entry : sourceMap.entrySet()) {
            Object key = deserializeValue(entry.getKey(), keyType);
            Object val = deserializeValue(entry.getValue(), valueType);
            result.put(key, val);
        }

        return result;
    }

    @NotNull
    private <T> T createInstance(@NotNull Class<T> type) {
        try {
            Constructor<T> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (Exception e) {
            throw new ConfigurationException("Failed to create instance of " + type.getName() +
                    ". Ensure it has a no-argument constructor.", e);
        }
    }

    @NotNull
    private Collection<Object> createCollection(@NotNull Class<?> type) {
        if (Set.class.isAssignableFrom(type)) {
            return new HashSet<>();
        }
        return new ArrayList<>();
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

    @Nullable
    private Object applyPostProcessors(@NotNull Field field, @Nullable Object value) {
        if (value == null) {
            return null;
        }

        Object result = value;
        for (YamlConfigurationProperties.PostProcessorEntry<?> entry : properties.getPostProcessors()) {
            if (entry.filter().test(field)) {
                @SuppressWarnings("unchecked")
                PostProcessor<Object> processor = (PostProcessor<Object>) entry.processor();
                result = processor.process(result);
            }
        }

        return result;
    }

    @NotNull
    private static Class<?> getRawType(@NotNull Type type) {
        if (type instanceof Class<?>) {
            return (Class<?>) type;
        }
        if (type instanceof ParameterizedType) {
            return (Class<?>) ((ParameterizedType) type).getRawType();
        }
        return Object.class;
    }

    @NotNull
    private static Type getCollectionElementType(@NotNull Type type) {
        if (type instanceof ParameterizedType pt) {
            Type[] args = pt.getActualTypeArguments();
            if (args.length > 0) {
                return args[0];
            }
        }
        return Object.class;
    }

    @NotNull
    private static Type getMapKeyType(@NotNull Type type) {
        if (type instanceof ParameterizedType pt) {
            Type[] args = pt.getActualTypeArguments();
            if (args.length > 0) {
                return args[0];
            }
        }
        return String.class;
    }

    @NotNull
    private static Type getMapValueType(@NotNull Type type) {
        if (type instanceof ParameterizedType pt) {
            Type[] args = pt.getActualTypeArguments();
            if (args.length > 1) {
                return args[1];
            }
        }
        return Object.class;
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

    @Nullable
    private static Object convertPrimitive(@NotNull Object value, @NotNull Class<?> targetType) {
        if (targetType == boolean.class || targetType == Boolean.class) {
            if (value instanceof Boolean) return value;
            return Boolean.parseBoolean(String.valueOf(value));
        }
        if (targetType == int.class || targetType == Integer.class) {
            if (value instanceof Number) return ((Number) value).intValue();
            return Integer.parseInt(String.valueOf(value));
        }
        if (targetType == long.class || targetType == Long.class) {
            if (value instanceof Number) return ((Number) value).longValue();
            return Long.parseLong(String.valueOf(value));
        }
        if (targetType == double.class || targetType == Double.class) {
            if (value instanceof Number) return ((Number) value).doubleValue();
            return Double.parseDouble(String.valueOf(value));
        }
        if (targetType == float.class || targetType == Float.class) {
            if (value instanceof Number) return ((Number) value).floatValue();
            return Float.parseFloat(String.valueOf(value));
        }
        if (targetType == short.class || targetType == Short.class) {
            if (value instanceof Number) return ((Number) value).shortValue();
            return Short.parseShort(String.valueOf(value));
        }
        if (targetType == byte.class || targetType == Byte.class) {
            if (value instanceof Number) return ((Number) value).byteValue();
            return Byte.parseByte(String.valueOf(value));
        }
        if (targetType == char.class || targetType == Character.class) {
            String str = String.valueOf(value);
            return str.isEmpty() ? '\0' : str.charAt(0);
        }
        return value;
    }

    /**
     * Gets comment lines for a field.
     *
     * @param field the field
     * @return list of comment lines, empty if no comment
     */
    @NotNull
    public static List<String> getCommentLines(@NotNull Field field) {
        Comment comment = field.getAnnotation(Comment.class);
        if (comment == null) {
            return List.of();
        }

        List<String> lines = new ArrayList<>();
        for (String line : comment.value()) {
            // Split by newlines in case multi-line strings are used
            for (String part : line.split("\n")) {
                lines.add(part);
            }
        }
        return lines;
    }
}

