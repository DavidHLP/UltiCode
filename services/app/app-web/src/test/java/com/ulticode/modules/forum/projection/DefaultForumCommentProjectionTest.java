package com.ulticode.modules.forum.projection;

import com.ulticode.modules.forum.dto.ForumCommentVO;
import com.ulticode.modules.forum.entity.ForumComment;
import com.ulticode.modules.forum.port.ForumUserReadPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit coverage for the comment VO shaping and tree assembly that moved from
 * {@code ForumCommentServiceImpl} into this projection (seam 03).
 *
 * <p>P7-RELOCATE-FORUM-001: {@code User} replaced with
 * {@link ForumUserReadPort.UserSummary}.
 */
class DefaultForumCommentProjectionTest {

    private final DefaultForumCommentProjection projection = new DefaultForumCommentProjection();

    private ForumComment comment(String id, String parentId, String authorId) {
        ForumComment c = new ForumComment();
        c.setId(id);
        c.setParentId(parentId);
        c.setAuthorId(authorId);
        c.setBody("body-" + id);
        c.setCreatedAt(LocalDateTime.of(2026, 6, 1, 0, 0));
        return c;
    }

    @Test
    @DisplayName("toCommentVO enriches author fields when the author is known")
    void toCommentVoEnrichesAuthor() {
        ForumComment c = comment("c1", null, "u1");
        c.setEditedAt(LocalDateTime.of(2026, 6, 2, 0, 0));
        ForumUserReadPort.UserSummary author = new ForumUserReadPort.UserSummary(
                "u1", "alice", "avatar-alice");
        Map<String, ForumUserReadPort.UserSummary> authors = new HashMap<>();
        authors.put("u1", author);

        ForumCommentVO vo = projection.toCommentVO(c, authors);

        assertThat(vo.getId()).isEqualTo("c1");
        assertThat(vo.getAuthorUsername()).isEqualTo("alice");
        assertThat(vo.getAuthorAvatar()).isEqualTo("avatar-alice");
        assertThat(vo.getEditedAt()).isEqualTo(LocalDateTime.of(2026, 6, 2, 0, 0));
    }

    @Test
    @DisplayName("toCommentVO leaves author fields null when the author is unknown")
    void toCommentVoWithoutAuthor() {
        ForumCommentVO vo = projection.toCommentVO(comment("c1", null, "ghost"), new HashMap<>());

        assertThat(vo.getAuthorUsername()).isNull();
        assertThat(vo.getAuthorAvatar()).isNull();
    }

    @Test
    @DisplayName("Roots and replies keep encounter order even when descendants arrive first")
    void buildCommentTreePreservesOrderAndLeafShape() {
        List<ForumComment> flat = List.of(
                comment("grandchild", "child", "u2"),
                comment("orphan", "missing", "u1"),
                comment("sibling", "root", "ghost"),
                comment("root", null, "u1"),
                comment("leaf", null, "u1"),
                comment("child", "root", "u2"));
        var author = new ForumUserReadPort.UserSummary("u2", "alice", "avatar-alice");

        List<ForumCommentVO> tree = projection.buildCommentTree(flat, Map.of("u2", author));

        assertThat(tree).extracting(ForumCommentVO::getId).containsExactly("root", "leaf");
        assertThat(tree.get(1).getReplies()).isNull();
        var replies = tree.get(0).getReplies();
        assertThat(replies).extracting(ForumCommentVO::getId).containsExactly("sibling", "child");
        assertThat(replies.get(0).getAuthorUsername()).isNull();
        assertThat(replies.get(0).getReplies()).isEmpty();
        assertThat(replies.get(1).getReplies()).singleElement().satisfies(grandchild -> {
            assertThat(grandchild.getId()).isEqualTo("grandchild");
            assertThat(grandchild.getParentId()).isEqualTo("child");
            assertThat(grandchild.getAuthorUsername()).isEqualTo("alice");
            assertThat(grandchild.getReplies()).isEmpty();
        });
    }

    @Test
    void buildCommentTreeRejectsMissingCommentId() {
        assertThatNullPointerException().isThrownBy(() ->
                projection.buildCommentTree(List.of(comment(null, null, "u1")), Map.of()));
    }

    @Test
    void buildCommentTreeReadsParentIdsLinearly() {
        class CountingComment extends ForumComment {
            int reads;

            @Override
            public String getParentId() {
                reads++;
                return super.getParentId();
            }
        }
        List<CountingComment> comments = new ArrayList<>();
        for (int i = 0; i < 5_000; i++) {
            CountingComment comment = new CountingComment();
            comment.setId("c" + i);
            comment.setAuthorId("u1");
            if (i % 5 != 0) {
                comment.setParentId("c" + (i - i % 5));
            }
            comments.add(comment);
        }

        var tree = projection.buildCommentTree(comments, Map.of());

        assertThat(tree).hasSize(1_000);
        assertThat(tree).allSatisfy(root -> assertThat(root.getReplies()).hasSize(4));
        assertThat(comments.stream().mapToInt(c -> c.reads).sum()).isLessThanOrEqualTo(2 * comments.size());
    }
}
