package eu.mikart.asetus;

import eu.mikart.asetus.serializer.TypeSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class YamlConfigurationProperties {

    private final Map<Class<?>, TypeSerializer<?>> serializers;
    private final List<PostProcessorEntry<?>> postProcessors;
    private final NameFormatter nameFormatter;
    private final Charset charset;
    private final String header;
    private final int indentSize;
    private final boolean outputNulls;

    private YamlConfigurationProperties(Builder<?> builder) {
        this.serializers = new HashMap<>(builder.serializers);
        this.postProcessors = new ArrayList<>(builder.postProcessors);
        this.nameFormatter = builder.nameFormatter;
        this.charset = builder.charset;
        this.header = builder.header;
        this.indentSize = builder.indentSize;
        this.outputNulls = builder.outputNulls;
    }

    /**
     * Creates a new builder for YamlConfigurationProperties.
     *
     * @return a new builder instance
     */
    @NotNull
    public static Builder<?> newBuilder() {
        return new Builder<>();
    }

    /**
     * Gets a serializer for the given type.
     *
     * @param type the type to get a serializer for
     * @param <T> the type
     * @return the serializer, or null if none is registered
     */
    @Nullable
    @SuppressWarnings("unchecked")
    public <T> TypeSerializer<T> getSerializer(@NotNull Class<T> type) {
        return (TypeSerializer<T>) serializers.get(type);
    }

    /**
     * Gets all registered post-processors.
     *
     * @return the list of post-processor entries
     */
    @NotNull
    public List<PostProcessorEntry<?>> getPostProcessors() {
        return postProcessors;
    }

    /**
     * Gets the name formatter.
     *
     * @return the name formatter
     */
    @NotNull
    public NameFormatter getNameFormatter() {
        return nameFormatter;
    }

    /**
     * Gets the charset for reading/writing files.
     *
     * @return the charset
     */
    @NotNull
    public Charset getCharset() {
        return charset;
    }

    /**
     * Gets the file header.
     *
     * @return the header, or null if none
     */
    @Nullable
    public String getHeader() {
        return header;
    }

    /**
     * Gets the indent size for YAML output.
     *
     * @return the indent size
     */
    public int getIndentSize() {
        return indentSize;
    }

    /**
     * Whether to output null values.
     *
     * @return true if null values should be output
     */
    public boolean isOutputNulls() {
        return outputNulls;
    }

    /**
     * Creates a new builder based on this properties instance.
     *
     * @return a new builder with the same settings
     */
    @NotNull
    public Builder<?> toBuilder() {
        Builder<?> builder = new Builder<>();
        builder.serializers.putAll(this.serializers);
        builder.postProcessors.addAll(this.postProcessors);
        builder.nameFormatter = this.nameFormatter;
        builder.charset = this.charset;
        builder.header = this.header;
        builder.indentSize = this.indentSize;
        builder.outputNulls = this.outputNulls;
        return builder;
    }

    /**
     * Entry for a post-processor with its filter.
     *
     * @param <T> the type being processed
     */
    public record PostProcessorEntry<T>(
            @NotNull ConfigurationElementFilter filter,
            @NotNull PostProcessor<T> processor
    ) {}

    /**
     * Builder for YamlConfigurationProperties.
     *
     * @param <B> the builder type for fluent API
     */
    public static class Builder<B extends Builder<B>> {
        private final Map<Class<?>, TypeSerializer<?>> serializers = new HashMap<>();
        private final List<PostProcessorEntry<?>> postProcessors = new ArrayList<>();
        private NameFormatter nameFormatter = NameFormatters.IDENTITY;
        private Charset charset = StandardCharsets.UTF_8;
        private String header = null;
        private int indentSize = 2;
        private boolean outputNulls = false;

        protected Builder() {
        }

        @SuppressWarnings("unchecked")
        protected B self() {
            return (B) this;
        }

        /**
         * Adds a custom serializer for a type.
         *
         * @param type the type to serialize
         * @param serializer the serializer
         * @param <T> the type
         * @return this builder
         */
        @NotNull
        public <T> B addSerializer(@NotNull Class<T> type, @NotNull TypeSerializer<T> serializer) {
            serializers.put(type, serializer);
            return self();
        }

        /**
         * Adds a post-processor for matching fields.
         *
         * @param filter the filter to select fields
         * @param processor the processor to apply
         * @param <T> the value type
         * @return this builder
         */
        @NotNull
        public <T> B addPostProcessor(@NotNull ConfigurationElementFilter filter, @NotNull PostProcessor<T> processor) {
            postProcessors.add(new PostProcessorEntry<>(filter, processor));
            return self();
        }

        /**
         * Sets the name formatter for converting field names to YAML keys.
         *
         * @param formatter the name formatter
         * @return this builder
         */
        @NotNull
        public B setNameFormatter(@NotNull NameFormatter formatter) {
            this.nameFormatter = formatter;
            return self();
        }

        /**
         * Sets the charset for reading/writing files.
         *
         * @param charset the charset
         * @return this builder
         */
        @NotNull
        public B charset(@NotNull Charset charset) {
            this.charset = charset;
            return self();
        }

        /**
         * Sets the file header (appears as comments at the top of the file).
         *
         * @param header the header text
         * @return this builder
         */
        @NotNull
        public B header(@Nullable String header) {
            this.header = header;
            return self();
        }

        /**
         * Sets the indent size for YAML output.
         *
         * @param size the indent size (default is 2)
         * @return this builder
         */
        @NotNull
        public B indentSize(int size) {
            this.indentSize = size;
            return self();
        }

        /**
         * Sets whether to output null values.
         *
         * @param outputNulls true to output null values
         * @return this builder
         */
        @NotNull
        public B outputNulls(boolean outputNulls) {
            this.outputNulls = outputNulls;
            return self();
        }

        /**
         * Builds the YamlConfigurationProperties.
         *
         * @return the built properties
         */
        @NotNull
        public YamlConfigurationProperties build() {
            return new YamlConfigurationProperties(this);
        }
    }
}

