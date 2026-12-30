package com.example.showspot.controllers;

import com.example.showspot.dtos.CreateBookingResponseDto;
import com.example.showspot.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
@Profile("razorpay")
@RequestMapping("/api/bookings/{id}/payments")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService payments;

    @PostMapping("/order")
    public RazorpayGateway.Order order(@PathVariable Long id, Principal principal) {
        return payments.order(id, Long.valueOf(principal.getName()));
    }

    public record Receipt(@NotNull @Pattern(regexp = "pay_[a-zA-Z0-9]{1,64}") String paymentId,
                          @NotNull @Pattern(regexp = "[a-fA-F0-9]{64}") String signature) {}

    @PostMapping("/verify")
    public CreateBookingResponseDto verify(@PathVariable Long id, Principal principal,
                                           @Valid @RequestBody Receipt receipt) {
        return payments.verify(id, Long.valueOf(principal.getName()), receipt.paymentId(), receipt.signature());
    }
}
