package com.mahghuuuls.onlysomanypotions;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Enforces package dependency directions and client/server sidedness boundaries across production sources.
 */
class PackageDependencyRulesTest {
    private static final String ROOT_PACKAGE = "com.mahghuuuls.onlysomanypotions";
    private static final Pattern IMPORT_PATTERN = Pattern.compile("^\\s*import\\s+(?:static\\s+)?([a-zA-Z0-9_.*]+)\\s*;");

    @Test
    void productionSourcesRespectPackageDependencyAndSidednessRules() throws IOException {
        Path sourceRoot = Paths.get("src", "main", "java", "com", "mahghuuuls", "onlysomanypotions");
        assertTrue(Files.isDirectory(sourceRoot), "Expected production source root at " + sourceRoot.toAbsolutePath());

        List<String> violations = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(sourceRoot)) {
            List<Path> javaFiles = new ArrayList<>();
            paths.filter(path -> path.toString().endsWith(".java")).forEach(javaFiles::add);
            assertTrue(!javaFiles.isEmpty(), "Expected at least one production Java source file");

            for (Path file : javaFiles) {
                Path relative = sourceRoot.relativize(file);
                String subPackage = extractSubPackage(relative);
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    Matcher matcher = IMPORT_PATTERN.matcher(lines.get(i));
                    if (!matcher.find()) {
                        continue;
                    }
                    String imported = matcher.group(1);
                    checkImport(relative.toString(), i + 1, subPackage, imported, violations);
                }
            }
        }

        assertTrue(violations.isEmpty(), "Forbidden package imports found:\n" + String.join("\n", violations));
    }

    private static String extractSubPackage(Path relativeFile) {
        Path parent = relativeFile.getParent();
        if (parent == null) {
            return "";
        }
        return parent.toString().replace('\\', '.').replace('/', '.');
    }

    private static void checkImport(String file, int line, String subPackage, String imported, List<String> violations) {
        boolean isClientPackage = subPackage.equals("client") || subPackage.startsWith("client.");

        // Common, server, bootstrap, config, diagnostic, network, command, and mixin packages must never import client classes.
        if (!isClientPackage) {
            if (imported.startsWith("net.minecraft.client.")
                    || imported.startsWith("net.minecraftforge.client.")
                    || imported.startsWith(ROOT_PACKAGE + ".client.")) {
                violations.add(file + ":" + line + " (" + subPackage + ") must not import client class " + imported);
            }
        }

        // Pure domain policy and state packages must stay decoupled from runtime layers.
        if (subPackage.equals("policy") || subPackage.startsWith("policy.")
                || subPackage.equals("state") || subPackage.startsWith("state.")) {
            List<String> forbidden = Arrays.asList(
                    ROOT_PACKAGE + ".mixin.",
                    ROOT_PACKAGE + ".server.",
                    ROOT_PACKAGE + ".network.",
                    ROOT_PACKAGE + ".command.",
                    ROOT_PACKAGE + ".client."
            );
            for (String prefix : forbidden) {
                if (imported.startsWith(prefix)) {
                    violations.add(file + ":" + line + " (" + subPackage + ") must not depend on " + imported);
                }
            }
        }

        // Pure HUD layout math must not depend on Minecraft client rendering, LWJGL, server, mixin, or network layers.
        if (subPackage.equals("client.layout") || subPackage.startsWith("client.layout.")) {
            List<String> forbidden = Arrays.asList(
                    "net.minecraft.client.",
                    "net.minecraftforge.client.",
                    "org.lwjgl.",
                    ROOT_PACKAGE + ".server.",
                    ROOT_PACKAGE + ".mixin.",
                    ROOT_PACKAGE + ".network."
            );
            for (String prefix : forbidden) {
                if (imported.startsWith(prefix)) {
                    violations.add(file + ":" + line + " (client.layout) must not depend on " + imported);
                }
            }
        }

        // Client packages must never directly import server or mixin internals.
        if (isClientPackage) {
            if (imported.startsWith(ROOT_PACKAGE + ".server.") || imported.startsWith(ROOT_PACKAGE + ".mixin.")) {
                violations.add(file + ":" + line + " (" + subPackage + ") must not import " + imported);
            }
        }
    }
}
