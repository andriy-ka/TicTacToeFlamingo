package com.flamingo.session.ai;

import com.flamingo.session.domain.Difficulty;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MoveGeneratorFactory {

    private final EasyMoveGenerator easy;
    private final MediumMoveGenerator medium;
    private final HardMoveGenerator hard;

    public MoveGenerator get(Difficulty difficulty) {
        return switch (difficulty) {
            case EASY   -> easy;
            case MEDIUM -> medium;
            case HARD   -> hard;
        };
    }
}
