package io.github.brooswitminecraft.layeredslopedynamicpaths;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Test;

/**
 * MINECRAFT-556: repository/display-name normalization must never touch the
 * shipped runtime mod ID. These facts are asserted independently so a
 * future edit to any of these files trips a test instead of silently drifting.
 *
 * <p>Layered Block Vanilla Immersion: Dynamic Paths is now the second
 * {@code [[mods]]} entry of the layered-slope-grading build, so its mod id
 * and display name come from {@code paths_mod_id}/{@code paths_mod_name}, and
 * the build's {@code mod_id}, {@code rootProject.name} and jar base name stay
 * layered-slope-grading's (dependents download {@code layeredslopegrading-<v>.jar}).
 */
class MinecraftFiveFiveSixNamingTest {
    @Test
    void shippedModIdIsFrozen() {
        assertEquals("layeredslopedynamicpaths", LayeredSlopeDynamicPathsMod.MODID);
    }

    @Test
    void gradlePropertiesKeepBothModIdsAndTheCombinedDisplayNames() throws IOException {
        Properties props = new Properties();
        try (var in = Files.newInputStream(Path.of("gradle.properties"))) {
            props.load(in);
        }
        assertEquals("layeredslopedynamicpaths", props.getProperty("paths_mod_id"));
        assertEquals("Layered Block Vanilla Immersion: Dynamic Paths", props.getProperty("paths_mod_name"));
        assertEquals("layeredslopegrading", props.getProperty("mod_id"));
        assertEquals("Layered Block Vanilla Immersion", props.getProperty("mod_name"));
    }

    @Test
    void modsTomlDeclaresTheDynamicPathsEntry() throws IOException {
        String toml = Files.readString(Path.of("src/main/templates/META-INF/neoforge.mods.toml"));
        assertTrue(toml.contains("modId=\"${mod_id}\""), "the primary layeredslopegrading entry must stay");
        assertTrue(toml.contains("modId=\"${paths_mod_id}\""), "the layeredslopedynamicpaths entry must be declared");
        assertTrue(toml.contains("[[dependencies.${paths_mod_id}]]"), "the Dynamic Paths entry must declare its own dependencies");
    }

    @Test
    void settingsGradleRootProjectNameIsUnchanged() throws IOException {
        String settings = Files.readString(Path.of("settings.gradle"));
        assertTrue(settings.contains("rootProject.name = \"layered-slope-grading\""),
                "settings.gradle should keep rootProject.name = layered-slope-grading");
    }
}
