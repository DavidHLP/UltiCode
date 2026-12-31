package com.ulticode.modules.problem.port;

import com.ulticode.modules.contest.port.ContestProblemFactsPort;
import com.ulticode.modules.problem.entity.Problem;
import com.ulticode.modules.problem.entity.ProblemLanguage;
import com.ulticode.modules.problem.mapper.ProblemLanguageMapper;
import com.ulticode.modules.problem.mapper.ProblemMapper;
import com.ulticode.app.api.service.ProblemFactsPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Production adapter for {@link ProblemFactsPort}. Owns every
 * {@link ProblemMapper} / {@link ProblemLanguageMapper} read the submission
 * module needs, so the four submission paths stop reaching across the module
 * seam for Problem facts.
 *
 * <p><b>Non-throwing contract</b>: missing rows and data-access exceptions
 * are absorbed as {@code null} so callers keep their safe-degrade defaults,
 * matching the inline mapper reads this adapter replaces.
 *
 * @author ulticode
 */
@Slf4j
@Component
@org.springframework.context.annotation.Primary
@RequiredArgsConstructor
public class ProblemFactsAdapter implements ProblemFactsPort, ContestProblemFactsPort {

    private final ProblemMapper problemMapper;
    private final ProblemLanguageMapper problemLanguageMapper;

    @Override
    public ProblemDisplayFacts findDisplayFacts(Long problemId) {
        if (problemId == null) {
            return null;
        }
        try {
            Problem problem = problemMapper.selectById(problemId);
            if (problem == null) {
                return null;
            }
            return new ProblemDisplayFacts(problem.getId(), problem.getTitle(), problem.getSlug());
        } catch (RuntimeException e) {
            log.debug("Failed to read problem {} display facts: {}", problemId, e.getMessage());
            return null;
        }
    }

    @Override
    public Map<Long, ProblemDisplayFacts> findDisplayFactsBatch(Collection<Long> problemIds) {
        return findFactsBatch(problemIds, problemMapper::selectByIds,
                problem -> new ProblemDisplayFacts(problem.getId(), problem.getTitle(), problem.getSlug()));
    }

    @Override
    public Map<Long, ContestProblemFacts> findContestProblemFactsBatch(Collection<Long> problemIds) {
        return findFactsBatch(problemIds, this::loadContestProblems, ProblemFactsAdapter::contestFacts);
    }

    private List<Problem> loadContestProblems(List<Long> ids) {
        try {
            return problemMapper.selectByIds(ids);
        } catch (RecoverableDataAccessException e) {
            // A transaction-bound session could reuse the broken connection.
            if (TransactionSynchronizationManager.isActualTransactionActive()
                    || TransactionSynchronizationManager.isSynchronizationActive()) {
                throw e;
            }
            return problemMapper.selectByIds(ids);
        }
    }

    private <T> Map<Long, T> findFactsBatch(Collection<Long> problemIds,
                                           Function<List<Long>, List<Problem>> load,
                                           Function<Problem, T> toFacts) {
        Map<Long, T> result = new LinkedHashMap<>();
        if (problemIds == null || problemIds.isEmpty()) {
            return result;
        }
        List<Long> ids = problemIds.stream().distinct().filter(java.util.Objects::nonNull).toList();
        if (ids.isEmpty()) {
            return result;
        }
        try {
            List<Problem> problems = load.apply(ids);
            for (Problem problem : problems) {
                if (problem != null) {
                    result.put(problem.getId(), toFacts.apply(problem));
                }
            }
        } catch (RuntimeException e) {
            log.debug("Failed to read batch problem facts: {}", e.getMessage());
        }
        return result;
    }

    @Override
    public ProblemLimits findLimits(Long problemId) {
        if (problemId == null) {
            return null;
        }
        try {
            Problem problem = problemMapper.selectById(problemId);
            if (problem == null) {
                return null;
            }
            return new ProblemLimits(problem.getTimeLimit(), problem.getMemoryLimit());
        } catch (RuntimeException e) {
            log.debug("Failed to read problem {} resource limits: {}", problemId, e.getMessage());
            return null;
        }
    }

    @Override
    public String findStarterCode(Long problemId, String language) {
        if (problemId == null || language == null) {
            return null;
        }
        try {
            List<ProblemLanguage> langs = problemLanguageMapper.findByProblemId(problemId);
            if (langs == null) {
                return null;
            }
            return langs.stream()
                    .filter(l -> l.getValue() != null && l.getValue().equalsIgnoreCase(language))
                    .map(ProblemLanguage::getStarterCode)
                    .findFirst()
                    .orElse(null);
        } catch (RuntimeException e) {
            log.debug("Failed to read starter code for problem {} lang {}: {}",
                    problemId, language, e.getMessage());
            return null;
        }
    }

    @Override
    public ContestProblemFacts findContestProblemFacts(Long problemId) {
        if (problemId == null) {
            return null;
        }
        try {
            Problem problem = problemMapper.selectById(problemId);
            return problem == null ? null : contestFacts(problem);
        } catch (RuntimeException e) {
            log.debug("Failed to read problem {} contest facts: {}", problemId, e.getMessage());
            return null;
        }
    }

    private static ContestProblemFacts contestFacts(Problem problem) {
        return new ContestProblemFacts(problem.getId(), problem.getTitle(), problem.getSlug(),
                problem.getDifficulty(), problem.getAcceptanceRate());
    }
}
