package eu.mikart.asetus.serializer;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Type;
import java.util.UUID;

public final class BuiltInSerializers {

    private BuiltInSerializers() {
    }

    public static final TypeSerializer<UUID> UUID_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(@NotNull UUID value) {
            return value.toString();
        }

        @Override
        public @Nullable UUID deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            return UUID.fromString(String.valueOf(value));
        }
    };

    public static final TypeSerializer<java.nio.file.Path> PATH_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(java.nio.file.@NotNull Path value) {
            return value.toString();
        }

        @Override
        public java.nio.file.@Nullable Path deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            return java.nio.file.Path.of(String.valueOf(value));
        }
    };

    public static final TypeSerializer<java.net.URI> URI_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(java.net.@NotNull URI value) {
            return value.toString();
        }

        @Override
        public java.net.@Nullable URI deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            return java.net.URI.create(String.valueOf(value));
        }
    };

    public static final TypeSerializer<java.net.URL> URL_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(java.net.@NotNull URL value) {
            return value.toString();
        }

        @Override
        public java.net.@Nullable URL deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            try {
                return java.net.URI.create(String.valueOf(value)).toURL();
            } catch (java.net.MalformedURLException e) {
                throw new RuntimeException("Invalid URL: " + value, e);
            }
        }
    };

    /**
     * Serializer for java.time.Duration.
     */
    public static final TypeSerializer<java.time.Duration> DURATION_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(java.time.@NotNull Duration value) {
            return value.toString();
        }

        @Override
        public java.time.@Nullable Duration deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            String str = String.valueOf(value);
            // Support simple formats like "30s", "5m", "1h"
            if (!str.startsWith("PT") && !str.startsWith("-PT")) {
                str = parseSimpleDuration(str);
            }
            return java.time.Duration.parse(str);
        }

        private String parseSimpleDuration(String input) {
            input = input.trim().toLowerCase();
            StringBuilder result = new StringBuilder("PT");
            StringBuilder number = new StringBuilder();

            for (char c : input.toCharArray()) {
                if (Character.isDigit(c) || c == '.') {
                    number.append(c);
                } else {
                    String num = number.toString();
                    number.setLength(0);

                    switch (c) {
                        case 'd' -> result.append(Integer.parseInt(num) * 24).append("H");
                        case 'h' -> result.append(num).append("H");
                        case 'm' -> result.append(num).append("M");
                        case 's' -> result.append(num).append("S");
                    }
                }
            }

            return result.toString();
        }
    };

    /**
     * Serializer for java.time.Instant.
     */
    public static final TypeSerializer<java.time.Instant> INSTANT_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(java.time.@NotNull Instant value) {
            return value.toString();
        }

        @Override
        public java.time.@Nullable Instant deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            return java.time.Instant.parse(String.valueOf(value));
        }
    };

    /**
     * Serializer for java.time.LocalDate.
     */
    public static final TypeSerializer<java.time.LocalDate> LOCAL_DATE_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(java.time.@NotNull LocalDate value) {
            return value.toString();
        }

        @Override
        public java.time.@Nullable LocalDate deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            return java.time.LocalDate.parse(String.valueOf(value));
        }
    };

    /**
     * Serializer for java.time.LocalDateTime.
     */
    public static final TypeSerializer<java.time.LocalDateTime> LOCAL_DATE_TIME_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(java.time.@NotNull LocalDateTime value) {
            return value.toString();
        }

        @Override
        public java.time.@Nullable LocalDateTime deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            return java.time.LocalDateTime.parse(String.valueOf(value));
        }
    };

    /**
     * Serializer for java.util.regex.Pattern.
     */
    public static final TypeSerializer<java.util.regex.Pattern> PATTERN_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(java.util.regex.@NotNull Pattern value) {
            return value.pattern();
        }

        @Override
        public java.util.regex.@Nullable Pattern deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            return java.util.regex.Pattern.compile(String.valueOf(value));
        }
    };

    /**
     * Serializer for Class objects (stores as fully qualified class name).
     */
    public static final TypeSerializer<Class<?>> CLASS_SERIALIZER = new TypeSerializer<>() {
        @Override
        public @Nullable Object serialize(@NotNull Class<?> value) {
            return value.getName();
        }

        @Override
        public @Nullable Class<?> deserialize(@Nullable Object value, @NotNull Type type) {
            if (value == null) return null;
            try {
                return Class.forName(String.valueOf(value));
            } catch (ClassNotFoundException e) {
                throw new RuntimeException("Class not found: " + value, e);
            }
        }
    };
}

