package eu.mikart.asetus;

import eu.mikart.asetus.annotation.Configuration;
import eu.mikart.asetus.internal.CommentedYamlWriter;
import eu.mikart.asetus.internal.ConfigurationSerializer;
import org.jetbrains.annotations.NotNull;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;
import org.yaml.snakeyaml.representer.Representer;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class YamlConfigurations {

    private static final YamlConfigurationProperties DEFAULT_PROPERTIES = YamlConfigurationProperties.newBuilder().build();

    private YamlConfigurations() {}

    @NotNull
    public static <T> T load(@NotNull Path path, @NotNull Class<T> type) {
        return load(path, type, DEFAULT_PROPERTIES);
    }

    @NotNull
    public static <T> T load(@NotNull Path path, @NotNull Class<T> type, @NotNull YamlConfigurationProperties properties) {
        validateConfigurationClass(type);

        if (!Files.exists(path)) {
            throw new ConfigurationException("Configuration file does not exist: " + path);
        }

        try (BufferedReader reader = Files.newBufferedReader(path, properties.getCharset())) {
            return load(reader, type, properties);
        } catch (IOException e) {
            throw new ConfigurationException("Failed to read configuration file: " + path, e);
        }
    }

    @NotNull
    public static <T> T load(@NotNull Reader reader, @NotNull Class<T> type, @NotNull YamlConfigurationProperties properties) {
        validateConfigurationClass(type);

        Yaml yaml = createYaml();
        Map<String, Object> data = yaml.load(reader);

        if (data == null) {
            data = new LinkedHashMap<>();
        }

        ConfigurationSerializer serializer = new ConfigurationSerializer(properties);
        return serializer.deserialize(data, type);
    }

    @NotNull
    public static <T> T load(@NotNull InputStream inputStream, @NotNull Class<T> type, @NotNull YamlConfigurationProperties properties) {
        return load(new InputStreamReader(inputStream, properties.getCharset()), type, properties);
    }

    public static void save(@NotNull Path path, @NotNull Object config) {
        save(path, config, DEFAULT_PROPERTIES);
    }

    public static void save(@NotNull Path path, @NotNull Object config, @NotNull YamlConfigurationProperties properties) {
        validateConfigurationClass(config.getClass());

        try {
            // Create parent directories if they don't exist
            Path parent = path.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }

            try (BufferedWriter writer = Files.newBufferedWriter(path, properties.getCharset())) {
                save(writer, config, properties);
            }
        } catch (IOException e) {
            throw new ConfigurationException("Failed to write configuration file: " + path, e);
        }
    }

    public static void save(@NotNull Writer writer, @NotNull Object config, @NotNull YamlConfigurationProperties properties) {
        validateConfigurationClass(config.getClass());

        CommentedYamlWriter yamlWriter = new CommentedYamlWriter(properties);
        String yaml = yamlWriter.write(config);

        try {
            writer.write(yaml);
            writer.flush();
        } catch (IOException e) {
            throw new ConfigurationException("Failed to write configuration", e);
        }
    }

    public static void save(@NotNull OutputStream outputStream, @NotNull Object config, @NotNull YamlConfigurationProperties properties) {
        save(new OutputStreamWriter(outputStream, properties.getCharset()), config, properties);
    }

    @NotNull
    public static <T> T update(@NotNull Path path, @NotNull Class<T> type) {
        return update(path, type, DEFAULT_PROPERTIES);
    }

    @NotNull
    public static <T> T update(@NotNull Path path, @NotNull Class<T> type, @NotNull YamlConfigurationProperties properties) {
        validateConfigurationClass(type);

        ConfigurationSerializer serializer = new ConfigurationSerializer(properties);
        T config;

        if (Files.exists(path)) {
            // Load existing configuration
            try (BufferedReader reader = Files.newBufferedReader(path, properties.getCharset())) {
                Yaml yaml = createYaml();
                Map<String, Object> existingData = yaml.load(reader);

                if (existingData == null) {
                    existingData = new LinkedHashMap<>();
                }

                // Create default and get its data
                T defaultConfig = serializer.createDefault(type);
                Map<String, Object> defaultData = serializer.serialize(defaultConfig);

                // Merge: existing values override defaults
                Map<String, Object> mergedData = deepMerge(defaultData, existingData);

                // Deserialize merged data
                config = serializer.deserialize(mergedData, type);
            } catch (IOException e) {
                throw new ConfigurationException("Failed to read configuration file: " + path, e);
            }
        } else {
            // Create new default configuration
            config = serializer.createDefault(type);
        }

        // Save the configuration (to add any new fields and update comments)
        save(path, config, properties);

        return config;
    }

    @NotNull
    public static <T> T createDefault(@NotNull Class<T> type) {
        return createDefault(type, DEFAULT_PROPERTIES);
    }

    @NotNull
    public static <T> T createDefault(@NotNull Class<T> type, @NotNull YamlConfigurationProperties properties) {
        validateConfigurationClass(type);
        ConfigurationSerializer serializer = new ConfigurationSerializer(properties);
        return serializer.createDefault(type);
    }

    @NotNull
    public static String toYamlString(@NotNull Object config, @NotNull YamlConfigurationProperties properties) {
        validateConfigurationClass(config.getClass());
        CommentedYamlWriter writer = new CommentedYamlWriter(properties);
        return writer.write(config);
    }

    @NotNull
    private static Yaml createYaml() {
        LoaderOptions loaderOptions = new LoaderOptions();
        loaderOptions.setAllowDuplicateKeys(false);

        DumperOptions dumperOptions = new DumperOptions();
        dumperOptions.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        dumperOptions.setPrettyFlow(true);

        Representer representer = new Representer(dumperOptions);
        representer.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);

        return new Yaml(new Constructor(loaderOptions), representer, dumperOptions, loaderOptions);
    }

    @NotNull
    @SuppressWarnings("unchecked")
    private static Map<String, Object> deepMerge(@NotNull Map<String, Object> base, @NotNull Map<String, Object> override) {
        Map<String, Object> result = new LinkedHashMap<>(base);

        for (Map.Entry<String, Object> entry : override.entrySet()) {
            String key = entry.getKey();
            Object overrideValue = entry.getValue();

            if (result.containsKey(key)) {
                Object baseValue = result.get(key);

                if (baseValue instanceof Map && overrideValue instanceof Map) {
                    // Recursively merge nested maps
                    result.put(key, deepMerge(
                            (Map<String, Object>) baseValue,
                            (Map<String, Object>) overrideValue
                    ));
                } else {
                    // Override value takes precedence
                    result.put(key, overrideValue);
                }
            } else {
                // Key doesn't exist in base, add it
                result.put(key, overrideValue);
            }
        }

        return result;
    }

    private static void validateConfigurationClass(@NotNull Class<?> type) {
        if (!type.isAnnotationPresent(Configuration.class)) {
            throw new ConfigurationException(
                    "Class " + type.getName() + " must be annotated with @Configuration"
            );
        }
    }
}

