package com.hunterbryant.wnbastats.repository;

import com.hunterbryant.wnbastats.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerRepository extends JpaRepository<Player, Long> {
}
