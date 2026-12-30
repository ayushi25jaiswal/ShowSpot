package com.example.showspot.models;

import com.example.showspot.models.enums.PaymentMode;
import com.example.showspot.models.enums.PaymentStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
public class Payment extends BaseModel{
    private int amount;
    @Enumerated(jakarta.persistence.EnumType.STRING)
    private PaymentMode paymentMode;

    @Enumerated(jakarta.persistence.EnumType.STRING)
    private PaymentStatus paymentStatus;
    private String referenceId;
}
