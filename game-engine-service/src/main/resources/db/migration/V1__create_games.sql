CREATE TABLE games (
    id             VARCHAR(36) PRIMARY KEY,
    board_state    VARCHAR(9)  NOT NULL,
    current_player VARCHAR(1),
    status         VARCHAR(20) NOT NULL,
    created_at     TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMP   NOT NULL DEFAULT NOW()
);
