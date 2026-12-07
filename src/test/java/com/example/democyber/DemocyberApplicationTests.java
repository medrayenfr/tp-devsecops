package com.example.democyber;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests d'integration : l'application demarre sur un port aleatoire
 * et on l'interroge en HTTP comme le ferait un navigateur.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DemocyberApplicationTests {

    @Value("${local.server.port}")
    private int port;

    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postJson(String path, String json) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void homePageLoads() throws Exception {
        HttpResponse<String> r = get("/");
        assertThat(r.statusCode()).isEqualTo(200);
        assertThat(r.body()).contains("democyber");
    }

    @Test
    void infoEndpointWorks() throws Exception {
        HttpResponse<String> r = get("/api/info");
        assertThat(r.statusCode()).isEqualTo(200);
        assertThat(r.body()).contains("\"application\":\"democyber\"");
    }

    @Test
    void healthIsUp() throws Exception {
        assertThat(get("/actuator/health").body()).contains("UP");
    }

    @Test
    void scanDetectsFakeGithubToken() throws Exception {
        String fake = "ghp" + "_" + "x".repeat(36);
        HttpResponse<String> r = postJson("/api/scan", "{\"code\":\"String t = '" + fake + "';\"}");
        assertThat(r.body()).contains("\"status\":\"FAILED\"");
    }

    @Test
    void scanPassesOnCleanCode() throws Exception {
        HttpResponse<String> r = postJson("/api/scan", "{\"code\":\"int x = 1;\"}");
        assertThat(r.body()).contains("\"status\":\"PASSED\"");
    }
}
