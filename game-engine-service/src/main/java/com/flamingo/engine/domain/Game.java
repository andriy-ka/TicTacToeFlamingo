package com.flamingo.engine.domain;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "games")
@Getter @Setter @NoArgsConstructor
public class Game {

    private static final int UUID_LENGTH = 36;
    private static final int BOARD_CELL_COUNT = 9;
    private static final String EMPTY_BOARD = "         ";
    private static final char STARTING_PLAYER = 'X';

    @Id
    @Column(length = UUID_LENGTH)
    private String id;

    @Column(name = "board_state", length = BOARD_CELL_COUNT, nullable = false)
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
        g.boardState = EMPTY_BOARD;
        g.currentPlayer = STARTING_PLAYER;
        g.status = GameStatus.IN_PROGRESS;
        return g;
    }
}
