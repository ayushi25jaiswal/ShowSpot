package com.example.showspot.controllers;

import com.example.showspot.dtos.*;
import com.example.showspot.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BookingController {
    private final BookingService service;

    @GetMapping("/shows/{showId}/seats")
    public List<BookingService.SeatView> inventory(@PathVariable Long showId) {
        return service.inventory(showId);
    }

    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateBookingResponseDto create(java.security.Principal principal, @Valid @RequestBody CreateBookingRequestDto request) {
        return service.create(Long.valueOf(principal.getName()), request);
    }

    @DeleteMapping("/bookings/{id}")
    public CreateBookingResponseDto cancel(@PathVariable Long id, java.security.Principal principal) {
        return service.cancel(id, Long.valueOf(principal.getName()));
    }
}
