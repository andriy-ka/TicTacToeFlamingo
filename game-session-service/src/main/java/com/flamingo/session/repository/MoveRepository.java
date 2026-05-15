package com.flamingo.session.repository;

import com.flamingo.session.domain.Move;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MoveRepository extends JpaRepository<Move, Long> {
}
