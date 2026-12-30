package com.example.showspot.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Duration;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@Component
@Profile("razorpay")
public class RazorpayGateway {
    private final String key;
    private final String secret;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public RazorpayGateway(@Value("${RAZORPAY_KEY_ID}") String key,
                           @Value("${RAZORPAY_KEY_SECRET}") String secret) {
        if (!key.startsWith("rzp_test_") || secret.isBlank()) {
            throw new IllegalArgumentException("Razorpay test credentials required");
        }
        this.key = key;
        this.secret = secret;
    }

    public record Order(String keyId, String orderId, int amount, String currency) {}

    public Order create(Long bookingId, int paise) {
        var body = Map.of("amount", paise, "currency", "INR", "receipt", "booking-" + bookingId);
        var result = send(request("orders").POST(HttpRequest.BodyPublishers.ofString(
                mapper.writeValueAsString(body))).build());
        String id = result.path("id").asString("");
        if (!id.matches("order_[A-Za-z0-9]+") || result.path("amount").asInt(-1) != paise
                || !"INR".equals(result.path("currency").asString(""))) {
            throw new ResponseStatusException(BAD_GATEWAY, "Invalid Razorpay order");
        }
        return new Order(key, id, paise, "INR");
    }

    public void verify(Order order, String paymentId, String signature) {
        if (!validSignature(order.orderId(), paymentId, signature)) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid signature");
        }
        var payment = send(request("payments/" + paymentId).GET().build());
        if (!paymentId.equals(payment.path("id").asString(""))
                || !order.orderId().equals(payment.path("order_id").asString(""))
                || !"captured".equals(payment.path("status").asString(""))
                || !"INR".equals(payment.path("currency").asString(""))
                || order.amount() != payment.path("amount").asInt(-1)) {
            throw new ResponseStatusException(CONFLICT, "Matching captured payment required");
        }
    }

    boolean validSignature(String orderId, String paymentId, String signature) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(expected, HexFormat.of().parseHex(signature));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private HttpRequest.Builder request(String path) {
        String basic = Base64.getEncoder().encodeToString((key + ":" + secret).getBytes(StandardCharsets.UTF_8));
        return HttpRequest.newBuilder(URI.create("https://api.razorpay.com/v1/" + path))
                .timeout(Duration.ofSeconds(6)).header("Authorization", "Basic " + basic)
                .header("Content-Type", "application/json");
    }

    private tools.jackson.databind.JsonNode send(HttpRequest request) {
        try {
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) return mapper.readTree(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (java.io.IOException | tools.jackson.core.JacksonException e) {
            throw new ResponseStatusException(BAD_GATEWAY, "Razorpay unavailable", e);
        }
        throw new ResponseStatusException(BAD_GATEWAY, "Razorpay request failed");
    }
}
