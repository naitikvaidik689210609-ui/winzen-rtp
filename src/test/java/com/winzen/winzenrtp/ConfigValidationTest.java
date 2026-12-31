package com.winzen.winzenrtp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ConfigValidationTest {

    private YamlConfiguration load(String name) throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/" + name)) {
            assertNotNull(stream, name);
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return YamlConfiguration.loadConfiguration(reader);
            }
        }
    }

    @Test
    void radiiAreValid() throws IOException {
        YamlConfiguration config = load("config.yml");
        for (String dimension : new String[] {"overworld", "nether", "end"}) {
            String path = "dimensions." + dimension + ".";
            assertTrue(config.getInt(path + "min-radius") < config.getInt(path + "max-radius"), dimension);
        }
    }

    @Test
    void pluginMetadataMatches() throws IOException {
        YamlConfiguration plugin = load("plugin.yml");
        assertEquals("1.2.0", plugin.getString("version"));
        assertEquals("26.3", plugin.getString("api-version"));
    }
}
