package com.example.democyber;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * API REST utilisee par l'interface web (src/main/resources/static/index.html).
 */
@RestController
@RequestMapping("/api")
public class ApiController {

    // TP2 - Etape 2 : faux secret injecte volontairement pour tester Gitleaks
    // private static final String GITHUB_TOKEN = "ghp_1234567890abcdef1234567890abcdef1234";

    private static final List<Map<String, String>> SECRET_PATTERNS = List.of(
            rule("GitHub token", "ghp_[A-Za-z0-9]{36}"),
            rule("AWS access key", "AKIA[0-9A-Z]{16}"),
            rule("Cle privee", "-----BEGIN [A-Z ]*PRIVATE KEY-----"),
            rule("Slack token", "xox[baprs]-[A-Za-z0-9-]{10,}"),
            rule("Mot de passe en clair", "(?i)(password|passwd|pwd)\\s*[:=]\\s*['\"][^'\"]{4,}['\"]")
    );

    private final Counter scanCounter;

    public ApiController(MeterRegistry registry) {
        this.scanCounter = Counter.builder("democyber_secret_scans_total")
                .description("Nombre d'analyses de secrets lancees depuis l'interface web")
                .register(registry);
    }

    private static Map<String, String> rule(String name, String regex) {
        return Map.of("name", name, "regex", regex);
    }

    @GetMapping("/info")
    public Map<String, Object> info() {
        Runtime rt = Runtime.getRuntime();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("application", "democyber");
        m.put("version", "0.0.1-SNAPSHOT");
        m.put("java", System.getProperty("java.version"));
        m.put("uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000);
        m.put("processors", rt.availableProcessors());
        m.put("memoryUsedMb", (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024));
        m.put("memoryMaxMb", rt.maxMemory() / (1024 * 1024));
        m.put("timestamp", Instant.now().toString());
        return m;
    }

    /**
     * Mini-demonstration de ce que fait Gitleaks : recherche de motifs de secrets dans un texte.
     */
    @PostMapping("/scan")
    public Map<String, Object> scan(@RequestBody Map<String, String> body) {
        scanCounter.increment();
        String code = body.getOrDefault("code", "");
        List<Map<String, Object>> findings = SecretScanner.scan(code, SECRET_PATTERNS);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("findings", findings);
        result.put("leaks", findings.size());
        result.put("status", findings.isEmpty() ? "PASSED" : "FAILED");
        return result;
    }

    /** Utilitaire separe pour faciliter les tests unitaires. */
    static final class SecretScanner {
        private SecretScanner() {
        }

        static List<Map<String, Object>> scan(String code, List<Map<String, String>> rules) {
            String[] lines = code.split("\\R", -1);
            List<Map<String, Object>> out = new java.util.ArrayList<>();
            for (int i = 0; i < lines.length; i++) {
                for (Map<String, String> r : rules) {
                    if (Pattern.compile(r.get("regex")).matcher(lines[i]).find()) {
                        Map<String, Object> f = new LinkedHashMap<>();
                        f.put("line", i + 1);
                        f.put("rule", r.get("name"));
                        out.add(f);
                    }
                }
            }
            return out;
        }
    }
}
