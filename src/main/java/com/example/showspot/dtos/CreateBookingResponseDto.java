package com.example.showspot.dtos;

import com.example.showspot.models.Booking;
import com.example.showspot.models.ShowSeat;
import com.example.showspot.models.enums.BookingStatus;
import java.util.List;

public record CreateBookingResponseDto(Long bookingId, BookingStatus status, int amount, List<Long> showSeatIds) {
    public static CreateBookingResponseDto from(Booking booking) {
        return new CreateBookingResponseDto(booking.getId(), booking.getBookingStatus(), booking.getAmount(),
                booking.getShowSeats().stream().map(ShowSeat::getId).sorted().toList());
    }
}
