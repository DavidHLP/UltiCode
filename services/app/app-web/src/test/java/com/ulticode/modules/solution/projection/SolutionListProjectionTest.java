package com.ulticode.modules.solution.projection;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ulticode.common.auth.CurrentUserProvider;
import com.ulticode.modules.achievement.port.AchievementBadgeReadPort;
import com.ulticode.modules.solution.dto.SolutionVO;
import com.ulticode.modules.solution.entity.Solution;
import com.ulticode.modules.solution.mapper.SolutionCommentMapper;
import com.ulticode.modules.solution.mapper.SolutionCommentMapper.CommentCount;
import com.ulticode.modules.solution.mapper.SolutionMapper;
import com.ulticode.modules.solution.port.ProblemTagReadPort;
import com.ulticode.modules.solution.port.SolutionUserReadPort;
import com.ulticode.modules.solution.port.SolutionVoteReadPort;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SolutionListProjectionTest {
    @Mock SolutionMapper solutions;
    @Mock SolutionCommentMapper comments;
    @Mock SolutionUserReadPort users;
    @Mock SolutionVoteReadPort votes;
    @Mock ProblemTagReadPort topics;
    @Mock AchievementBadgeReadPort badges;
    @Mock CurrentUserProvider viewer;
    @InjectMocks DefaultSolutionProjection projection;

    @Test
    void userListUsesStoredAuthorIdsAndKeepsAnonymousVotesAndSparseCounts() {
        var first = solution("b", "Alice");
        first.setTags("[\"dp\",\"array\"]");
        var second = solution("a", "alice");
        second.setProblemId(null);
        when(solutions.selectList(any())).thenReturn(List.of(first, second, solution("c", "Alice")));
        when(users.findById("Alice")).thenReturn(new SolutionUserReadPort.UserSummary("Alice", "A", "Name", null));
        when(badges.findBadgeNames("Alice", 3)).thenReturn(List.of("gold", "silver"));
        when(topics.findFirstTagLabels(List.of(1L))).thenReturn(Map.of(1L, "Math"));
        var ids = List.of("b", "a", "c");
        when(votes.countLikesByTargets(ids)).thenReturn(Map.of("B", 3L));
        when(comments.countBySolutionIds(ids)).thenReturn(List.of(new CommentCount("A", 2)));
        when(votes.countDislikesByTargets(ids)).thenReturn(Map.of("b", 5L));

        var rows = projection.findByUserId("ALICE", null);

        assertThat(rows).extracting(SolutionVO::getId).containsExactly("b", "a", "c");
        assertThat(rows).extracting(SolutionVO::getAuthorUsername).containsExactly("A", null, "A");
        assertThat(rows).extracting(SolutionVO::getFlair).containsExactly("gold", null, "gold");
        assertThat(rows).extracting(SolutionVO::getTopicName).containsExactly("Math", null, "Math");
        assertThat(rows).extracting(SolutionVO::getScore).containsExactly(-2L, 0L, 0L);
        assertThat(rows).extracting(SolutionVO::getComments).containsExactly(0L, 2L, 0L);
        assertThat(rows.get(0).getTags()).containsExactly("dp", "array");
        assertThat(rows.get(1).getBadges()).isNull();
        assertThat(rows).allMatch(row -> row.getUserVote() == null);
        verify(users).findById("Alice");
        verify(users).findById("alice");
        verify(badges).findBadgeNames("Alice", 3);
        verify(votes, never()).countLikes(any());
        verify(votes, never()).countDislikes(any());
        verify(comments, never()).countBySolutionId(any());
        verifyNoInteractions(viewer);
    }

    @Test
    void problemPageCombinesViewerVoteAndCountsWithoutPerRowQueries() {
        var ids = List.of("a", "b");
        var page = new Page<Solution>(1, 2, 7).setRecords(List.of(solution("a", "u"), solution("b", "u")));
        when(solutions.selectPage(any(), any())).thenReturn(page);
        when(comments.countBySolutionIds(ids)).thenReturn(List.of(new CommentCount("b", 3)));
        when(viewer.getCurrentUserId()).thenReturn("v");
        when(votes.viewerVotes("v", ids)).thenReturn(Map.of("b", -1));
        when(votes.countLikesByTargets(ids)).thenReturn(Map.of("a", 4L));

        var result = projection.findByProblemId(1L, 1, 2);

        assertThat(result.getTotal()).isEqualTo(7);
        assertThat(result.getItems()).extracting(row -> row.getCounts().getComments()).containsExactly(0L, 3L);
        assertThat(result.getItems().get(0).getScore()).isEqualTo(4);
        assertThat(result.getItems().get(0).getViewerVote()).isZero();
        assertThat(result.getItems().get(1).getViewerVote()).isEqualTo(-1);
        verify(comments, never()).countBySolutionId(any());
    }

    @Test
    void unpagedListBoundsQueriesAndCachesMissingAuthorsAcrossBatches() {
        var rows = IntStream.rangeClosed(0, 500).mapToObj(i -> solution("s" + i, "u")).toList();
        when(solutions.selectList(any())).thenReturn(rows);
        when(comments.countBySolutionIds(rows.subList(0, 500).stream().map(Solution::getId).toList()))
                .thenReturn(List.of());
        when(comments.countBySolutionIds(List.of("s500"))).thenReturn(List.of(new CommentCount("s500", 9)));

        var result = projection.findByUserId("u", null);

        assertThat(result).hasSize(501);
        assertThat(result.get(500).getComments()).isEqualTo(9);
        verify(users).findById("u");
        verify(badges).findBadgeNames("u", 3);
        verify(votes).countLikesByTargets(List.of("s500"));
        verify(votes).countDislikesByTargets(List.of("s500"));
    }

    @Test
    void commentQueryBindsIdsAndExcludesDeletedCommentsBeforeGrouping() {
        var config = new Configuration();
        config.addMapper(SolutionCommentMapper.class);
        var query = config.getMappedStatement(SolutionCommentMapper.class.getName() + ".countBySolutionIds")
                .getBoundSql(Map.of("ids", List.of("a", "b")));

        assertThat(query.getParameterMappings()).hasSize(2);
        assertThat(query.getSql()).contains("is_deleted = 0", "solution_id IN", "GROUP BY solution_id");
    }

    @Test
    void directoryFailurePropagates() {
        when(solutions.selectList(any())).thenReturn(List.of(solution("a", "u")));
        var failure = new IllegalStateException("offline");
        when(users.findById("u")).thenThrow(failure);
        assertThatThrownBy(() -> projection.findByUserId("u", 1L)).isSameAs(failure);
    }

    private static Solution solution(String id, String userId) {
        var row = new Solution();
        row.setId(id);
        row.setUserId(userId);
        row.setProblemId(1L);
        return row;
    }
}
