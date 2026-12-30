package com.example.showspot.service;

import com.example.showspot.models.*;
import com.example.showspot.repositories.ShowSeatTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PriceCalculatorService {
    private final ShowSeatTypeRepository rates;

    public Map<Long, Integer> prices(Show show) {
        return rates.findAllByShow(show).stream().collect(Collectors.toMap(
                rate -> rate.getSeatType().getId(), ShowSeatType::getPrice));
    }

    public int calculatePrice(List<ShowSeat> seats, Show show) {
        var prices = prices(show);
        int total = 0;
        for (var seat : seats) {
            Integer price = prices.get(seat.getSeat().getSeatType().getId());
            if (price == null || price < 0) {
                throw new IllegalStateException("Invalid pricing for show " + show.getId());
            }
            total = Math.addExact(total, price);
        }
        return total;
    }
}
