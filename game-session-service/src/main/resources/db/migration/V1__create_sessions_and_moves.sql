CREATE TABLE sessions (
    id            VARCHAR(36) PRIMARY KEY,
    game_id       VARCHAR(36) NOT NULL,
    difficulty    VARCHAR(20) NOT NULL,
    move_delay_ms INTEGER     NOT NULL,
    status        VARCHAR(20) NOT NULL,
    created_at    TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE TABLE moves (
    id          BIGSERIAL    PRIMARY KEY,
    session_id  VARCHAR(36)  NOT NULL REFERENCES sessions(id),
    move_number INTEGER      NOT NULL,
    player      VARCHAR(1)   NOT NULL,
    row_pos     INTEGER      NOT NULL,
    col_pos     INTEGER      NOT NULL,
    board_state VARCHAR(9)   NOT NULL,
    game_status VARCHAR(20)  NOT NULL,
    played_at   TIMESTAMP    NOT NULL DEFAULT NOW()
);
