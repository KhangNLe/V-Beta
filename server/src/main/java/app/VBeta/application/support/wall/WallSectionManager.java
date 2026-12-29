package app.VBeta.application.support.wall;

import app.VBeta.api.error.NotFoundException;
import app.VBeta.api.dto.walls.WallSectionCreationRequest;
import app.VBeta.application.support.cloud.CloudStorageManager;
import app.VBeta.domain.model.climb.WallSection;
import app.VBeta.repository.WallSectionRepository;
import com.google.common.base.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.List;

/**
 * {@code WallSectionManager} encapsulates persistence and validation rules for
 * {@link WallSection} entities.
 * <p>
 * It serves as the write/read boundary for wall section operations used by higher-level
 * application services.
 */
@Service
@Transactional
public class WallSectionManager {
    private final WallSectionRepository wallSectionRepository;
    private final CloudStorageManager cloudStorageManager;

    /**
     * Constructs a new {@code WallSectionManager} with wall section repository access.
     *
     * @param wallSectionRepository repository for wall section entities
     */
    public WallSectionManager(WallSectionRepository wallSectionRepository,
                              CloudStorageManager cloudStorageManager) {
        this.wallSectionRepository = wallSectionRepository;
        this.cloudStorageManager =  cloudStorageManager;
    }

    /**
     * Finds a wall section by ID or throws when not found.
     *
     * @param wallSectionId wall section identifier
     * @return matching wall section
     */
    public WallSection findWallSection(Long wallSectionId){
        Optional<WallSection> result = wallSectionRepository.findById(wallSectionId);
        if (result.isEmpty()){
            throw new NotFoundException(String.format("Wall Section with id %d does not exist.", wallSectionId));
        }
        return result.get();
    }

    /**
     * Returns all configured wall sections.
     *
     * @return list of wall sections
     */
    public List<WallSection> getWallSections(){
        return wallSectionRepository.findAll();
    }

    /**
     * Creates and persists a wall section from request data.
     *
     * @param request wall section creation payload
     * @return persisted wall section
     */
    public WallSection createNewWallSection(WallSectionCreationRequest request){
        WallSection section = new WallSection();
        section.setWallInfo(request.wallSectionInfo());
        section.setWallSectionName(request.wallSectionName());
        section.setImageObjectName(request.objectFileName());
        section.setWallImageUrl(request.imageURL());
        return wallSectionRepository.save(section);
    }

    /**
     * Removes a wall section by identifier.
     *
     * @param wallSectionId wall section identifier
     */
    public void removeWallSection(Long wallSectionId){
        WallSection section = findWallSection(wallSectionId);
        cloudStorageManager.deleteStorageObject(section.getImageObjectName());
        wallSectionRepository.deleteById(wallSectionId);
    }

    /**
     * Persists wall section image metadata after a successful client upload.
     *
     * @param wallSectionId wall section identifier
     * @param objectFileName GCS object key
     * @param imageUrl public display URL
     */
    public void updateWallImage(Long wallSectionId, String objectFileName, String imageUrl){
        WallSection section = findWallSection(wallSectionId);
        String previousKey = section.getImageObjectName();
        if (previousKey != null && !previousKey.equals(objectFileName)) {
            cloudStorageManager.deleteStorageObject(previousKey);
        }
        section.setImageObjectName(objectFileName);
        section.setWallImageUrl(imageUrl);
        wallSectionRepository.save(section);
    }

    /**
     * Clears persisted wall section image metadata.
     *
     * @param wall wall section entity to update
     */
    public void removeWallImage(WallSection wall){

        wall.setWallImageUrl(null);
        wall.setImageObjectName(null);
        wallSectionRepository.save(wall);
    }

    public WallSection updateWallSection(Long wallSectionId, WallSectionCreationRequest update){
        WallSection wall = findWallSection(wallSectionId);
        wall.setWallInfo(update.wallSectionInfo());
        wall.setWallSectionName(update.wallSectionName());

        String nextKey = update.objectFileName();
        String nextUrl = update.imageURL();

        if (nextKey == null && nextUrl == null) {
            cloudStorageManager.deleteStorageObject(wall.getImageObjectName());
            wall.setImageObjectName(null);
            wall.setWallImageUrl(null);
        } else if (nextKey != null && !Objects.equal(wall.getImageObjectName(), nextKey)) {
            cloudStorageManager.deleteStorageObject(wall.getImageObjectName());
            wall.setImageObjectName(nextKey);
            wall.setWallImageUrl(nextUrl);
        }

        return wallSectionRepository.save(wall);
    }
}
