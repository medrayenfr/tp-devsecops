package com.example.democyber;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@AutoConfigureObservability
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DemocyberApplicationTests {

    @Autowired
    private TestRestTemplate rest;

    @Test
    void homePageLoads() {
        String html = rest.getForObject("/", String.class);
        assertThat(html).contains("democyber");
    }

    @Test
    void infoEndpointWorks() {
        Map<?, ?> info = rest.getForObject("/api/info", Map.class);
        assertThat(info.get("application")).isEqualTo("democyber");
    }

    @Test
    void scanDetectsFakeGithubToken() {
        String code = "String t = \"ghp" + "_" + "x".repeat(36) + "\";";
        Map<?, ?> res = rest.postForObject("/api/scan", Map.of("code", code), Map.class);
        assertThat(res.get("status")).isEqualTo("FAILED");
    }

    @Test
    void scanPassesOnCleanCode() {
        Map<?, ?> res = rest.postForObject("/api/scan", Map.of("code", "int x = 1;"), Map.class);
        assertThat(res.get("status")).isEqualTo("PASSED");
    }

    @Test
    void prometheusEndpointExposed() {
        String metrics = rest.getForObject("/actuator/prometheus", String.class);
        assertThat(metrics).contains("jvm_memory_used_bytes");
    }
}
