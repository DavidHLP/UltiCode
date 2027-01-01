package com.ulticode.modules.solution.projection;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ulticode.common.auth.CurrentUserProvider;
import com.ulticode.common.exception.BusinessException;
import com.ulticode.app.error.SolutionErrorCode;
import com.ulticode.common.response.PageResult;
import com.ulticode.common.response.PaginationRequest;
import com.ulticode.modules.solution.dto.SolutionCommentVO;
import com.ulticode.modules.solution.dto.SolutionListItemVO;
import com.ulticode.modules.solution.dto.SolutionVO;
import com.ulticode.modules.solution.entity.Solution;
import com.ulticode.modules.solution.entity.SolutionComment;
import com.ulticode.modules.solution.mapper.SolutionCommentMapper;
import com.ulticode.modules.solution.mapper.SolutionMapper;
import com.ulticode.modules.achievement.port.AchievementBadgeReadPort;
import com.ulticode.modules.solution.port.ProblemTagReadPort;
import com.ulticode.modules.solution.port.SolutionVoteReadPort;
import com.ulticode.modules.solution.port.SolutionUserReadPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedCaseInsensitiveMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The single adapter behind {@link SolutionProjection}. Cross-domain
 * reads now go through consumer-owned ports (the {@code solution}
 * module defines them; the {@code user}, {@code vote}, {@code problem}
 * and {@code achievement} modules provide the adapters). No
 * cross-module mapper is imported here.
 *
 * <p>Performance note: author lookups on a list page use
 * {@link SolutionUserReadPort#findAllById} (one batched SELECT) instead of
 * the previous per-row {@code userMapper.selectById} N+1.
 *
 * @author ulticode
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefaultSolutionProjection implements SolutionProjection {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final int COMMENT_AUTHOR_BATCH_SIZE = 100;

    private final SolutionMapper solutionMapper;
    private final SolutionCommentMapper solutionCommentMapper;
    private final SolutionUserReadPort userReadPort;
    private final SolutionVoteReadPort voteReadPort;
    private final ProblemTagReadPort problemTagReadPort;
    private final AchievementBadgeReadPort achievementBadgeReadPort;
    private final CurrentUserProvider currentUserProvider;

    @Override
    public List<SolutionCommentVO> getComments(String solutionId) {
        if (solutionMapper.selectById(solutionId) == null) {
            throw new BusinessException(SolutionErrorCode.SOLUTION_NOT_FOUND);
        }

        LambdaQueryWrapper<SolutionComment> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SolutionComment::getSolutionId, solutionId)
                .orderByAsc(SolutionComment::getCreatedAt);

        List<SolutionComment> comments = solutionCommentMapper.selectList(queryWrapper);
        List<String> authorIds = comments.stream()
                .filter(Objects::nonNull)
                .map(SolutionComment::getUserId)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(id -> !id.isBlank())
                .distinct()
                .toList();
        Map<String, SolutionUserReadPort.UserSummary> authors = new HashMap<>();
        for (int start = 0; start < authorIds.size(); start += COMMENT_AUTHOR_BATCH_SIZE) {
            int end = Math.min(start + COMMENT_AUTHOR_BATCH_SIZE, authorIds.size());
            authors.putAll(userReadPort.findAllById(authorIds.subList(start, end)));
        }

        // The directory keys summaries by trimmed ID, but the VO keeps the stored ID.
        Function<String, SolutionUserReadPort.UserSummary> findAuthor = id -> authors.get(id.trim());
        return comments.stream()
                .map(comment -> toCommentVO(comment, findAuthor))
                .collect(Collectors.toList());
    }

    @Override
    public SolutionCommentVO toCommentVO(SolutionComment comment) {
        return toCommentVO(comment, userReadPort::findById);
    }

    private SolutionCommentVO toCommentVO(
            SolutionComment comment, Function<String, SolutionUserReadPort.UserSummary> findAuthor) {
        if (comment == null) {
            return null;
        }

        SolutionCommentVO vo = new SolutionCommentVO();
        vo.setId(comment.getId());
        vo.setSolutionId(comment.getSolutionId());
        vo.setParentId(comment.getParentId());
        vo.setUserId(comment.getUserId());
        vo.setAuthorId(comment.getUserId());
        vo.setContent(comment.getContent());
        vo.setCreatedAt(comment.getCreatedAt());
        vo.setUpdatedAt(comment.getUpdatedAt());
        vo.setIsFlagged(comment.getIsFlagged());

        if (comment.getUserId() != null) {
            var author = findAuthor.apply(comment.getUserId());
            if (author != null) {
                vo.setAuthorUsername(author.username());
                vo.setAuthorAvatar(author.avatar());
            }
        }

        return vo;
    }

    @Override
    public PageResult<SolutionListItemVO> findByProblemId(Long problemId, Integer page, Integer pageSize) {
        PaginationRequest pageRequest = PaginationRequest.of(page, pageSize);

        LambdaQueryWrapper<Solution> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Solution::getProblemId, problemId)
                .eq(Solution::getIsPublished, true)
                .orderByDesc(Solution::getCreatedAt);

        Page<Solution> solutionPage = new Page<>(pageRequest.page(), pageRequest.pageSize());
        Page<Solution> result = solutionMapper.selectPage(solutionPage, queryWrapper);

        List<Solution> records = result.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(Collections.emptyList(), result.getTotal(), pageRequest);
        }

        List<String> solutionIds = records.stream().map(Solution::getId).toList();
        List<String> userIds = records.stream().map(Solution::getUserId).distinct().toList();

        // Batch author fetch — one round-trip, kills the per-row N+1.
        Map<String, SolutionUserReadPort.UserSummary> userMap = userReadPort.findAllById(userIds);

        Map<String, Counts> counts = loadCounts(solutionIds);
        String currentUserId = currentUserProvider.getCurrentUserId();
        Map<String, Integer> viewerVoteMap = currentUserId == null
                ? Collections.emptyMap()
                : voteReadPort.viewerVotes(currentUserId, solutionIds);

        List<SolutionListItemVO> voList = records.stream()
                .map(s -> toListItemVO(s, userMap, counts.get(s.getId()), viewerVoteMap))
                .collect(Collectors.toList());

        return PageResult.of(voList, result.getTotal(), pageRequest);
    }

    @Override
    public List<SolutionVO> findByUserId(String userId, Long problemId) {
        LambdaQueryWrapper<Solution> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Solution::getUserId, userId)
                .eq(Solution::getIsPublished, true)
                .orderByDesc(Solution::getCreatedAt);

        if (problemId != null) {
            queryWrapper.eq(Solution::getProblemId, problemId);
        }

        List<Solution> solutions = solutionMapper.selectList(queryWrapper);
        if (solutions.isEmpty()) {
            return Collections.emptyList();
        }

        // The user list is unpaged. Bound SQL IN lists and reuse authors across batches.
        Map<String, Author> authors = new HashMap<>();
        List<SolutionVO> result = new ArrayList<>(solutions.size());
        for (int start = 0; start < solutions.size(); start += BATCH_SIZE) {
            var batch = solutions.subList(start, Math.min(start + BATCH_SIZE, solutions.size()));
            var problemIds = batch.stream().map(Solution::getProblemId)
                    .filter(Objects::nonNull).distinct().toList();
            var topics = problemTagReadPort.findFirstTagLabels(problemIds);
            for (Solution solution : batch) {
                authors.computeIfAbsent(solution.getUserId(), this::loadAuthor);
            }
            var counts = loadCounts(batch.stream().map(Solution::getId).toList());
            for (Solution solution : batch) {
                result.add(toVO(solution, authors.get(solution.getUserId()), counts.get(solution.getId()),
                        solution.getProblemId() == null ? null : topics.get(solution.getProblemId())));
            }
        }
        return result;
    }

    private static final int BATCH_SIZE = 500;

    private record Author(SolutionUserReadPort.UserSummary summary, List<String> badges) {}

    private Author loadAuthor(String userId) {
        return new Author(userReadPort.findById(userId), achievementBadgeReadPort.findBadgeNames(userId, 3));
    }

    private record Counts(long likes, long dislikes, long comments) {}

    private Map<String, Counts> loadCounts(List<String> ids) {
        // GROUP BY may return a different spelling of a case-insensitive solution UUID.
        var likes = new LinkedCaseInsensitiveMap<Long>(Locale.ROOT);
        var dislikes = new LinkedCaseInsensitiveMap<Long>(Locale.ROOT);
        var comments = new LinkedCaseInsensitiveMap<Long>(Locale.ROOT);
        likes.putAll(voteReadPort.countLikesByTargets(ids));
        dislikes.putAll(voteReadPort.countDislikesByTargets(ids));
        for (var row : solutionCommentMapper.countBySolutionIds(ids)) {
            comments.put(row.solutionId(), row.total());
        }
        Map<String, Counts> result = new HashMap<>();
        for (String id : ids) {
            result.put(id, new Counts(likes.getOrDefault(id, 0L), dislikes.getOrDefault(id, 0L),
                    comments.getOrDefault(id, 0L)));
        }
        return result;
    }

    private SolutionListItemVO toListItemVO(
            Solution solution,
            Map<String, SolutionUserReadPort.UserSummary> userMap,
            Counts totals,
            Map<String, Integer> viewerVoteMap) {
        if (solution == null) {
            return null;
        }

        SolutionListItemVO vo = new SolutionListItemVO();
        vo.setId(solution.getId());
        vo.setProblemId(solution.getProblemId());
        vo.setTitle(solution.getTitle());
        vo.setSummary(solution.getSummary());
        vo.setLanguage(solution.getLanguage());
        vo.setTags(parseTags(solution.getTags()));
        vo.setPublishedAt(solution.getPublishedAt());
        vo.setIsPinned(solution.getIsPinned());

        var author = userMap.get(solution.getUserId());
        if (author != null) {
            SolutionListItemVO.AuthorInfo authorInfo = new SolutionListItemVO.AuthorInfo();
            authorInfo.setId(author.id());
            authorInfo.setUsername(author.username());
            authorInfo.setName(author.displayName());
            authorInfo.setAvatar(author.avatar());
            vo.setAuthor(authorInfo);
        }

        SolutionListItemVO.Counts counts = new SolutionListItemVO.Counts();
        counts.setViews(solution.getViews());
        counts.setLikes(totals.likes());
        counts.setDislikes(totals.dislikes());
        counts.setComments(totals.comments());
        vo.setCounts(counts);
        vo.setScore(totals.likes() - totals.dislikes());
        vo.setViewerVote(viewerVoteMap.getOrDefault(solution.getId(), 0));

        return vo;
    }

    @Override
    public SolutionVO toVO(Solution solution) {
        return toVO(solution, null);
    }

    @Override
    public SolutionVO toVO(Solution solution, String currentUserId) {
        if (solution == null) {
            return null;
        }

        String id = solution.getId();
        var author = loadAuthor(solution.getUserId());
        var counts = new Counts(voteReadPort.countLikes(id), voteReadPort.countDislikes(id),
                solutionCommentMapper.countBySolutionId(id));
        var vo = toVO(solution, author, counts, problemTagReadPort.findFirstTagLabel(solution.getProblemId()));
        if (currentUserId != null) {
            var mine = voteReadPort.viewerVotes(currentUserId, Collections.singletonList(id));
            Integer my = mine.get(id);
            vo.setUserVote(my == null ? 0 : my);
        }
        return vo;
    }

    private SolutionVO toVO(Solution solution, Author details, Counts counts, String topicName) {
        SolutionVO vo = new SolutionVO();
        BeanUtils.copyProperties(solution, vo);
        vo.setTags(parseTags(solution.getTags()));

        var author = details.summary();
        if (author != null) {
            vo.setAuthorName(author.displayName());
            vo.setAuthorUsername(author.username());
            vo.setAuthorAvatar(author.avatar());
        }

        vo.setLikes(counts.likes());
        vo.setDislikes(counts.dislikes());
        vo.setComments(counts.comments());
        vo.setScore(counts.likes() - counts.dislikes());
        vo.setTopicName(topicName);

        List<String> badgeNames = details.badges();
        if (!badgeNames.isEmpty()) {
            vo.setBadges(badgeNames);
            vo.setFlair(badgeNames.get(0));
        }

        return vo;
    }

    /**
     * Parse tags stored string back to list. Supports both the new
     * comma-separated format ("a,b,c") and the legacy JSON array
     * ("[\"a\",\"b\"]") for backward compatibility with rows written by
     * the previous implementation.
     */
    private List<String> parseTags(String tagsStr) {
        if (tagsStr == null || tagsStr.isBlank()) {
            return Collections.emptyList();
        }
        String trimmed = tagsStr.trim();
        if (trimmed.startsWith("[")) {
            try {
                return OBJECT_MAPPER.readValue(trimmed, new TypeReference<List<String>>() {});
            } catch (JsonProcessingException e) {
                // Log the failure class only — do not echo the raw input
                // (tags may be user-controlled; do not risk PII leak via logs).
                log.warn("Failed to parse legacy tags JSON (length={}), falling back to comma split", trimmed.length(), e);
                // fall through to comma split below
            }
        }
        return Arrays.stream(trimmed.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
