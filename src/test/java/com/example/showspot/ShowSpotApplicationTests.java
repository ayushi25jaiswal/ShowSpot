package com.example.showspot;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("demo")
class ShowSpotApplicationTests {
    @Value("${local.server.port}")
    int port;
    private final HttpClient client = HttpClient.newHttpClient();

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/" + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json");
    }

    private CompletableFuture<HttpResponse<String>> book(String ids) {
        var json = """
                {"userId":1,"showId":1,"showSeatIds":[%s]}
                """.formatted(ids);
        return client.sendAsync(request("bookings").POST(HttpRequest.BodyPublishers.ofString(json)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void concurrentRequestsHaveOneWinner() {
        var first = book("1");
        var second = book("1");
        assertThat(List.of(first.join().statusCode(), second.join().statusCode()))
                .containsExactlyInAnyOrder(201, 409);
    }

    @Test
    void rejectsInvalidSelectionsWithoutReservingAnySeat() {
        for (String ids : List.of("", "2,2", "2,999", "null", "-1")) {
            assertThat(book(ids).join().statusCode()).as(ids).isEqualTo(400);
        }
        assertThat(book("2").join().statusCode()).isEqualTo(201);
    }

    @Test
    void conflictLeavesOtherSeatsAvailable() {
        assertThat(book("3").join().statusCode()).isEqualTo(201);
        assertThat(book("3,4").join().statusCode()).isEqualTo(409);
        assertThat(book("4").join().statusCode()).isEqualTo(201);
    }

    @Test
    void cancellationCannotReleaseARebookedSeat() throws Exception {
        var response = book("5").join();
        assertThat(response.statusCode()).isEqualTo(201);
        var id = new tools.jackson.databind.ObjectMapper().readTree(response.body()).get("bookingId").asLong();
        var cancel = request("bookings/" + id + "?userId=1").DELETE().build();
        assertThat(client.send(cancel, HttpResponse.BodyHandlers.ofString()).body()).contains("CANCELLED");
        assertThat(book("5").join().statusCode()).isEqualTo(201);
        assertThat(client.send(cancel, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(200);
        assertThat(book("5").join().statusCode()).isEqualTo(409);
    }

    @Test
    void exposesInventoryAndPricesPremiumSeats() throws Exception {
        var inventory = client.send(request("shows/1/seats").build(), HttpResponse.BodyHandlers.ofString());
        assertThat(inventory.body()).contains("A1", "B4");
        assertThat(book("6,7").join().body()).contains("\"amount\":600", "CONFIRMED").doesNotContain("password");
    }
}
