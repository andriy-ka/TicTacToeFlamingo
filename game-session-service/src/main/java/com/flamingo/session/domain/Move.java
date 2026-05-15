package com.flamingo.session.domain;

import java.time.Instant;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "moves")
@NoArgsConstructor
public class Move {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    private GameSession session;

    @Column(name = "move_number", nullable = false)
    private int moveNumber;

    @Column(nullable = false, columnDefinition = "varchar(1)")
    private char player;

    @Column(name = "row_pos", nullable = false)
    private int row;

    @Column(name = "col_pos", nullable = false)
    private int col;

    @Column(name = "board_state", length = 9, nullable = false)
    private String boardState;

    @Enumerated(EnumType.STRING)
    @Column(name = "game_status", nullable = false)
    private GameStatus gameStatus;

    @Column(name = "played_at", nullable = false)
    private Instant playedAt;
}
