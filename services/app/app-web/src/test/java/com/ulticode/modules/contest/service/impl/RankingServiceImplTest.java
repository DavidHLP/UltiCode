package com.ulticode.modules.contest.service.impl;
import com.ulticode.common.error.BaseErrorCode;

import com.ulticode.common.exception.BusinessException;
import com.ulticode.app.error.ContestErrorCode;
import com.ulticode.common.response.PageResult;
import com.ulticode.modules.contest.dto.ContestRankingVO;
import com.ulticode.modules.contest.dto.LiveRankingEntryVO;
import com.ulticode.modules.contest.entity.Contest;
import com.ulticode.modules.contest.mapper.ContestMapper;
import com.ulticode.modules.contest.mapper.ContestParticipantMapper;
import com.ulticode.modules.contest.scoring.ScoreStrategy;
import com.ulticode.modules.contest.scoring.ScoringStrategyResolver;
import com.ulticode.app.api.service.SubmissionUserReadPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RankingServiceImpl")
class RankingServiceImplTest {

    @Mock
    private ContestParticipantMapper participantMapper;
    @Mock
    private ContestMapper contestMapper;
    @Mock
    private SubmissionUserReadPort submissionUserReadPort;

    private RankingServiceImpl rankingService;

    @BeforeEach
    void setUp() {
        rankingService = new RankingServiceImpl(
                participantMapper, contestMapper, new ScoringStrategyResolver(List.of(new ScoreStrategy())),
                submissionUserReadPort);
    }

    private ContestParticipantMapper.ContestParticipantWithUser createParticipant(String userId, int rank, Integer score) {
        return createParticipant(userId, rank, score, "user-" + userId);
    }

    private ContestParticipantMapper.ContestParticipantWithUser createParticipant(
            String userId, int rank, Integer score, String username) {
        return new ContestParticipantMapper.ContestParticipantWithUser(
                "p-" + userId,
                "c1",
                userId,
                "FINISHED",
                rank,
                score,
                0,
                0,
                1,
                java.time.LocalDateTime.of(2024, 1, 1, 0, 0, 0),
                java.time.LocalDateTime.of(2024, 1, 1, 0, 0, 0),
                null,
                username,
                "User " + userId,
                "https://avatar.example.com/" + userId + ".png",
                30,
                2
        );
    }

    @Test
    @DisplayName("public ranking hides soft-deleted contests")
    void getPublicContestRanking_deletedContest_throwsNotFound() {
        Contest deleted = new Contest();
        deleted.setId("contest-123");
        deleted.setIsVisible(true);
        deleted.setIsDeleted(true);
        when(contestMapper.selectById("contest-123")).thenReturn(deleted);

        assertThatThrownBy(() -> rankingService
                .getPublicContestRanking("contest-123", 1, 20))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ContestErrorCode.CONTEST_NOT_FOUND);

        verify(participantMapper, never()).countRankedParticipantsByContestId("contest-123");
    }

    @Nested
    class LiveRankingTests {
        @Test
        void publicRankingChecksVisibilityBeforeLoadingParticipants() {
            Contest hidden = new Contest();
            hidden.setIsVisible(false);
            when(contestMapper.selectById("c1")).thenReturn(hidden);

            assertThatThrownBy(() -> rankingService.readPublicLiveRanking("c1", 1))
                    .isInstanceOf(BusinessException.class)
                    .hasFieldOrPropertyWithValue("errorCode", ContestErrorCode.CONTEST_NOT_FOUND);
            verifyNoInteractions(participantMapper, submissionUserReadPort);
        }

        @Test
        void publicRankingEnrichesOnlyDistinctUsersAfterSortingAndKeepsFallbacks() {
            Contest contest = new Contest();
            contest.setIsVisible(true);
            when(contestMapper.selectById("c1")).thenReturn(contest);
            when(participantMapper.selectParticipantsWithUserByContestId("c1")).thenReturn(List.of(
                    createParticipant("z", 1, 80), createParticipant("b", 2, 80),
                    createParticipant("a", 3, 90), createParticipant("a", 4, 100),
                    createParticipant("unscored", 5, null)));
            when(submissionUserReadPort.findAllById(any())).thenReturn(Map.of(
                    "a", new SubmissionUserReadPort.UserSummary("a", "alice", "Alice", "avatar")));

            var items = rankingService.readPublicLiveRanking("c1", 3);

            assertThat(items).extracting(LiveRankingEntryVO::getUsername)
                    .containsExactly("alice", "alice", "user-b");
            assertThat(items).extracting(LiveRankingEntryVO::getScore).containsExactly(100L, 90L, 80L);
            assertThat(items.get(2).getName()).isEqualTo("User b");
            verify(submissionUserReadPort).findAllById(List.of("a", "b"));
        }

        @Test
        void websocketRankingCapsBothRowsAndLookupAtTwoHundred() {
            when(participantMapper.selectParticipantsWithUserByContestId("c1")).thenReturn(
                    IntStream.rangeClosed(1, 10_000).mapToObj(i -> createParticipant("u" + i, i, i)).toList());

            var items = rankingService.readLiveRanking("c1", 201);

            assertThat(items).hasSize(200);
            assertThat(items.get(0).getUserId()).isEqualTo("u10000");
            assertThat(items.get(199).getUserId()).isEqualTo("u9801");
            verify(submissionUserReadPort).findAllById(items.stream().map(LiveRankingEntryVO::getUserId).toList());
        }

        @Test
        void adminLastPageKeepsGlobalRanksAndTotalBeyondLiveCap() {
            when(participantMapper.selectParticipantsWithUserByContestId("c1")).thenReturn(
                    IntStream.rangeClosed(1, 252).mapToObj(i -> createParticipant("u" + i, i, i)).toList());

            var result = rankingService.readLiveRankingPage("c1", 6, 50);

            assertThat(result.getTotal()).isEqualTo(252);
            assertThat(result.getPage()).isEqualTo(6);
            assertThat(result.getPageSize()).isEqualTo(50);
            assertThat(result.getItems()).extracting(LiveRankingEntryVO::getRank).containsExactly(251, 252);
            assertThat(result.getItems()).extracting(LiveRankingEntryVO::getUserId).containsExactly("u2", "u1");
            verify(submissionUserReadPort).findAllById(List.of("u2", "u1"));
        }

        @Test
        void skipsLookupForOutOfRangePageAndRowsWithoutUsableIds() {
            when(participantMapper.selectParticipantsWithUserByContestId("c1")).thenReturn(List.of(
                    createParticipant(null, 1, 90), createParticipant(" ", 2, 80), createParticipant("off", 3, 70)));

            var page = rankingService.readLiveRankingPage("c1", Integer.MAX_VALUE, 50);
            assertThat(page.getTotal()).isEqualTo(3);
            assertThat(page.getItems()).isEmpty();
            assertThat(rankingService.readLiveRanking("c1", 2)).hasSize(2);
            verifyNoInteractions(submissionUserReadPort);
        }

        @Test
        void failedLookupPropagatesAndNextReadRetriesTheSamePage() {
            when(participantMapper.selectParticipantsWithUserByContestId("c1")).thenReturn(List.of(
                    createParticipant("a", 1, 90), createParticipant("b", 2, 80)));
            var unavailable = new BusinessException(BaseErrorCode.UNKNOWN_ERROR);
            when(submissionUserReadPort.findAllById(any())).thenThrow(unavailable).thenReturn(Map.of(
                    "b", new SubmissionUserReadPort.UserSummary("b", "bob", "Bob", null)));

            assertThatThrownBy(() -> rankingService.readLiveRankingPage("c1", 2, 1)).isSameAs(unavailable);
            assertThat(rankingService.readLiveRankingPage("c1", 2, 1).getItems())
                    .extracting(LiveRankingEntryVO::getUsername).containsExactly("bob");
            verify(submissionUserReadPort, times(2)).findAllById(List.of("b"));
        }
    }

    @Nested
    @DisplayName("getContestRanking")
    class GetContestRankingTests {

        @Test
        @DisplayName("should return paginated results with user data")
        void getContestRanking_success() {
            String contestId = "contest-123";
            ContestParticipantMapper.ContestParticipantWithUser p1 = createParticipant("u1", 1, 500);
            ContestParticipantMapper.ContestParticipantWithUser p2 = createParticipant("u2", 2, 400);

            when(participantMapper.countRankedParticipantsByContestId(contestId)).thenReturn(10L);
            when(participantMapper.selectParticipantsWithUserByContestIdPaginated(contestId, 20, 0))
                    .thenReturn(List.of(p1, p2));

            PageResult<ContestRankingVO> result = rankingService.getContestRanking(contestId, 1, 20);

            assertThat(result).isNotNull();
            assertThat(result.getTotal()).isEqualTo(10);
            assertThat(result.getPage()).isEqualTo(1);
            assertThat(result.getPageSize()).isEqualTo(20);
            assertThat(result.getItems()).hasSize(2);

            ContestRankingVO first = result.getItems().get(0);
            assertThat(first.getRank()).isEqualTo(1);
            assertThat(first.getUserId()).isEqualTo("u1");
            assertThat(first.getScore()).isEqualTo(500L);
            assertThat(first.getUsername()).isEqualTo("user-u1");
            assertThat(first.getName()).isEqualTo("User u1");
            assertThat(first.getAvatar()).isEqualTo("https://avatar.example.com/u1.png");
            assertThat(first.getProblemsSolved()).isEqualTo(2);

            ContestRankingVO second = result.getItems().get(1);
            assertThat(second.getRank()).isEqualTo(2);
            assertThat(second.getUserId()).isEqualTo("u2");
            assertThat(second.getScore()).isEqualTo(400L);

            verify(participantMapper).countRankedParticipantsByContestId(contestId);
            verify(participantMapper).selectParticipantsWithUserByContestIdPaginated(contestId, 20, 0);
        }

        @Test
        @DisplayName("should use correct offset for page 2")
        void getContestRanking_page2_correctOffset() {
            String contestId = "contest-123";
            ContestParticipantMapper.ContestParticipantWithUser p3 = createParticipant("u3", 3, 300);

            when(participantMapper.countRankedParticipantsByContestId(contestId)).thenReturn(10L);
            when(participantMapper.selectParticipantsWithUserByContestIdPaginated(contestId, 20, 20))
                    .thenReturn(List.of(p3));

            PageResult<ContestRankingVO> result = rankingService.getContestRanking(contestId, 2, 20);

            assertThat(result.getPage()).isEqualTo(2);
            assertThat(result.getItems()).hasSize(1);
            assertThat(result.getItems().get(0).getRank()).isEqualTo(3);

            verify(participantMapper).selectParticipantsWithUserByContestIdPaginated(contestId, 20, 20);
        }

        @Test
        @DisplayName("should default to page 1 and limit 50 when params are null")
        void getContestRanking_nullParams_usesDefaults() {
            String contestId = "contest-123";

            when(participantMapper.countRankedParticipantsByContestId(contestId)).thenReturn(0L);
            when(participantMapper.selectParticipantsWithUserByContestIdPaginated(contestId, 50, 0))
                    .thenReturn(List.of());

            PageResult<ContestRankingVO> result = rankingService.getContestRanking(contestId, null, null);

            assertThat(result.getPage()).isEqualTo(1);
            assertThat(result.getPageSize()).isEqualTo(50);
            assertThat(result.getItems()).isEmpty();

            verify(participantMapper).selectParticipantsWithUserByContestIdPaginated(contestId, 50, 0);
        }

        @Test
        @DisplayName("resolves ranking display data through the App user read seam")
        void resolvesRankingDisplayDataThroughUserReadPort() {
            String contestId = "contest-123";
            ContestParticipantMapper.ContestParticipantWithUser participant =
                    createParticipant("u1", 1, 500);
            when(participantMapper.countRankedParticipantsByContestId(contestId)).thenReturn(1L);
            when(participantMapper.selectParticipantsWithUserByContestIdPaginated(contestId, 20, 0))
                    .thenReturn(List.of(participant));
            when(submissionUserReadPort.findAllById(any())).thenReturn(Map.of(
                    "u1", new SubmissionUserReadPort.UserSummary("u1", "auth-user", "App User", "app-avatar")));

            PageResult<ContestRankingVO> result = rankingService.getContestRanking(contestId, 1, 20);

            assertThat(result.getItems()).singleElement().satisfies(item -> {
                assertThat(item.getUsername()).isEqualTo("auth-user");
                assertThat(item.getName()).isEqualTo("App User");
                assertThat(item.getAvatar()).isEqualTo("app-avatar");
            });
            verify(submissionUserReadPort).findAllById(any());
        }

        @Test
        @DisplayName("does not expose a raw account id as username when user lookup is missing")
        void missingUserSummaryKeepsUsernameAbsent() {
            String contestId = "contest-123";
            ContestParticipantMapper.ContestParticipantWithUser participant =
                    createParticipant("u1", 1, 500, null);
            when(participantMapper.countRankedParticipantsByContestId(contestId)).thenReturn(1L);
            when(participantMapper.selectParticipantsWithUserByContestIdPaginated(contestId, 20, 0))
                    .thenReturn(List.of(participant));
            when(submissionUserReadPort.findAllById(any())).thenReturn(Map.of());

            PageResult<ContestRankingVO> result = rankingService.getContestRanking(contestId, 1, 20);

            assertThat(result.getItems()).singleElement()
                    .extracting(ContestRankingVO::getUsername)
                    .isNull();
        }

        @Test
        @DisplayName("should clamp limit to max 100")
        void getContestRanking_clampsLimit() {
            String contestId = "contest-123";

            when(participantMapper.countRankedParticipantsByContestId(contestId)).thenReturn(0L);
            when(participantMapper.selectParticipantsWithUserByContestIdPaginated(contestId, 100, 0))
                    .thenReturn(List.of());

            PageResult<ContestRankingVO> result = rankingService.getContestRanking(contestId, 1, 200);

            assertThat(result.getPageSize()).isEqualTo(100);
            verify(participantMapper).selectParticipantsWithUserByContestIdPaginated(contestId, 100, 0);
        }

        @Test
        @DisplayName("should throw BusinessException when contestId is null")
        void getContestRanking_nullContestId_throwsException() {
            assertThatThrownBy(() -> rankingService.getContestRanking(null, 1, 20))
                    .isInstanceOf(BusinessException.class)
                    .hasFieldOrPropertyWithValue("errorCode", BaseErrorCode.BAD_REQUEST);
        }

        @Test
        @DisplayName("should throw BusinessException when contestId is blank")
        void getContestRanking_blankContestId_throwsException() {
            assertThatThrownBy(() -> rankingService.getContestRanking("   ", 1, 20))
                    .isInstanceOf(BusinessException.class)
                    .hasFieldOrPropertyWithValue("errorCode", BaseErrorCode.BAD_REQUEST);
        }

        @Test
        @DisplayName("should default page to 1 when zero or negative")
        void getContestRanking_zeroPage_defaultsToOne() {
            String contestId = "contest-123";

            when(participantMapper.countRankedParticipantsByContestId(contestId)).thenReturn(0L);
            when(participantMapper.selectParticipantsWithUserByContestIdPaginated(contestId, 20, 0))
                    .thenReturn(List.of());

            PageResult<ContestRankingVO> result = rankingService.getContestRanking(contestId, 0, 20);

            assertThat(result.getPage()).isEqualTo(1);
            verify(participantMapper).selectParticipantsWithUserByContestIdPaginated(contestId, 20, 0);
        }
    }
}
