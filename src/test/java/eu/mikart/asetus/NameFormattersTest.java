package eu.mikart.asetus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NameFormattersTest {

    @Test
    void testIdentity() {
        assertEquals("myFieldName", NameFormatters.IDENTITY.format("myFieldName"));
        assertEquals("simpleField", NameFormatters.IDENTITY.format("simpleField"));
    }

    @Test
    void testLowerUnderscore() {
        assertEquals("my_field_name", NameFormatters.LOWER_UNDERSCORE.format("myFieldName"));
        assertEquals("simple", NameFormatters.LOWER_UNDERSCORE.format("simple"));
        assertEquals("u_r_l", NameFormatters.LOWER_UNDERSCORE.format("URL"));
        assertEquals("http_u_r_l", NameFormatters.LOWER_UNDERSCORE.format("httpURL"));
    }

    @Test
    void testUpperUnderscore() {
        assertEquals("MY_FIELD_NAME", NameFormatters.UPPER_UNDERSCORE.format("myFieldName"));
        assertEquals("SIMPLE", NameFormatters.UPPER_UNDERSCORE.format("simple"));
    }

    @Test
    void testLowerKebab() {
        assertEquals("my-field-name", NameFormatters.LOWER_KEBAB.format("myFieldName"));
        assertEquals("simple", NameFormatters.LOWER_KEBAB.format("simple"));
    }

    @Test
    void testUpperKebab() {
        assertEquals("MY-FIELD-NAME", NameFormatters.UPPER_KEBAB.format("myFieldName"));
        assertEquals("SIMPLE", NameFormatters.UPPER_KEBAB.format("simple"));
    }

    @Test
    void testEmptyString() {
        assertEquals("", NameFormatters.LOWER_UNDERSCORE.format(""));
        assertEquals("", NameFormatters.LOWER_KEBAB.format(""));
    }
}

