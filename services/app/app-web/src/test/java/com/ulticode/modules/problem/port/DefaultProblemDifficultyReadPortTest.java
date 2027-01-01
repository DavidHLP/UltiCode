package com.ulticode.modules.problem.port;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ulticode.common.dto.DifficultyCountDTO;
import com.ulticode.common.testsupport.MyBatisPlusLambdaCacheSupport;
import com.ulticode.modules.problem.entity.Problem;
import com.ulticode.modules.problem.mapper.ProblemMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DefaultProblemDifficultyReadPortTest {

    private final ProblemMapper mapper = mock(ProblemMapper.class);
    private final ProblemDifficultyReadPort port = new DefaultProblemDifficultyReadPort(mapper);

    @BeforeAll
    static void registerProblem() {
        MyBatisPlusLambdaCacheSupport.register(Problem.class);
    }

    @Test
    void skipsEmptyIds() {
        assertThat(port.countByDifficultyForIds(List.of())).isEmpty();
        verifyNoInteractions(mapper);
    }

    @Test
    void readsOnlyDifficultyInBoundedBatchesAndMergesAcrossMissingRows() {
        var ids = LongStream.rangeClosed(1, 1001).boxed().toList();
        var requested = new ArrayList<Long>();
        when(mapper.selectObjs(any())).thenAnswer(call -> {
            LambdaQueryWrapper<Problem> query = call.getArgument(0);
            assertThat(query.getSqlSelect()).isEqualTo("difficulty");
            assertThat(query.getSqlSegment()).contains("id IN").doesNotContain("is_published");
            var batch = query.getParamNameValuePairs().values();
            assertThat(batch).hasSizeBetween(1, 500);
            batch.forEach(id -> requested.add((Long) id));
            return requested.size() == 500
                    ? Arrays.asList(" EasY ", "HARD", "Expert", null, "  ")
                    : List.of("easy");
        });

        assertThat(port.countByDifficultyForIds(ids)).containsExactlyInAnyOrder(
                new DifficultyCountDTO("Easy", 3L),
                new DifficultyCountDTO("Hard", 1L),
                new DifficultyCountDTO("Expert", 1L));
        assertThat(requested).containsExactlyInAnyOrderElementsOf(ids);
    }

    @Test
    void retriesOnlyTheDisconnectedBatchOnce() {
        var ids = LongStream.rangeClosed(1, 501).boxed().toList();
        when(mapper.<String>selectObjs(any())).thenReturn(List.of("Easy"))
                .thenThrow(new RecoverableDataAccessException("disconnected"))
                .thenReturn(List.of("Medium"));

        assertThat(port.countByDifficultyForIds(ids)).containsExactlyInAnyOrder(
                new DifficultyCountDTO("Easy", 1L), new DifficultyCountDTO("Medium", 1L));
        verify(mapper, times(3)).selectObjs(any());
    }

    @Test
    void aSecondDisconnectInTheSameReadExhaustsTheRetryBudget() {
        var ids = LongStream.rangeClosed(1, 501).boxed().toList();
        when(mapper.<String>selectObjs(any())).thenThrow(new RecoverableDataAccessException("first"))
                .thenReturn(List.of("Easy")).thenThrow(new RecoverableDataAccessException("second"));

        assertThatThrownBy(() -> port.countByDifficultyForIds(ids)).hasMessage("second");
        verify(mapper, times(3)).selectObjs(any());
    }

    @Test
    void doesNotRetryOnATransactionBoundSession() {
        when(mapper.selectObjs(any())).thenThrow(new RecoverableDataAccessException("disconnected"));
        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThatThrownBy(() -> port.countByDifficultyForIds(List.of(1L)))
                    .isInstanceOf(RecoverableDataAccessException.class);
            verify(mapper).selectObjs(any());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void disconnectedSecondBatchCannotReturnPartialCounts() {
        var ids = LongStream.rangeClosed(1, 501).boxed().toList();
        when(mapper.<String>selectObjs(any())).thenReturn(List.of("Easy"))
                .thenThrow(new RecoverableDataAccessException("disconnected"))
                .thenThrow(new RecoverableDataAccessException("still disconnected"))
                .thenReturn(List.of("Easy")).thenReturn(List.of("Medium"));

        assertThatThrownBy(() -> port.countByDifficultyForIds(ids))
                .isInstanceOf(RecoverableDataAccessException.class).hasMessage("still disconnected");
        assertThat(port.countByDifficultyForIds(ids)).containsExactlyInAnyOrder(
                new DifficultyCountDTO("Easy", 1L), new DifficultyCountDTO("Medium", 1L));
    }
}
