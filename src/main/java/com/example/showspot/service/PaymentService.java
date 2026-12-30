package com.example.showspot.service;

import com.example.showspot.dtos.CreateBookingResponseDto;
import com.example.showspot.models.Booking;
import com.example.showspot.models.enums.*;
import com.example.showspot.repositories.BookingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import static org.springframework.http.HttpStatus.*;

@Service
@Profile("razorpay")
@EnableScheduling
@Transactional
@RequiredArgsConstructor
public class PaymentService {
    private final BookingRepository bookings;
    private final RazorpayGateway gateway;
    private final org.springframework.context.ApplicationEventPublisher events;

    private Booking owned(Long id, Long userId) {
        return bookings.findForUpdate(id, userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Booking not found"));
    }

    private void requireHold(Booking booking) {
        if (booking.getBookingStatus() != BookingStatus.PENDING || !booking.getExpiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(CONFLICT, "No active hold");
        }
    }

    public RazorpayGateway.Order order(Long id, Long userId) {
        var booking = owned(id, userId);
        requireHold(booking);
        if (booking.getOrderId() == null) {
            var order = gateway.create(id, Math.multiplyExact(booking.getAmount(), 100));
            booking.setOrderId(order.orderId());
            booking.setCheckoutKey(order.keyId());
        }
        return storedOrder(booking);
    }

    private RazorpayGateway.Order storedOrder(Booking booking) {
        return new RazorpayGateway.Order(booking.getCheckoutKey(), booking.getOrderId(),
                Math.multiplyExact(booking.getAmount(), 100), "INR");
    }

    public CreateBookingResponseDto verify(Long id, Long userId, String paymentId, String signature) {
        var booking = owned(id, userId);
        if (paymentId.equals(booking.getPaymentId())) return CreateBookingResponseDto.from(booking);
        requireHold(booking);
        if (booking.getOrderId() == null) throw new ResponseStatusException(CONFLICT, "Create an order first");
        gateway.verify(storedOrder(booking), paymentId, signature);
        requireHold(booking);
        booking.setPaymentId(paymentId);
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        events.publishEvent(new InventoryCache.Changed(booking.getShowSeats().get(0).getShow().getId()));
        booking.getShowSeats().forEach(s -> s.setShowSeatStatus(ShowSeatStatus.BOOKED));
        return CreateBookingResponseDto.from(booking);
    }

    @Scheduled(fixedDelay = 30000)
    public void expireHolds() {
        for (var booking : bookings.findTop100ByBookingStatusAndExpiresAtBeforeOrderById(
                BookingStatus.PENDING, Instant.now())) {
            booking.getShowSeats().forEach(s -> s.setShowSeatStatus(ShowSeatStatus.AVAILABLE));
            booking.setBookingStatus(BookingStatus.CANCELLED);
            events.publishEvent(new InventoryCache.Changed(booking.getShowSeats().get(0).getShow().getId()));
        }
    }
}
