package com.mahghuuuls.onlysomanypotions;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Enforces package dependency directions, MC/Forge isolation, acyclicity, and client/server sidedness boundaries.
 */
class PackageDependencyRulesTest {
    private static final String ROOT_PACKAGE = "com.mahghuuuls.onlysomanypotions";
    private static final Pattern IMPORT_PATTERN = Pattern.compile("^\\s*import\\s+(?:static\\s+)?([a-zA-Z0-9_.*]+)\\s*;");
    private static final Pattern FQN_CLIENT_PATTERN = Pattern.compile("\\bnet\\.minecraft(?:forge)?\\.client\\.");
    private static final Pattern FQN_LAYOUT_FORBIDDEN_PATTERN = Pattern.compile("\\b(?:net\\.minecraft(?:forge)?|org\\.lwjgl)\\.");
    private static final Pattern OPTIONAL_MOD_PATTERN = Pattern.compile("\\b(?:electroblob|com\\.mahghuuuls\\.jawms)\\.");

    @Test
    void productionSourcesRespectPackageDependencyAndSidednessRules() throws IOException {
        Path sourceRoot = Paths.get("src", "main", "java", "com", "mahghuuuls", "onlysomanypotions");
        assertTrue(Files.isDirectory(sourceRoot), "Expected production source root at " + sourceRoot.toAbsolutePath());

        List<String> violations = new ArrayList<>();
        Map<String, Set<String>> subPackageGraph = new HashMap<>();

        try (Stream<Path> paths = Files.walk(sourceRoot)) {
            List<Path> javaFiles = new ArrayList<>();
            paths.filter(path -> path.toString().endsWith(".java")).forEach(javaFiles::add);
            assertTrue(!javaFiles.isEmpty(), "Expected at least one production Java source file");

            for (Path file : javaFiles) {
                Path relative = sourceRoot.relativize(file);
                String relStr = relative.toString().replace('\\', '/');
                String subPackage = extractSubPackage(relative);
                boolean isClientPackage = subPackage.equals("client")
                        || subPackage.startsWith("client.")
                        || subPackage.equals("mixin.client")
                        || subPackage.startsWith("mixin.client.");
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);

                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i);
                    if (!isClientPackage && FQN_CLIENT_PATTERN.matcher(line).find()) {
                        violations.add(relStr + ":" + (i + 1) + " (" + subPackage + ") references client class directly");
                    }
                    if ((subPackage.equals("client.layout") || subPackage.startsWith("client.layout."))
                            && FQN_LAYOUT_FORBIDDEN_PATTERN.matcher(line).find()) {
                        violations.add(relStr + ":" + (i + 1) + " (" + subPackage + ") references forbidden MC/Forge/LWJGL class directly");
                    }
                    if (OPTIONAL_MOD_PATTERN.matcher(line).find()) {
                        violations.add(relStr + ":" + (i + 1) + " (" + subPackage + ") must not reference optional mod classes");
                    }
                    Matcher matcher = IMPORT_PATTERN.matcher(line);
                    if (!matcher.find()) {
                        continue;
                    }
                    String imported = matcher.group(1);
                    checkImport(relStr, i + 1, subPackage, imported, violations);
                    recordSubPackageEdge(subPackage, imported, subPackageGraph);
                }
            }
        }

        checkForSubPackageCycles(subPackageGraph, violations);
        verifyClientOnlyMixinRegistration(sourceRoot, violations);
        assertTrue(violations.isEmpty(), "Architecture dependency violations found:\n" + String.join("\n", violations));
    }

    private static void verifyClientOnlyMixinRegistration(Path sourceRoot, List<String> violations) throws IOException {
        Path mixinConfig = Paths.get("src", "main", "resources", "mixins.onlysomanypotions.json");
        assertTrue(Files.isRegularFile(mixinConfig), "Expected mixins.onlysomanypotions.json");
        String json = new String(Files.readAllBytes(mixinConfig), StandardCharsets.UTF_8);
        String commonSection = extractJsonArray(json, "mixins");
        String serverSection = extractJsonArray(json, "server");
        String clientSection = extractJsonArray(json, "client");

        Path clientMixinDir = sourceRoot.resolve("mixin").resolve("client");
        if (!Files.isDirectory(clientMixinDir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(clientMixinDir)) {
            paths.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                String simple = p.getFileName().toString().replace(".java", "");
                String entry = "\"client." + simple + "\"";
                if (commonSection.contains(entry) || serverSection.contains(entry)) {
                    violations.add("Client-only mixin " + entry + " must never be listed in common mixins or server sections");
                }
                if (!clientSection.contains(entry)) {
                    violations.add("Client-only mixin " + entry + " must be registered in client section of mixins.onlysomanypotions.json");
                }
            });
        }
    }

    private static String extractJsonArray(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL).matcher(json);
        return m.find() ? m.group(1) : "";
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
        boolean isClientMixinPackage = subPackage.equals("mixin.client") || subPackage.startsWith("mixin.client.");

        // Common, server, bootstrap, config, diagnostic, network, command, and common mixin packages must never import client classes.
        if (!isClientPackage && !isClientMixinPackage) {
            if (imported.startsWith("net.minecraft.client.")
                    || imported.startsWith("net.minecraftforge.client.")
                    || imported.startsWith(ROOT_PACKAGE + ".client.")) {
                violations.add(file + ":" + line + " (" + subPackage + ") must not import client class " + imported);
            }
        }

        // Pure domain policy classes must remain completely independent of Minecraft/Forge and runtime layers.
        if (subPackage.equals("policy") || subPackage.startsWith("policy.")) {
            if (imported.startsWith("net.minecraft.") || imported.startsWith("net.minecraftforge.")) {
                violations.add(file + ":" + line + " (policy) must not import Minecraft/Forge class " + imported);
            }
        }

        // Non-codec state classes must remain independent of Minecraft/Forge; only RestrictionNbtCodec bridges NBT.
        if ((subPackage.equals("state") || subPackage.startsWith("state."))
                && !file.endsWith("/RestrictionNbtCodec.java")) {
            if (imported.startsWith("net.minecraft.") || imported.startsWith("net.minecraftforge.")) {
                violations.add(file + ":" + line + " (state) non-codec class must not import Minecraft/Forge class " + imported);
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
                    "net.minecraft.",
                    "net.minecraftforge.",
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

    private static void recordSubPackageEdge(String fromPkg, String imported, Map<String, Set<String>> graph) {
        if (fromPkg.isEmpty() || !imported.startsWith(ROOT_PACKAGE + ".")) {
            return;
        }
        String remainder = imported.substring(ROOT_PACKAGE.length() + 1);
        String[] parts = remainder.split("\\.");
        StringBuilder pkgBuilder = new StringBuilder();
        for (int i = 0; i < parts.length - 1; i++) {
            if (!parts[i].isEmpty() && Character.isUpperCase(parts[i].charAt(0))) {
                break; // Nested class segment
            }
            if (pkgBuilder.length() > 0) {
                pkgBuilder.append('.');
            }
            pkgBuilder.append(parts[i]);
        }
        String targetPkg = pkgBuilder.toString();
        if (targetPkg.isEmpty() || targetPkg.equals(fromPkg)) {
            return;
        }
        Set<String> targets = graph.get(fromPkg);
        if (targets == null) {
            targets = new HashSet<>();
            graph.put(fromPkg, targets);
        }
        targets.add(targetPkg);
    }

    private static void checkForSubPackageCycles(Map<String, Set<String>> graph, List<String> violations) {
        Set<String> visited = new HashSet<>();
        Set<String> visiting = new HashSet<>();
        for (String pkg : graph.keySet()) {
            dfsCycle(pkg, graph, visited, visiting, new ArrayList<String>(), violations);
        }
    }

    private static void dfsCycle(
            String node,
            Map<String, Set<String>> graph,
            Set<String> visited,
            Set<String> visiting,
            List<String> stack,
            List<String> violations) {
        if (visiting.contains(node)) {
            violations.add("Circular sub-package dependency detected: " + String.join(" -> ", stack) + " -> " + node);
            return;
        }
        if (visited.contains(node)) {
            return;
        }
        visiting.add(node);
        stack.add(node);
        Set<String> neighbors = graph.get(node);
        if (neighbors != null) {
            for (String next : neighbors) {
                dfsCycle(next, graph, visited, visiting, stack, violations);
            }
        }
        stack.remove(stack.size() - 1);
        visiting.remove(node);
        visited.add(node);
    }
}
