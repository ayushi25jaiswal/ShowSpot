package com.example.showspot.repositories;

import com.example.showspot.models.ShowSeat;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.util.List;

public interface ShowSeatRepository extends JpaRepository<ShowSeat, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ShowSeat s where s.show.id = :showId and s.id in :ids order by s.id")
    List<ShowSeat> lockSeats(Long showId, List<Long> ids);

    List<ShowSeat> findByShowIdOrderById(Long showId);
}
