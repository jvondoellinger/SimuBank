package com.jvond.simubank.observability;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "newrelic.packaging.enabled", matches = "true")
class NewRelicPackagingIT {
    @TempDir
    Path temporary;

    private Path agentDirectory() {
        return Path.of(System.getProperty("newrelic.agent.directory"));
    }

    @Test
    void javaAgentIsPackagedSeparatelyFromTheSpringBootClasspath() throws Exception {
        try (var agent = new JarFile(agentDirectory().resolve("newrelic.jar").toFile());
            var application = new JarFile(System.getProperty("newrelic.application.jar"))) {
            assertNotNull(agent.getManifest().getMainAttributes().getValue("Premain-Class"));
            var newRelicLibraries = application.stream()
                .map(java.util.jar.JarEntry::getName)
                .filter(name -> name.startsWith("BOOT-INF/lib/newrelic"))
                .toList();
            assertEquals(1, newRelicLibraries.size());
            assertTrue(newRelicLibraries.getFirst().startsWith("BOOT-INF/lib/newrelic-api-"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void forwardingConfigurationDoesNotEmbedCredentialsOrCaptureRequestParameters() throws Exception {
        String source = Files.readString(agentDirectory().resolve("newrelic.yml"));
        Map<String, Object> document = new Yaml(new SafeConstructor(new LoaderOptions())).load(source);
        var common = (Map<String, Object>) document.get("common");
        assertFalse(common.containsKey("license_key"));
        assertFalse(source.contains("NRAK-"));
        assertFalse(source.contains("NRAL"));
        assertEquals(false, common.get("capture_params"));
        assertEquals(false, common.get("audit_mode"));
        var logging = (Map<String, Object>) common.get("application_logging");
        var forwarding = (Map<String, Object>) logging.get("forwarding");
        assertEquals(true, logging.get("enabled"));
        assertEquals(true, forwarding.get("enabled"));
        assertEquals(false, ((Map<String, Object>) forwarding.get("context_data")).get("enabled"));
        var attributes = (Map<String, Object>) common.get("attributes");
        assertTrue(((List<String>) attributes.get("exclude"))
            .containsAll(List.of("request.parameters.*", "request.headers.*")));
    }

    @Test
    void packagedAgentLoadsOnTheJdkWithoutCredentialsOrRemoteIngestion() throws Exception {
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        Path javaExecutable = Path.of(System.getProperty("java.home"), "bin", executable);
        Path output = temporary.resolve("agent-smoke.log");
        var builder = new ProcessBuilder(javaExecutable.toString(),
            "-javaagent:" + agentDirectory().resolve("newrelic.jar"),
            "-Dnewrelic.config.file=" + agentDirectory().resolve("newrelic.yml"),
            "-Dnewrelic.config.agent_enabled=false", "-version");
        builder.environment()
            .keySet()
            .removeIf(key -> key.startsWith("NEW_RELIC_")
                || List.of("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS").contains(key));
        builder.redirectErrorStream(true).redirectOutput(output.toFile());
        Process process = builder.start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "The disabled agent must exit promptly.");
            assertEquals(0, process.exitValue(), Files.readString(output));
            String log = Files.readString(output).toLowerCase(java.util.Locale.ROOT);
            assertTrue(log.contains("disabled"), log);
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }
}
