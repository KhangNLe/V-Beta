package app.VBeta.application.support.discussion;

import app.VBeta.api.error.NotFoundException;
import app.VBeta.api.error.BadRequestException;
import app.VBeta.api.dto.discussions.UserDiscussionData;
import app.VBeta.application.support.discussion.beta.SolutionBetaManager;
import app.VBeta.application.support.discussion.comment.DiscussionCommentManager;
import app.VBeta.domain.model.climb.ClimbingProblem;
import app.VBeta.domain.model.discussions.DiscussionComment;
import app.VBeta.domain.model.discussions.DiscussionRoot;
import app.VBeta.domain.model.discussions.DiscussionType;
import app.VBeta.domain.model.discussions.SolutionBeta;
import app.VBeta.domain.model.user.UserAccount;
import app.VBeta.repository.DiscussionRootRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * {@code DiscussionRootManager} manages creation, lookup, hard deletion, and updates of
 * {@link DiscussionRoot} records that anchor all problem-discussion items.
 * <p>
 * User-facing comment/beta hide uses {@link ClimbingProblemDiscussionManager#softDeleteDiscussionRoot}
 * rather than {@link #removeDiscussion}. This manager still hard-deletes roots when
 * cascading problem or account cleanup.
 * <p>
 * It provides query helpers used by discussion timeline composition and
 * authorization flows.
 */
@Service
@Transactional
public class DiscussionRootManager {
    private final DiscussionRootRepository discussionRootRepository;
    private final DiscussionCommentManager discussionCommentManager;
    private final SolutionBetaManager solutionBetaManager;

    /**
     * Constructs a new {@code DiscussionRootManager} with repository and related managers.
     *
     * @param discussionRootRepository repository for discussion-root persistence
     * @param discussionCommentManager manager for discussion-comment operations
     * @param solutionBetaManager manager for solution-beta operations
     */
    public DiscussionRootManager(DiscussionRootRepository discussionRootRepository,
                                 DiscussionCommentManager discussionCommentManager,
                                 SolutionBetaManager solutionBetaManager) {
        this.discussionRootRepository = discussionRootRepository;
        this.discussionCommentManager = discussionCommentManager;
        this.solutionBetaManager = solutionBetaManager;
    }

    /**
     * Creates a new top-level discussion root for a problem.
     *
     * @param author author account for the discussion
     * @param problem target climbing problem
     * @param discussionType discussion kind (comment/beta)
     * @return persisted discussion root
     */
    public DiscussionRoot createNewDiscussion(UserAccount author, ClimbingProblem problem,
                                              DiscussionType discussionType){
        DiscussionRoot discussionRoot = new DiscussionRoot();
        discussionRoot.setParent(null);
        discussionRoot.setProblem(problem);
        discussionRoot.setDiscussionType(discussionType);
        discussionRoot.setUserAccount(author);
        discussionRoot.setCreatedAt(LocalDateTime.now());

        return discussionRootRepository.save(discussionRoot);
    }

    /**
     * Creates a child discussion root under an existing parent node.
     *
     * @param account author account for the reply
     * @param problem target climbing problem
     * @param discussionType discussion kind (comment/beta)
     * @param parent parent discussion root
     * @return persisted child discussion root
     */
    public DiscussionRoot createSubDiscussionThread(UserAccount account, ClimbingProblem problem,
                                                    DiscussionType discussionType, DiscussionRoot parent){
        DiscussionRoot discussionRoot = createNewDiscussion(account, problem, discussionType);
        discussionRoot.setParent(parent);

        return discussionRootRepository.save(discussionRoot);
    }

    /**
     * Returns all discussion roots attached to a climbing problem in timeline order,
     * including soft-deleted rows. Timeline composition maps deleted roots to placeholders.
     *
     * @param problem climbing problem context
     * @return discussion roots ordered by create date ascending, then id ascending
     */
    public List<DiscussionRoot> getDiscussionForProblem(ClimbingProblem problem){
        return discussionRootRepository.findByProblem_IdOrderByCreatedAtAscDiscussionIdAsc(problem.getId());
    }

    /**
     * Creates a reply discussion root with an explicit parent.
     *
     * @param userAccount author account for the reply
     * @param problem target climbing problem
     * @param discussionType discussion kind ({@code COMMENT}, {@code BETA}, or {@code MIXED})
     * @param parent parent discussion root (top-level post or another reply)
     * @return persisted reply discussion root with {@code parent_discussion_id} set
     */
    public DiscussionRoot createReplyDiscussionRoot(UserAccount userAccount, ClimbingProblem problem,
                                                  DiscussionType discussionType, DiscussionRoot parent){
        DiscussionRoot discussionRoot = new DiscussionRoot();
        discussionRoot.setParent(parent);
        discussionRoot.setUserAccount(userAccount);
        discussionRoot.setCreatedAt(LocalDateTime.now());
        discussionRoot.setProblem(problem);
        discussionRoot.setDiscussionType(discussionType);
        return discussionRootRepository.save(discussionRoot);
    }

    /**
     * Finds a discussion root by identifier.
     *
     * @param discussionRootId discussion root identifier
     * @return matching discussion root
     * @throws RuntimeException when there is no discussion root with requested id.
     */
    public DiscussionRoot findDiscussionRootById(Long discussionRootId){
        return discussionRootRepository.findById(discussionRootId)
                .orElseThrow(() -> new NotFoundException(String.format("Discussion root with id %d is not found.",
                        discussionRootId)));
    }

    /**
     * Returns discussion roots authored by a user for a specific discussion type.
     *
     * @param userAccount author account
     * @param discussionType discussion kind filter
     * @return matching discussion roots
     */
    public List<DiscussionRoot> getUserDiscussionsByType(UserAccount userAccount, DiscussionType discussionType){
        return discussionRootRepository.findByUserAccount_AndDiscussionType(userAccount, discussionType);
    }

    /**
     * Returns discussion roots for a problem filtered by type.
     *
     * @param problem climbing problem context
     * @param discussionType discussion kind filter
     * @return matching discussion roots
     */
    public List<DiscussionRoot> getDiscussionsByProblemAndType(ClimbingProblem problem, DiscussionType discussionType){
        return discussionRootRepository.findByProblem_AndDiscussionType(problem, discussionType);
    }

    /**
     * Hard-deletes a single discussion root. Prefer soft-delete for user/admin hide.
     *
     * @param discussionRoot discussion root to delete
     */
    public void removeDiscussion(DiscussionRoot discussionRoot){
        discussionRootRepository.delete(discussionRoot);
    }

    /**
     * Hard-deletes a batch of discussion roots. Prefer soft-delete for user/admin hide.
     *
     * @param discussionRoots discussion roots to delete
     */
    public void removeDiscussions(List<DiscussionRoot> discussionRoots){
        discussionRootRepository.deleteAll(discussionRoots);
    }

    /**
     * Finds discussion roots authored by a user on a specific problem.
     *
     * @param userAccount author account
     * @param problem climbing problem context
     * @return matching discussion roots
     */
    public List<DiscussionRoot> findDiscussionRootByUserAndProblem(UserAccount userAccount, ClimbingProblem problem){
        return discussionRootRepository.findByUserAccount_AndProblem(userAccount, problem);
    }

    /**
     * Persists updates to an existing discussion root, including soft-delete metadata.
     *
     * @param discussionRoot discussion root to save
     */
    public void updateDiscussionRoot(DiscussionRoot discussionRoot){
        discussionRootRepository.save(discussionRoot);
    }

    public boolean validateDiscussionCommentContent(DiscussionRoot discussionRoot, String commentContent){
        if (discussionRoot.getDiscussionType().equals(DiscussionType.BETA)){
            throw new BadRequestException("Mismatching discussion information");
        }
        DiscussionComment comment = discussionCommentManager.getDiscussionComment(discussionRoot);
        return comment.getCommentInfo().equals(commentContent);
    }

    public boolean validateDiscussionBetaContent(DiscussionRoot discussionRoot, String betaUrl){
        if (discussionRoot.getDiscussionType().equals(DiscussionType.COMMENT)){
            throw new BadRequestException("Mismatching discussion information");
        }
        SolutionBeta beta = solutionBetaManager.getSolutionBetaFromDiscussionRoot(discussionRoot);
        return beta.getVideoURL().equals(betaUrl);
    }

    /**
     * Confirms a {@code MIXED} root has matching comment text and beta URL.
     *
     * @param root discussion root expected to be {@link DiscussionType#MIXED}
     * @param commentContent expected comment body
     * @param videoUrl expected public beta URL
     * @return {@code true} when both child payloads match
     */
    public boolean validateDiscussionMixedContent(DiscussionRoot root, String commentContent, String videoUrl){
        if (!root.getDiscussionType().equals(DiscussionType.MIXED)){
            throw new BadRequestException("Mismatching discussion information");
        }
        return validateDiscussionCommentContent(root, commentContent) && validateDiscussionBetaContent(root, videoUrl);
    }

    public UserDiscussionData getUserDiscussionData(DiscussionRoot discussionRoot){
        Long parentId = discussionRoot.getParent() == null ? null : discussionRoot.getParent().getDiscussionId();
        String commentInfo = null;
        String videoURL = null;
        DiscussionComment comment = null;
        SolutionBeta beta = null;
        switch (discussionRoot.getDiscussionType()){
            case COMMENT:
                comment = discussionCommentManager.getDiscussionComment(discussionRoot);
                commentInfo = comment.getCommentInfo();
                break;
            case BETA:
                beta = solutionBetaManager.getSolutionBetaFromDiscussionRoot(discussionRoot);
                videoURL = beta.getVideoURL();
                break;
            case MIXED:
                comment = discussionCommentManager.getDiscussionComment(discussionRoot);
                commentInfo = comment.getCommentInfo();
                beta = solutionBetaManager.getSolutionBetaFromDiscussionRoot(discussionRoot);
                videoURL = beta.getVideoURL();
                break;
            default:
                throw new BadRequestException("Invalid discussion type");
        }
        return new UserDiscussionData(
                discussionRoot.getDiscussionId(),
                discussionRoot.getUserAccount().getId(),
                discussionRoot.getUserAccount().getUsername(),
                parentId,
                commentInfo,
                videoURL,
                discussionRoot.getCreatedAt(),
                false
        );
    }
}
