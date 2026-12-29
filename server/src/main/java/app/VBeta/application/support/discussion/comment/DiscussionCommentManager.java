package app.VBeta.application.support.discussion.comment;

import app.VBeta.api.error.BadRequestException;
import app.VBeta.api.error.NotFoundException;
import app.VBeta.domain.model.discussions.DiscussionComment;
import app.VBeta.domain.model.discussions.DiscussionRoot;
import app.VBeta.repository.DiscussionCommentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@code DiscussionCommentManager} manages write/read operations for discussion comments.
 * It persists and resolves {@link DiscussionComment} records keyed by {@link DiscussionRoot}
 * to model threaded discussion content per discussion item.
 * <p>
 * It also supports targeted and bulk deletion for discussion roots.
 */
@Service
public class DiscussionCommentManager {
    private final DiscussionCommentRepository discussionCommentRepository;

    /**
     * Constructs a new {@code DiscussionCommentManager} with comment repository.
     *
     * @param discussionCommentRepository repository for discussion comment content
     */
    public DiscussionCommentManager(DiscussionCommentRepository discussionCommentRepository){
        this.discussionCommentRepository = discussionCommentRepository;
    }

    /**
     * Returns the discussion comment associated with a discussion root.
     *
     * @param discussionRoot discussion root parent record
     * @return discussion comment or {@code null} when not found
     */
    public DiscussionComment getDiscussionComment(DiscussionRoot discussionRoot){
        Optional<DiscussionComment> comment = discussionCommentRepository.findByDiscussionRoot(discussionRoot);
        return comment.orElse(null);
    }

    /**
     * Creates and stores a discussion comment for a discussion root.
     *
     * @param discussionRoot discussion root parent record
     * @param commentInfo discussion text content
     */
    public void storeDiscussionComment(DiscussionRoot discussionRoot, String commentInfo){
        createNewDiscussionComment(discussionRoot, commentInfo);
    }

    private void createNewDiscussionComment(DiscussionRoot discussionRoot, String commentInfo){
        DiscussionComment comment = new DiscussionComment();
        comment.setDiscussionRoot(discussionRoot);
        comment.setCommentInfo(commentInfo);
        comment.setCreateDate(LocalDateTime.now());
        discussionCommentRepository.save(comment);
    }

    /**
     * Removes the discussion comment associated with a discussion root.
     *
     * @param discussionRoot discussion root parent record
     */
    public void removeUserComment(DiscussionRoot discussionRoot, String commentContent) {
        DiscussionComment discussionComment = findDiscussionComment(discussionRoot);
        if (!discussionComment.getCommentInfo().equals(commentContent)) {
            throw new BadRequestException("Mismatching content between discussion id and actual content info");
        }
        discussionCommentRepository.delete(discussionComment);
    }

    /**
     * Removes all discussion-comment rows for the provided discussion roots.
     *
     * @param discussionRoots discussion roots whose comment rows should be removed
     */
    public void removeAllDiscussionRelatedComments(List<DiscussionRoot> discussionRoots){
        List<DiscussionComment> discussionComments = getDiscussionComments(discussionRoots);
        discussionCommentRepository.deleteAll(discussionComments);
    }


    /**
     * Resolves discussion comments for a set of discussion roots and enforces
     * one-to-one mapping cardinality for roots that are not deleted.
     * <p>
     * Author self-deletes remove the comment row but keep the root, so deleted roots
     * are allowed to have no comment row.
     *
     * @param discussionRoots discussion roots expected to have matching discussion rows
     * @return discussion-comment rows matching each anchor
     * @throws RuntimeException
     * when one or more non-deleted roots are missing their comment row
     */
    private List<DiscussionComment> getDiscussionComments(List<DiscussionRoot> discussionRoots){
        List<DiscussionComment> discussionComments = discussionCommentRepository.findByDiscussionRootIn(discussionRoots);
        Set<Long> rootIdsWithComment = discussionComments.stream()
                .map(comment -> comment.getDiscussionRoot().getDiscussionId())
                .collect(Collectors.toSet());
        List<DiscussionRoot> missingComments = discussionRoots.stream()
                .filter(root -> root.getDeletedAt() == null)
                .filter(root -> !rootIdsWithComment.contains(root.getDiscussionId()))
                .toList();
        if (!missingComments.isEmpty()){
            throw new IllegalStateException(String.format(
                            "Mismatching size between user comments %d and discussion comment %d for user comment id %s."
                            + " Please contact the developer for this issue",
                            missingComments.size(),
                            missingComments.get(0).getUserAccount().getId()
                    )
            );
        }
        return discussionComments;
    }

    /**
     * Finds the discussion comment associated with the given discussion root.
     *
     * @param discussionRoot discussion root parent record
     * @return matching discussion comment
     * @throws RuntimeException when no matching comment is found
     */
    private DiscussionComment findDiscussionComment(DiscussionRoot discussionRoot){
        Optional<DiscussionComment> discussionComment = discussionCommentRepository.findByDiscussionRoot(discussionRoot);
        return discussionComment.orElseThrow(()->
             new NotFoundException(String.format("Could not find comment with the discussion id %d", discussionRoot.getDiscussionId())
            )
        );
    }
}
