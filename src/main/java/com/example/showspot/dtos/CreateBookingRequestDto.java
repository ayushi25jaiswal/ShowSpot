package com.example.showspot.dtos;

import jakarta.validation.constraints.*;
import java.util.List;

public record CreateBookingRequestDto(
        @NotNull @Positive Long userId,
        @NotNull @Positive Long showId,
        @NotEmpty List<@NotNull @Positive Long> showSeatIds) {}
