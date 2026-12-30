package com.example.showspot.service;

import com.example.showspot.dtos.*;
import com.example.showspot.models.*;
import com.example.showspot.models.enums.*;
import com.example.showspot.repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.HashSet;
import java.util.List;

import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookingService {
    private final UserRepository users;
    private final java.util.Optional<InventoryCache> cache;
    private final org.springframework.context.ApplicationEventPublisher events;
    private final BookingRepository bookings;
    private final ShowRepository shows;
    private final ShowSeatRepository seats;
    private final PriceCalculatorService pricing;
    private final java.util.Optional<RazorpayGateway> gateway;

    private Show show(Long id) {
        return shows.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Show not found"));
    }

    public record SeatView(Long id, String name, ShowSeatStatus status, Integer price) {}

    public List<SeatView> inventory(Long showId) {
        return cache.map(c -> c.read(showId, () -> loadInventory(showId))).orElseGet(() -> loadInventory(showId));
    }

    private List<SeatView> loadInventory(Long showId) {
        var prices = pricing.prices(show(showId));
        return seats.findByShowIdOrderById(showId).stream()
                .map(s -> new SeatView(s.getId(), s.getSeat().getName(), s.getShowSeatStatus(),
                        prices.get(s.getSeat().getSeatType().getId())))
                .toList();
    }

    @Transactional
    public CreateBookingResponseDto create(Long userId, CreateBookingRequestDto request) {
        var ids = request.showSeatIds();
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new ResponseStatusException(BAD_REQUEST, "Duplicate seat IDs");
        }
        var user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
        var show = show(request.showId());
        var selected = seats.lockSeats(show.getId(), ids);
        if (selected.size() != ids.size()) {
            throw new ResponseStatusException(BAD_REQUEST, "Each seat must belong to this show");
        }
        if (selected.stream().anyMatch(s -> s.getShowSeatStatus() != ShowSeatStatus.AVAILABLE)) {
            throw new ResponseStatusException(CONFLICT, "One or more seats are unavailable");
        }
        var booking = new Booking();
        booking.setAmount(pricing.calculatePrice(selected, show));
        booking.setBookedBy(user);
        booking.setShowSeats(selected);
        if (gateway.isPresent()) {
            booking.setBookingStatus(BookingStatus.PENDING);
            booking.setExpiresAt(java.time.Instant.now().plusSeconds(600));
            selected.forEach(s -> s.setShowSeatStatus(ShowSeatStatus.BLOCKED));
        } else {
            booking.setBookingStatus(BookingStatus.CONFIRMED);
            selected.forEach(s -> s.setShowSeatStatus(ShowSeatStatus.BOOKED));
        }
        events.publishEvent(new InventoryCache.Changed(show.getId()));
        return CreateBookingResponseDto.from(bookings.save(booking));
    }

    @Transactional
    public CreateBookingResponseDto cancel(Long id, Long userId) {
        var booking = bookings.findForUpdate(id, userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Booking not found"));
        // A repeated cancellation must never release a subsequent customer's seats.
        if (booking.getPaymentId() != null) {
            throw new ResponseStatusException(CONFLICT, "Paid bookings require a refund");
        }
        if (booking.getBookingStatus() != BookingStatus.CANCELLED) {
            booking.getShowSeats().forEach(s -> s.setShowSeatStatus(ShowSeatStatus.AVAILABLE));
            booking.setBookingStatus(BookingStatus.CANCELLED);
            events.publishEvent(new InventoryCache.Changed(booking.getShowSeats().get(0).getShow().getId()));
        }
        return CreateBookingResponseDto.from(booking);
    }
}
