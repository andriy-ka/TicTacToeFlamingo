package com.flamingo.engine.repository;

import com.flamingo.engine.domain.Game;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRepository extends JpaRepository<Game, String> {
}
