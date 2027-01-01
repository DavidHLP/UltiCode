package com.ulticode.modules.problem.port;

import com.ulticode.common.dto.DifficultyCountDTO;

import java.util.List;

/** Read-side port for App-owned problem difficulty counts. */
public interface ProblemDifficultyReadPort {

    /** Count distinct accepted IDs, including unpublished problems but excluding deleted ones. */
    List<DifficultyCountDTO> countByDifficultyForIds(List<Long> problemIds);

    /**
     * Count published, non-deleted Problems by difficulty.
     *
     * @return difficulty/count rows, never null
     */
    List<DifficultyCountDTO> countByDifficulty();
}
