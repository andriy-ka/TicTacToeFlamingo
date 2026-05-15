package com.flamingo.session.repository;

import com.flamingo.session.domain.GameSession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SessionRepository extends JpaRepository<GameSession, String> {

    @EntityGraph(attributePaths = "moves")
    @Query("SELECT s FROM GameSession s WHERE s.id = :id")
    Optional<GameSession> findByIdWithMoves(@Param("id") String id);
}
