package com.ulticode.modules.contest.projection;

import com.ulticode.common.exception.BusinessException;
import com.ulticode.modules.contest.controller.ContestCatalogController;
import com.ulticode.modules.contest.dto.ContestProblemVO;
import com.ulticode.modules.contest.entity.Contest;
import com.ulticode.modules.contest.entity.ContestProblem;
import com.ulticode.modules.contest.mapper.ContestMapper;
import com.ulticode.modules.contest.mapper.ContestProblemMapper;
import com.ulticode.modules.problem.entity.Problem;
import com.ulticode.modules.problem.mapper.ProblemMapper;
import com.ulticode.modules.problem.port.ProblemFactsAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class DefaultContestProjectionProblemsTest {

    private final ContestMapper contests = mock(ContestMapper.class);
    private final ContestProblemMapper entries = mock(ContestProblemMapper.class);
    private final ProblemMapper problems = mock(ProblemMapper.class);
    private final ProblemFactsAdapter facts = new ProblemFactsAdapter(problems, null);
    private final Contest contest = new Contest();
    private final ContestCatalogController catalog = new ContestCatalogController(
            new DefaultContestProjection(contests, entries, null, null, null, null,
                    facts, null, null, null), null);

    @BeforeEach
    void resolveSlug() {
        contest.setId("c");
        contest.setIsVisible(true);
        when(contests.findBySlug("slug")).thenReturn(contest);
        when(contests.selectById("c")).thenReturn(contest);
    }

    @Test
    void loadsOneBatchForOneHundredProblems() {
        var ids = LongStream.rangeClosed(1, 100).boxed().toList();
        when(entries.findByContestId("c")).thenReturn(ids.stream().map(id -> entry("cp" + id, id)).toList());

        assertThat(catalog.getContestProblems("slug").getData())
                .extracting(ContestProblemVO::getProblemId).containsExactlyElementsOf(ids);

        verify(problems).selectByIds(ids);
        verifyNoMoreInteractions(problems);
    }

    @Test
    void keepsContestOrderDuplicatesMissingRowsAndNullableFields() {
        when(entries.findByContestId("c")).thenReturn(List.of(
                entry("a", 7L), entry("b", 8L), entry("c", null), entry("d", 7L), entry("e", 9L)));
        Problem seven = new Problem();
        seven.setId(7L);
        seven.setTitle("Seven");
        seven.setSlug("seven");
        seven.setDifficulty("Hard");
        seven.setAcceptanceRate(BigDecimal.ZERO);
        Problem nine = new Problem();
        nine.setId(9L);
        nine.setTitle("Nine");
        when(problems.selectByIds(List.of(7L, 8L, 9L))).thenReturn(List.of(nine, seven));

        var rows = catalog.getContestProblems("slug").getData();

        assertThat(rows).extracting(ContestProblemVO::getId).containsExactly("a", "b", "c", "d", "e");
        assertThat(rows).extracting(ContestProblemVO::getTitle).containsExactly("Seven", null, null, "Seven", "Nine");
        assertThat(rows.get(3).getSlug()).isEqualTo("seven");
        assertThat(rows.get(3).getDifficulty()).isEqualTo("Hard");
        assertThat(rows.get(3).getAcceptanceRate()).isEqualTo(BigDecimal.ZERO);
        assertThat(rows.get(4).getAcceptanceRate()).isNull();
    }

    @Test
    void skipsEmptyAndNullOnlyBatches() {
        when(entries.findByContestId("c")).thenReturn(List.of()).thenReturn(List.of(entry("a", null)));

        assertThat(catalog.getContestProblems("slug").getData()).isEmpty();
        assertThat(catalog.getContestProblems("slug").getData()).hasSize(1);
        verifyNoInteractions(problems);
    }

    @Test
    void restoresNavigationAfterOneRecoverableDisconnect() {
        when(entries.findByContestId("c")).thenReturn(List.of(entry("a", 7L), entry("b", 7L)));
        Problem seven = new Problem();
        seven.setId(7L);
        seven.setSlug("seven");
        when(problems.selectByIds(List.of(7L)))
                .thenThrow(new RecoverableDataAccessException("connection lost"))
                .thenReturn(List.of(seven));

        assertThat(catalog.getContestProblems("slug").getData())
                .extracting(ContestProblemVO::getSlug).containsExactly("seven", "seven");
        verify(problems, times(2)).selectByIds(List.of(7L));
        verifyNoMoreInteractions(problems);
    }

    @Test
    void persistentDisconnectKeepsOrderedEntriesAfterOneBatchRetry() {
        when(entries.findByContestId("c")).thenReturn(List.of(entry("a", 8L), entry("b", 7L)));
        when(problems.selectByIds(List.of(8L, 7L))).thenThrow(new RecoverableDataAccessException("connection lost"));

        var rows = catalog.getContestProblems("slug").getData();

        assertThat(rows).extracting(ContestProblemVO::getId).containsExactly("a", "b");
        assertThat(rows).extracting(ContestProblemVO::getSlug).containsExactly(null, null);
        verify(problems, times(2)).selectByIds(List.of(8L, 7L));
        verifyNoMoreInteractions(problems);
    }

    @Test
    void neverRetriesWithAnActiveTransactionOrSynchronization() {
        when(problems.selectByIds(List.of(7L))).thenThrow(new RecoverableDataAccessException("connection lost"));
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertThat(facts.findContestProblemFactsBatch(List.of(7L))).isEmpty();
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
        verify(problems).selectByIds(List.of(7L));

        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThat(facts.findContestProblemFactsBatch(List.of(7L))).isEmpty();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        verify(problems, times(2)).selectByIds(List.of(7L));
        verifyNoMoreInteractions(problems);
    }

    @Test
    void sharedDisplayReadsStillDegradeImmediately() {
        when(problems.selectByIds(List.of(7L))).thenThrow(new RecoverableDataAccessException("connection lost"));

        assertThat(facts.findDisplayFactsBatch(List.of(7L))).isEmpty();
        verify(problems).selectByIds(List.of(7L));
        verifyNoMoreInteractions(problems);
    }

    @Test
    void degradesWithoutPerRowRetriesAndRecoversOnNextRequest() {
        when(entries.findByContestId("c")).thenReturn(List.of(entry("a", 7L), entry("b", 8L)));
        Problem seven = new Problem();
        seven.setId(7L);
        seven.setTitle("Seven");
        when(problems.selectByIds(List.of(7L, 8L)))
                .thenThrow(new DataAccessResourceFailureException("disconnected"))
                .thenReturn(List.of(seven));

        assertThat(catalog.getContestProblems("slug").getData())
                .extracting(ContestProblemVO::getTitle).containsExactly(null, null);
        assertThat(catalog.getContestProblems("slug").getData())
                .extracting(ContestProblemVO::getTitle).containsExactly("Seven", null);
        verify(problems, times(2)).selectByIds(List.of(7L, 8L));
        verifyNoMoreInteractions(problems);
    }

    @Test
    void deletedContestDoesNotReadProblemData() {
        contest.setIsDeleted(true);

        assertThatThrownBy(() -> catalog.getContestProblems("slug")).isInstanceOf(BusinessException.class);
        verifyNoInteractions(entries, problems);
    }

    private static ContestProblem entry(String id, Long problemId) {
        ContestProblem entry = new ContestProblem();
        entry.setId(id);
        entry.setProblemId(problemId);
        return entry;
    }
}
