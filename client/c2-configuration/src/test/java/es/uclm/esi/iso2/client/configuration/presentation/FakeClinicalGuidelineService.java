package es.uclm.esi.iso2.client.configuration.presentation;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineAdminService;
import es.uclm.esi.iso2.common.shared.ValidationException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Test double combining {@link FakeSystemParameterService} and {@link IClinicalGuidelineAdminService} for the C2 1.1.4
 * clinical guideline tests (#300).
 */
class FakeClinicalGuidelineService extends FakeSystemParameterService implements IClinicalGuidelineAdminService {
    private final Map<String, String> guidelines = new LinkedHashMap<>();
    private boolean denyGuidelineReads;
    private boolean denyGuidelineSaves;
    private List<String> nextGuidelineReadErrors;
    private List<String> nextGuidelineSaveErrors;
    private int guidelineSaves;
    private String lastSavedGuidelineId;
    private String lastSavedGuideline;

    /** Seeds a clinical guideline directly without counting as a save call. */
    void putGuideline(String testTypeId, String text) {
        guidelines.put(testTypeId, text);
    }

    /** Denies all subsequent clinical guideline reads. */
    void denyGuidelineRead() {
        denyGuidelineReads = true;
    }

    /** Denies all subsequent clinical guideline saves. */
    void denyGuidelineSave() {
        denyGuidelineSaves = true;
    }

    /** Rejects the next clinical guideline read with the given validation errors. */
    void rejectNextGuidelineRead(String... errors) {
        nextGuidelineReadErrors = List.of(errors);
    }

    /** Rejects the next clinical guideline save with the given validation errors. */
    void rejectNextGuidelineSave(String... errors) {
        nextGuidelineSaveErrors = List.of(errors);
    }

    /** Returns how many clinical guideline save calls succeeded. */
    int guidelineSaves() {
        return guidelineSaves;
    }

    /** Returns the last test type id whose clinical guideline was saved. */
    String lastSavedGuidelineId() {
        return lastSavedGuidelineId;
    }

    /** Returns the last clinical guideline text that was saved (after stripping). */
    String lastSavedGuideline() {
        return lastSavedGuideline;
    }

    @Override
    public Optional<String> getClinicalGuidelineForAdmin(String requester, String testTypeId)
            throws AccessDeniedException, ValidationException {
        if (denyGuidelineReads) {
            throw new AccessDeniedException(requester);
        }
        if (nextGuidelineReadErrors != null) {
            List<String> errors = nextGuidelineReadErrors;
            nextGuidelineReadErrors = null;
            throw new ValidationException(errors);
        }
        return Optional.ofNullable(guidelines.get(testTypeId)).filter(text -> !text.isBlank());
    }

    @Override
    public Optional<String> saveClinicalGuideline(String requester, String testTypeId, String guideline)
            throws AccessDeniedException, ValidationException {
        if (denyGuidelineSaves) {
            throw new AccessDeniedException(requester);
        }
        if (nextGuidelineSaveErrors != null) {
            List<String> errors = nextGuidelineSaveErrors;
            nextGuidelineSaveErrors = null;
            throw new ValidationException(errors);
        }
        String text = guideline == null ? "" : guideline.strip();
        if (text.isEmpty()) {
            guidelines.remove(testTypeId);
        } else {
            guidelines.put(testTypeId, text);
        }
        guidelineSaves++;
        lastSavedGuidelineId = testTypeId;
        lastSavedGuideline = text;
        return text.isEmpty() ? Optional.empty() : Optional.of(text);
    }
}
