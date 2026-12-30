package com.example.showspot;

import com.example.showspot.models.*;
import com.example.showspot.models.enums.ShowSeatStatus;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
@RequiredArgsConstructor
class DemoData implements CommandLineRunner {
    private final EntityManager db;

    @Override
    @Transactional
    public void run(String... args) {
        var user = new User();
        user.setName("Demo");
        db.persist(user);
        var movie = new Movie();
        movie.setName("City Lights");
        db.persist(movie);
        var show = new Show();
        show.setMovie(movie);
        db.persist(show);
        addRow(show, "A", "Standard", 180);
        addRow(show, "B", "Premium", 300);
    }

    private void addRow(Show show, String row, String category, int price) {
        var type = new SeatType();
        type.setSeatType(category);
        db.persist(type);
        var rate = new ShowSeatType();
        rate.setShow(show);
        rate.setSeatType(type);
        rate.setPrice(price);
        db.persist(rate);
        for (int i = 1; i <= 4; i++) {
            var seat = new Seat();
            seat.setName(row + i);
            seat.setSeatType(type);
            db.persist(seat);
            var inventory = new ShowSeat();
            inventory.setSeat(seat);
            inventory.setShow(show);
            inventory.setShowSeatStatus(ShowSeatStatus.AVAILABLE);
            db.persist(inventory);
        }
    }
}
