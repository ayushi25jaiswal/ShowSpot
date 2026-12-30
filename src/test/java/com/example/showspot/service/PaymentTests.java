package com.example.showspot.service;

import com.example.showspot.ShowSpotApplication;
import com.example.showspot.dtos.CreateBookingRequestDto;
import com.example.showspot.models.User;
import com.example.showspot.models.enums.*;
import com.example.showspot.repositories.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(classes = ShowSpotApplication.class, properties = "spring.datasource.url=jdbc:h2:mem:payments;MODE=MySQL")
@ActiveProfiles({"demo", "razorpay"})
class PaymentTests {
    @MockitoBean RazorpayGateway gateway;
    @Autowired BookingService bookings;
    @Autowired PaymentService payments;
    @Autowired UserRepository users;
    @Autowired BookingRepository records;

    @Test
    void signatureBindsTheStoredOrderAndPayment() {
        var real = new RazorpayGateway("rzp_test_sample", "test-secret");
        String signature = "46febbfa914d949c13d7f2f9b9465b1af74476a1b249ee1631342ae4071d6473";
        assertThat(real.validSignature("order_1", "pay_2", signature)).isTrue();
        assertThat(real.validSignature("order_3", "pay_2", signature)).isFalse();
        assertThatThrownBy(() -> new RazorpayGateway("rzp_live_sample", "secret"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void retryDoesNotCreateAnotherOrderOrCharge() {
        var user = new User();
        user.setEmail("customer@example.org");
        var owner = users.save(user).getId();
        var hold = bookings.create(owner, new CreateBookingRequestDto(1L, List.of(1L)));
        assertThat(hold.status()).isEqualTo(BookingStatus.PENDING);
        var id = hold.bookingId();
        var order = new RazorpayGateway.Order("rzp_test_demo", "order_1", 18000, "INR");
        when(gateway.create(id, 18000)).thenReturn(order);
        assertThat(payments.order(id, owner)).isEqualTo(order);
        assertThat(payments.order(id, owner)).isEqualTo(order);
        verify(gateway).create(id, 18000);
        for (int i = 0; i < 2; i++) {
            assertThat(payments.verify(id, owner, "pay_2", "signature").status()).isEqualTo(BookingStatus.CONFIRMED);
        }
        verify(gateway).verify(order, "pay_2", "signature");
        assertThatThrownBy(() -> bookings.cancel(id, owner)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void expiredHoldReleasesInventory() {
        var user = new User();
        user.setEmail("expired@example.org");
        var owner = users.save(user).getId();
        var hold = bookings.create(owner, new CreateBookingRequestDto(1L, List.of(2L)));
        var booking = records.findById(hold.bookingId()).orElseThrow();
        booking.setExpiresAt(java.time.Instant.EPOCH);
        records.save(booking);
        payments.expireHolds();
        assertThat(bookings.inventory(1L).get(1).status()).isEqualTo(ShowSeatStatus.AVAILABLE);
    }
}
