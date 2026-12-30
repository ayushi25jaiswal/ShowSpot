package com.example.showspot.models;

import com.example.showspot.models.enums.BookingStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.util.List;

@Getter
@Setter
@Entity
public class Booking extends BaseModel {
    @ManyToOne(optional = false)
    private User bookedBy;
    @ManyToMany
    private List<ShowSeat> showSeats;
    @Enumerated(EnumType.STRING)
    private BookingStatus bookingStatus;
    private int amount;
    private java.time.Instant expiresAt;
    @Column(unique = true)
    private String orderId;
    private String checkoutKey;
    @Column(unique = true)
    private String paymentId;
}
