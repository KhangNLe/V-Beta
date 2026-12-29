package app.VBeta.application.support.problem;

import app.VBeta.api.error.NotFoundException;
import app.VBeta.api.dto.problems.ClimbingProblemCreationRequest;
import app.VBeta.application.support.cloud.CloudStorageManager;
import app.VBeta.domain.model.climb.*;
import app.VBeta.repository.ClimbingGradeRepository;
import app.VBeta.repository.ClimbingProblemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * {@code ClimbingProblemManager} encapsulates persistence and lifecycle rules for
 * {@link ClimbingProblem} entities.
 * <p>
 * It provides active/archive filtering, validates assigned grades through
 * {@link ClimbingGradeRepository}, and creates new problems from
 * {@link ClimbingProblemCreationRequest} payloads.
 */
@Service
@Transactional
public class ClimbingProblemManager {
    private final ClimbingProblemRepository climbingProblemRepository;
    private final ClimbingGradeRepository climbingGradeRepository;
    private final CloudStorageManager cloudStorageManager;

    /**
     * Constructs a new {@code ClimbingProblemManager} with problem and grade repositories.
     *
     * @param climbingProblemRepository repository for climbing problem entities
     * @param climbingGradeRepository repository for grade definition lookups
     * @param cloudStorageManager manager for deleting superseded GCS image objects
     */
    public ClimbingProblemManager(ClimbingProblemRepository climbingProblemRepository,
                                  ClimbingGradeRepository climbingGradeRepository,
                                  CloudStorageManager cloudStorageManager){
        this.climbingProblemRepository = climbingProblemRepository;
        this.climbingGradeRepository = climbingGradeRepository;
        this.cloudStorageManager = cloudStorageManager;
    }

    /**
     * Returns an active climbing problem by ID.
     *
     * @param problemId climbing problem identifier
     * @return active climbing problem or {@code null} when missing/archived
     */
    public ClimbingProblem getActiveProblem(Long problemId){
        Optional<ClimbingProblem> result = climbingProblemRepository.findById(problemId);
        if (result.isEmpty() || result.get().getProblemStatus().equals(LifecycleStatus.ARCHIVE)){
            return null;
        }
        return result.get();
    }

    /**
     * Returns active problems assigned to a wall section.
     *
     * @param section wall section context
     * @return active climbing problems in the section
     */
    public List<ClimbingProblem> getAllActiveProblemFromWallSection(WallSection section){
        List<ClimbingProblem> problems = climbingProblemRepository.findByWallSection(section);
        return problems.stream()
                .filter(problem -> problem.getProblemStatus().equals(LifecycleStatus.ACTIVE))
                .toList();
    }

    /**
     * Creates and persists a new active climbing problem.
     *
     * @param wall target wall section
     * @param request climbing problem creation payload
     * @return persisted climbing problem
     */
    public ClimbingProblem generateNewClimbingProblem(WallSection wall, ClimbingProblemCreationRequest request){
        ClimbingGrade assignedGrade = getClimbingGrade(request.assignedGrade());
        ClimbingProblem problem = new ClimbingProblem();
        problem.setHoldColor(request.holdColor());
        problem.setProblemInfo(request.info());
        problem.setProblemStatus(LifecycleStatus.ACTIVE);
        problem.setClimbingGrade(assignedGrade);
        problem.setCreatedDate(LocalDateTime.now());
        problem.setWallSection(wall);
        return climbingProblemRepository.save(problem);
    }

    private ClimbingGrade getClimbingGrade(GradeDefinition grade){
        Optional<ClimbingGrade> climbingGrade = climbingGradeRepository.findByGradeDefinition(grade);
        return climbingGrade.orElseThrow(() ->
                new IllegalStateException(String.format(
                                "The assigned grade %s is not a proper. Please contact the developers for support.",
                                grade.name()
                        )
                )
        );
    }

    /**
     * Returns all problems in a wall section regardless of lifecycle state.
     *
     * @param section wall section context
     * @return all climbing problems in the section
     */
    public List<ClimbingProblem> getAllProblemsFromWallSection(WallSection section){
        return climbingProblemRepository.findByWallSection(section);
    }

    /**
     * Archives each provided active climbing problem.
     *
     * @param problems problems to archive
     */
    public void archiveActiveProblems(List<ClimbingProblem> problems){
        problems.forEach(p -> p.setProblemStatus(LifecycleStatus.ARCHIVE));
        problems.forEach(this::removeArchiveImage);
        climbingProblemRepository.saveAll(problems);
    }

    /**
     * Returns active problems in a wall section whose assigned grade is inclusively
     * between {@code minGrade} and {@code maxGrade}, unsorted.
     *
     * @param wall wall section context
     * @param minGrade inclusive lower bound grade
     * @param maxGrade inclusive upper bound grade
     * @return matching active climbing problems
     */
    public List<ClimbingProblem> getActiveProblemBetweenGrade(WallSection wall, ClimbingGrade minGrade,
                                                           ClimbingGrade maxGrade){
        return climbingProblemRepository.findByWallSectionAndProblemStatusAndClimbingGradeBetween(
                wall, LifecycleStatus.ACTIVE, minGrade, maxGrade
        );
    }

    /**
     * Returns active problems in a wall section within an inclusive grade range,
     * ordered by assigned grade ascending.
     *
     * @param wall wall section context
     * @param minGrade inclusive lower bound grade
     * @param maxGrade inclusive upper bound grade
     * @return matching active climbing problems sorted ascending by grade
     */
    public List<ClimbingProblem> getActiveProblemBetweenAsc(WallSection wall, ClimbingGrade minGrade,
                                                            ClimbingGrade maxGrade){
        return climbingProblemRepository.findByWallSectionAndProblemStatusAndClimbingGradeBetweenOrderByClimbingGradeAsc
                (wall, LifecycleStatus.ACTIVE, minGrade, maxGrade);
    }

    /**
     * Returns active problems in a wall section within an inclusive grade range,
     * ordered by assigned grade descending.
     *
     * @param wall wall section context
     * @param minGrade inclusive lower bound grade
     * @param maxGrade inclusive upper bound grade
     * @return matching active climbing problems sorted descending by grade
     */
    public List<ClimbingProblem> getActiveProblemBetweenDesc(WallSection wall, ClimbingGrade minGrade,
                                                             ClimbingGrade maxGrade){
        return climbingProblemRepository.findByWallSectionAndProblemStatusAndClimbingGradeBetweenOrderByClimbingGradeDesc
                (wall, LifecycleStatus.ACTIVE, minGrade, maxGrade);
    }

    /**
     * Persists climbing problem image metadata after a successful client upload.
     *
     * @param problemId active problem identifier
     * @param objectFileName GCS object key
     * @param imageUrl public display URL
     */
    public void updateProblemImage(Long problemId, String objectFileName, String imageUrl){
        ClimbingProblem problem = getActiveProblem(problemId);
        if (problem == null){
            throw new NotFoundException("Problem with id " + problemId + " does not exist");
        }
        String previousKey = problem.getObjectImageName();
        if (previousKey != null && !previousKey.equals(objectFileName)) {
            cloudStorageManager.deleteStorageObject(previousKey);
        }
        problem.setObjectImageName(objectFileName);
        problem.setProblemImageUrl(imageUrl);
        climbingProblemRepository.save(problem);
    }

    /**
     * Clears persisted climbing problem image metadata.
     *
     * @param problem active problem entity to update
     */
    public void removeProblemImage(ClimbingProblem problem){
        problem.setProblemImageUrl(null);
        problem.setObjectImageName(null);
        climbingProblemRepository.save(problem);
    }

    private void removeArchiveImage(ClimbingProblem problem){
        cloudStorageManager.deleteStorageObject(problem.getObjectImageName());
        problem.setObjectImageName(null);
        problem.setProblemImageUrl(null);
        climbingProblemRepository.save(problem);
    }

    public ClimbingProblem updateProblem(Long problemId, ClimbingProblemCreationRequest update){
        ClimbingProblem problem = getActiveProblem(problemId);
        if (problem == null){
            throw new NotFoundException("Problem not found or no longer active.");
        }
        problem.setHoldColor(update.holdColor());
        problem.setProblemInfo(update.info());
        problem.setClimbingGrade(getClimbingGrade(update.assignedGrade()));

        String nextKey = update.objectFileName();
        String nextUrl = update.imageURL();
        if (nextKey == null && nextUrl == null) {
            cloudStorageManager.deleteStorageObject(problem.getObjectImageName());
            problem.setObjectImageName(null);
            problem.setProblemImageUrl(null);
        } else if (nextKey != null && !Objects.equals(problem.getObjectImageName(), nextKey)) {
            cloudStorageManager.deleteStorageObject(problem.getObjectImageName());
            problem.setObjectImageName(nextKey);
            problem.setProblemImageUrl(nextUrl);
        }

        return climbingProblemRepository.save(problem);
    }
}
