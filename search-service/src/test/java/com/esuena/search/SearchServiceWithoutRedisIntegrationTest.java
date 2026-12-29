package com.esuena.search;

import com.esuena.search.testsupport.ItineraryTableFixture;
import com.esuena.search.testsupport.RedisTestConnections;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SearchServiceWithoutRedisIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> postgres = ItineraryTableFixture.newPostgresWithItinerarySchema();

    @DynamicPropertySource
    static void connectToPostgresAndToARedisThatIsDown(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", postgres::getJdbcUrl);
        properties.add("spring.datasource.username", postgres::getUsername);
        properties.add("spring.datasource.password", postgres::getPassword);
        properties.add("spring.data.redis.host", () -> "localhost");
        properties.add("spring.data.redis.port", () -> RedisTestConnections.PORT_WITH_NOTHING_LISTENING);
    }

    @Autowired
    private TestRestTemplate http;

    @LocalServerPort
    private int port;

    @BeforeEach
    void startWithFiftyItineraries() {
        ItineraryTableFixture itineraryTable = new ItineraryTableFixture(postgres);
        itineraryTable.deleteAllItineraries();
        itineraryTable.insertVariedItineraries(50);
    }

    @Test
    void searchesAndPaginatesEvenThoughRedisIsDown() {
        // when
        ResponseEntity<Map> firstPage = http.getForEntity("/api/itineraries?limit=20", Map.class);
        String nextCursor = (String) firstPage.getBody().get("nextCursor");
        ResponseEntity<Map> secondPage = http.getForEntity("/api/itineraries?limit=20&cursor=" + nextCursor, Map.class);

        // then
        assertThat(firstPage.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(firstPage.getBody().get("count")).isEqualTo(20);
        assertThat(nextCursor).isNotBlank();
        assertThat(secondPage.getStatusCode()).isEqualTo(HttpStatus.OK);
        Set<Object> idsOfPageOne = idsIn(firstPage.getBody());
        Set<Object> idsOfPageTwo = idsIn(secondPage.getBody());
        idsOfPageTwo.retainAll(idsOfPageOne);
        assertThat(idsOfPageTwo).as("repeated ids between page 1 and page 2").isEmpty();
    }

    @Test
    void returnsNullAsNextCursorOnTheLastPage() {
        // when
        ResponseEntity<Map> onlyPage = http.getForEntity("/api/itineraries?limit=200", Map.class);

        // then
        assertThat(onlyPage.getBody().get("count")).isEqualTo(50);
        assertThat(onlyPage.getBody()).containsEntry("nextCursor", null);
    }

    @Test
    void answersBadRequestToAnInvalidCursor() {
        // when
        ResponseEntity<Map> response = http.getForEntity("/api/itineraries?cursor=i-am-not-a-cursor", Map.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("title", "Invalid cursor");
    }

    @Test
    void answersBadRequestToALimitAbove200() {
        // when
        ResponseEntity<Map> response = http.getForEntity("/api/itineraries?limit=500", Map.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((String) response.getBody().get("detail")).contains("limit");
    }

    @Test
    void answersBadRequestToAMaxPriceThatIsNotANumber() {
        // when
        ResponseEntity<Map> response = http.getForEntity("/api/itineraries?maxPrice=cheap", Map.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((String) response.getBody().get("detail")).contains("maxPrice");
    }

    @Test
    void answersBadRequestInsteadOfRunningOutOfMemoryForAMaxPriceWithAHugeExponent() {
        // when
        ResponseEntity<Map> response = http.getForEntity("/api/itineraries?maxPrice=1e999999999", Map.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((String) response.getBody().get("detail")).contains("maxPrice");
    }

    @Test
    void reportsNoKnownIngestionYetInsteadOfAnError() {
        // when
        ResponseEntity<Map> response = http.getForEntity("/api/providers/status", Map.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("lastIngestion", null);
    }

    @Test
    void staysReadyBecauseReadinessDependsOnPostgresButNotOnRedis() {
        // when
        ResponseEntity<Map> response = http.getForEntity("/actuator/health/readiness", Map.class);

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("status", "UP");
    }

    @Test
    void opensTheEventStreamWithoutProxyBufferingAndSendsAHeartbeatRightAway() {
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> checkTheEventStream());
    }

    private void checkTheEventStream() throws IOException, InterruptedException {
        // given
        HttpClient httpClient = HttpClient.newHttpClient();
        HttpRequest subscribeRequest = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/events"))
                .header("Accept", "text/event-stream")
                .build();

        // when
        HttpResponse<InputStream> response = httpClient.send(subscribeRequest, HttpResponse.BodyHandlers.ofInputStream());

        // then
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("text/event-stream");
        assertThat(response.headers().firstValue("X-Accel-Buffering")).contains("no");
        try (BufferedReader eventLines = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            assertThat(eventLines.readLine()).isEqualTo("event:heartbeat");
        }
    }

    @SuppressWarnings("unchecked")
    private static Set<Object> idsIn(Map<String, Object> pageBody) {
        Set<Object> ids = new HashSet<>();
        for (Map<String, Object> item : (List<Map<String, Object>>) pageBody.get("items")) {
            ids.add(item.get("id"));
        }
        return ids;
    }
}
