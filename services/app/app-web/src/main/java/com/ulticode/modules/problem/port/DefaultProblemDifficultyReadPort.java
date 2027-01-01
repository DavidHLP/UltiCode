package com.ulticode.modules.problem.port;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ulticode.common.dto.DifficultyCountDTO;
import com.ulticode.modules.problem.entity.Problem;
import com.ulticode.modules.problem.mapper.ProblemMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class DefaultProblemDifficultyReadPort implements ProblemDifficultyReadPort {

    private static final int BATCH_SIZE = 500;

    private final ProblemMapper problemMapper;

    @Override
    public List<DifficultyCountDTO> countByDifficultyForIds(List<Long> problemIds) {
        Map<String, Long> counts = new HashMap<>();
        boolean retried = false;
        for (int start = 0; start < problemIds.size(); start += BATCH_SIZE) {
            int end = Math.min(start + BATCH_SIZE, problemIds.size());
            var query = new LambdaQueryWrapper<Problem>()
                    .select(Problem::getDifficulty)
                    .in(Problem::getId, problemIds.subList(start, end));
            List<String> difficulties;
            try {
                difficulties = problemMapper.selectObjs(query);
            } catch (RecoverableDataAccessException e) {
                // Allow one reconnect per read, only when MyBatis can open a fresh session.
                if (retried || TransactionSynchronizationManager.isActualTransactionActive()
                        || TransactionSynchronizationManager.isSynchronizationActive()) {
                    throw e;
                }
                retried = true;
                difficulties = problemMapper.selectObjs(query);
            }
            for (String value : difficulties) {
                if (value == null || value.isBlank()) {
                    continue;
                }
                String normalized = value.trim().toLowerCase(Locale.ROOT);
                String difficulty = Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
                counts.merge(difficulty, 1L, Long::sum);
            }
        }
        return counts.entrySet().stream()
                .map(entry -> new DifficultyCountDTO(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    public List<DifficultyCountDTO> countByDifficulty() {
        return problemMapper.countByDifficulty();
    }
}
