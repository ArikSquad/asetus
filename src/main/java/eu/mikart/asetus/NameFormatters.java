package eu.mikart.asetus;

import org.jetbrains.annotations.NotNull;

public final class NameFormatters {

    private NameFormatters() {
        // Utility class
    }

    /**
     * Identity formatter - keeps field names as-is.
     * <p>Example: {@code myFieldName} → {@code myFieldName}
     */
    public static final NameFormatter IDENTITY = fieldName -> fieldName;

    /**
     * Converts camelCase to lower_snake_case.
     * <p>Example: {@code myFieldName} → {@code my_field_name}
     */
    public static final NameFormatter LOWER_UNDERSCORE = new NameFormatter() {
        @Override
        public @NotNull String format(@NotNull String fieldName) {
            if (fieldName.isEmpty()) {
                return fieldName;
            }

            StringBuilder result = new StringBuilder();
            for (int i = 0; i < fieldName.length(); i++) {
                char c = fieldName.charAt(i);
                if (Character.isUpperCase(c)) {
                    if (i > 0) {
                        result.append('_');
                    }
                    result.append(Character.toLowerCase(c));
                } else {
                    result.append(c);
                }
            }
            return result.toString();
        }
    };

    /**
     * Converts camelCase to UPPER_SNAKE_CASE.
     * <p>Example: {@code myFieldName} → {@code MY_FIELD_NAME}
     */
    public static final NameFormatter UPPER_UNDERSCORE = new NameFormatter() {
        @Override
        public @NotNull String format(@NotNull String fieldName) {
            return LOWER_UNDERSCORE.format(fieldName).toUpperCase();
        }
    };

    /**
     * Converts camelCase to lower-kebab-case.
     * <p>Example: {@code myFieldName} → {@code my-field-name}
     */
    public static final NameFormatter LOWER_KEBAB = new NameFormatter() {
        @Override
        public @NotNull String format(@NotNull String fieldName) {
            if (fieldName.isEmpty()) {
                return fieldName;
            }

            StringBuilder result = new StringBuilder();
            for (int i = 0; i < fieldName.length(); i++) {
                char c = fieldName.charAt(i);
                if (Character.isUpperCase(c)) {
                    if (i > 0) {
                        result.append('-');
                    }
                    result.append(Character.toLowerCase(c));
                } else {
                    result.append(c);
                }
            }
            return result.toString();
        }
    };

    /**
     * Converts camelCase to UPPER-KEBAB-CASE.
     * <p>Example: {@code myFieldName} → {@code MY-FIELD-NAME}
     */
    public static final NameFormatter UPPER_KEBAB = new NameFormatter() {
        @Override
        public @NotNull String format(@NotNull String fieldName) {
            return LOWER_KEBAB.format(fieldName).toUpperCase();
        }
    };
}

