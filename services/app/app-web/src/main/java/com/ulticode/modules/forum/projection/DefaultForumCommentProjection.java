package com.ulticode.modules.forum.projection;

import com.ulticode.modules.forum.dto.ForumCommentVO;
import com.ulticode.modules.forum.entity.ForumComment;
import com.ulticode.modules.forum.port.ForumUserReadPort;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Default {@link ForumCommentProjection} implementation.
 *
 * <p>Owns the entity-to-VO shaping and nested-reply assembly previously
 * carried by {@code ForumCommentServiceImpl}.
 *
 * <p>P7-RELOCATE-FORUM-001: {@code User} replaced with
 * {@link ForumUserReadPort.UserSummary}.
 *
 * @author ulticode
 */
@Component
public class DefaultForumCommentProjection implements ForumCommentProjection {

    @Override
    public ForumCommentVO toCommentVO(ForumComment comment, Map<String, ForumUserReadPort.UserSummary> authorMap) {
        ForumCommentVO vo = new ForumCommentVO();
        vo.setId(comment.getId());
        vo.setPostId(comment.getPostId());
        vo.setParentId(comment.getParentId());
        vo.setAuthorId(comment.getAuthorId());

        ForumUserReadPort.UserSummary author = authorMap.get(comment.getAuthorId());
        if (author != null) {
            vo.setAuthorUsername(author.username());
            vo.setAuthorAvatar(author.avatar());
        }

        vo.setBody(comment.getBody());
        vo.setMarkdown(comment.getMarkdown());
        vo.setCreatedAt(comment.getCreatedAt());
        vo.setEditedAt(comment.getEditedAt());
        vo.setIsPinned(comment.getIsPinned());
        vo.setIsLocked(comment.getIsLocked());
        vo.setIsFlagged(comment.getIsFlagged());
        vo.setFlaggedReason(comment.getFlaggedReason());
        vo.setFlaggedAt(comment.getFlaggedAt());
        return vo;
    }

    @Override
    public List<ForumCommentVO> buildCommentTree(
            List<? extends ForumComment> comments,
            Map<String, ForumUserReadPort.UserSummary> authorMap) {

        Map<String, List<ForumComment>> byParent = new HashMap<>();
        for (ForumComment comment : comments) {
            byParent.computeIfAbsent(comment.getParentId(), ignored -> new ArrayList<>()).add(comment);
        }
        return findReplies(null, byParent, authorMap);
    }

    private List<ForumCommentVO> findReplies(
            String parentId,
            Map<String, List<ForumComment>> byParent,
            Map<String, ForumUserReadPort.UserSummary> authorMap) {

        List<ForumComment> children = byParent.getOrDefault(parentId, List.of());
        List<ForumCommentVO> result = new ArrayList<>(children.size());
        for (ForumComment child : children) {
            ForumCommentVO vo = toCommentVO(child, authorMap);
            String childId = Objects.requireNonNull(child.getId(), "Comment ID is required");
            List<ForumCommentVO> replies = findReplies(childId, byParent, authorMap);
            // Only top-level leaves omit replies from the response.
            if (parentId != null || !replies.isEmpty()) {
                vo.setReplies(replies);
            }
            result.add(vo);
        }
        return result;
    }
}
