package eu.mikart.asetus;

import eu.mikart.asetus.annotation.Comment;
import eu.mikart.asetus.annotation.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class YamlConfigurationsTest {

    private static Path testOutputDir;

    @BeforeAll
    static void setupOutputDir() throws IOException {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        testOutputDir = Path.of("build/test-configs-" + suffix);
        Files.createDirectories(testOutputDir);
        System.out.println("Test config output directory: " + testOutputDir.toAbsolutePath());
    }

    private Path getTestFile(String name) {
        return testOutputDir.resolve(name);
    }

    @Test
    void testCreateDefault() {
        TestConfig config = YamlConfigurations.createDefault(TestConfig.class);

        assertEquals("default", config.name);
        assertTrue(config.enabled);
        assertEquals(42, config.count);
        assertEquals(List.of("one", "two", "three"), config.items);
    }

    @Test
    void testSaveAndLoad() {
        Path configPath = getTestFile("save-and-load.yml");

        TestConfig config = YamlConfigurations.createDefault(TestConfig.class);
        config.name = "modified";
        config.count = 100;

        YamlConfigurations.save(configPath, config);
        System.out.println("Saved config to: " + configPath.toAbsolutePath());

        TestConfig loaded = YamlConfigurations.load(configPath, TestConfig.class);

        assertEquals("modified", loaded.name);
        assertEquals(100, loaded.count);
        assertTrue(loaded.enabled);
    }

    @Test
    void testUpdate() {
        Path configPath = getTestFile("update-test.yml");

        // First update creates the file
        TestConfig config1 = YamlConfigurations.update(configPath, TestConfig.class);
        assertEquals("default", config1.name);
        System.out.println("Created config at: " + configPath.toAbsolutePath());

        // Modify and save
        config1.name = "modified";
        YamlConfigurations.save(configPath, config1);

        // Update preserves existing values
        TestConfig config2 = YamlConfigurations.update(configPath, TestConfig.class);
        assertEquals("modified", config2.name);
    }

    @Test
    void testNestedConfiguration() {
        Path configPath = getTestFile("nested-config.yml");

        NestedConfig config = YamlConfigurations.update(configPath, NestedConfig.class);
        System.out.println("Created nested config at: " + configPath.toAbsolutePath());

        assertNotNull(config.database);
        assertEquals("localhost", config.database.host);
        assertEquals(3306, config.database.port);
    }

    @Test
    void testWithNameFormatter() {
        Path configPath = getTestFile("formatted-names.yml");

        YamlConfigurationProperties properties = YamlConfigurationProperties.newBuilder()
                .setNameFormatter(NameFormatters.LOWER_UNDERSCORE)
                .build();

        TestConfig config = YamlConfigurations.update(configPath, TestConfig.class, properties);
        System.out.println("Created formatted config at: " + configPath.toAbsolutePath());

        String yaml = YamlConfigurations.toYamlString(config, properties);
        assertTrue(yaml.contains("my_field_name:"));
    }

    @Test
    void testWithHeader() {
        Path configPath = getTestFile("with-header.yml");

        YamlConfigurationProperties properties = YamlConfigurationProperties.newBuilder()
                .header("Test Configuration\nVersion 1.0")
                .build();

        TestConfig config = YamlConfigurations.update(configPath, TestConfig.class, properties);
        System.out.println("Created config with header at: " + configPath.toAbsolutePath());

        String yaml = YamlConfigurations.toYamlString(config, properties);
        assertTrue(yaml.startsWith("# Test Configuration"));
        assertTrue(yaml.contains("# Version 1.0"));
    }

    @Test
    void testEnumSerialization() {
        Path configPath = getTestFile("enum-config.yml");

        EnumConfig config = YamlConfigurations.update(configPath, EnumConfig.class);
        System.out.println("Created enum config at: " + configPath.toAbsolutePath());

        assertEquals(TestEnum.VALUE_ONE, config.testEnum);

        config.testEnum = TestEnum.VALUE_TWO;
        YamlConfigurations.save(configPath, config);

        EnumConfig loaded = YamlConfigurations.load(configPath, EnumConfig.class);
        assertEquals(TestEnum.VALUE_TWO, loaded.testEnum);
    }

    @Test
    void testMapSerialization() {
        Path configPath = getTestFile("map-config.yml");

        MapConfig config = YamlConfigurations.update(configPath, MapConfig.class);
        System.out.println("Created map config at: " + configPath.toAbsolutePath());

        assertEquals(2, config.settings.size());
        assertEquals("value1", config.settings.get("key1"));
    }

    @Test
    void testComments() {
        Path configPath = getTestFile("comments-config.yml");

        YamlConfigurationProperties properties = YamlConfigurationProperties.newBuilder()
                .build();

        CommentedConfig config = YamlConfigurations.update(configPath, CommentedConfig.class, properties);
        System.out.println("Created commented config at: " + configPath.toAbsolutePath());

        String yaml = YamlConfigurations.toYamlString(config, properties);
        assertTrue(yaml.contains("# This is a comment"));
        assertTrue(yaml.contains("# Multi-line"));
        assertTrue(yaml.contains("# comment here"));
    }

    @Test
    void testNonConfigurationClassThrowsException() {
        assertThrows(ConfigurationException.class, () -> {
            YamlConfigurations.createDefault(String.class);
        });
    }

    @Test
    void testComplexConfiguration() {
        Path configPath = getTestFile("complex-config.yml");

        YamlConfigurationProperties properties = YamlConfigurationProperties.newBuilder()
                .header("""
                        ┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓
                        ┃     Complex Config Test      ┃
                        ┃    Generated by Asetus       ┃
                        ┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛""")
                .setNameFormatter(NameFormatters.LOWER_UNDERSCORE)
                .build();

        ComplexConfig config = YamlConfigurations.update(configPath, ComplexConfig.class, properties);
        System.out.println("Created complex config at: " + configPath.toAbsolutePath());

        assertNotNull(config);
        assertEquals("en", config.language);
        assertFalse(config.debug);
    }

    @Configuration
    static class TestConfig {
        @Comment("The name")
        private String name = "default";
        private boolean enabled = true;
        private int count = 42;
        private List<String> items = List.of("one", "two", "three");
        private String myFieldName = "test";
    }

    @Configuration
    static class NestedConfig {
        private String appName = "MyApp";
        private DatabaseConfig database = new DatabaseConfig();

        @Configuration
        static class DatabaseConfig {
            private String host = "localhost";
            private int port = 3306;
            private String username = "root";
        }
    }

    @Configuration
    static class EnumConfig {
        private TestEnum testEnum = TestEnum.VALUE_ONE;
    }

    enum TestEnum {
        VALUE_ONE,
        VALUE_TWO,
        VALUE_THREE
    }

    @Configuration
    static class MapConfig {
        private Map<String, String> settings = Map.of("key1", "value1", "key2", "value2");
    }

    @Configuration
    static class CommentedConfig {
        @Comment("This is a comment")
        private String field1 = "value1";

        @Comment({"Multi-line", "comment here"})
        private String field2 = "value2";
    }

    @Configuration
    static class ComplexConfig {
        @Comment("Locale of the default language file to use")
        private String language = "en";

        @Comment("Whether to display locales based on the locale of the player")
        private boolean usePlayerLocale = true;

        @Comment("""
                Whether to enable developer debug mode. This will print additional information to the console.
                I don't recommend enabling this if you don't know what you're doing.""")
        private boolean debug = false;

        @Comment("Whether to enable the plugin's update checker")
        private boolean updateChecker = true;

        @Comment("Database settings")
        private DatabaseSettings database = new DatabaseSettings();

        @Comment("Secure settings")
        private SecureSettings secure = new SecureSettings();

        @Configuration
        static class DatabaseSettings {
            @Comment("Type of database to use (SQLITE, MYSQL, MARIADB)")
            private DatabaseType type = DatabaseType.SQLITE;

            @Comment("Database credentials")
            private Credentials credentials = new Credentials();

            @Configuration
            static class Credentials {
                private String host = "localhost";
                private int port = 3306;
                private String database = "myapp";
                private String username = "root";
                private String password = "pa55w0rd";
            }
        }

        enum DatabaseType {
            SQLITE, MYSQL, MARIADB
        }

        @Configuration
        static class SecureSettings {
            @Comment("Security mode to use")
            private AuthMode type = AuthMode.PASSWORD;

            @Comment("Allow actions without authentication")
            private boolean allowActions = true;

            @Comment("IP-based automatic login")
            private boolean ipCheck = false;

            @Comment("Maximum login attempts before kick")
            private int maxTries = 10;

            @Comment("Actions to take on max tries")
            private List<String> actionsOnMaxTries = List.of(
                    "KICK;<red>You have reached the maximum number of login attempts."
            );
        }

        enum AuthMode {
            PASSWORD, PIN, NO_COMMANDS
        }
    }
}

