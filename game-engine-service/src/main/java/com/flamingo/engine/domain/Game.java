package com.flamingo.engine.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "games")
@Getter @Setter @NoArgsConstructor
public class Game {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "board_state", length = 9, nullable = false)
    private String boardState;

    @Column(name = "current_player", columnDefinition = "varchar(1)")
    private Character currentPlayer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GameStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static Game newGame(String id) {
        Game g = new Game();
        g.id = id;
        g.boardState = "         ";   // 9 spaces — empty board
        g.currentPlayer = 'X';
        g.status = GameStatus.IN_PROGRESS;
        return g;
    }
}
