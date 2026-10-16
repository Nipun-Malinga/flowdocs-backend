package com.nipun.system.document.diff;

import com.nipun.system.document.diff.exceptions.PatchFailedException;
import lombok.extern.slf4j.Slf4j;
import org.bitbucket.cowwoc.diffmatchpatch.DiffMatchPatch;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class DiffServiceImpl implements DiffService {

    private final DiffMatchPatch dmp = new DiffMatchPatch();

    @Override
    public List<DiffRow> getDiffs(String baseVersionContent, String compareVersionContent) {
        log.debug("Document operation started: operation=getDiffs");
        if (baseVersionContent == null || compareVersionContent == null) {
            log.warn("Document operation rejected: operation=getDiffs, reason=IllegalArgumentException");
            throw new IllegalArgumentException("Document contents cannot be null");
        }

        var diffs = dmp.diffMain(baseVersionContent, compareVersionContent);

        dmp.diffCleanupSemantic(diffs);
        log.debug("Document diff calculated: diffCount={}", diffs.size());

        return diffs.stream()
                .map(diff -> new DiffRow(diff.operation.toString(), diff.text))
                .toList();
    }

    @Override
    public String patchDocument(String originalDoc, String updatedDoc) {
        log.debug("Document operation started: operation=patchDocument");
        if (originalDoc == null || updatedDoc == null) {
            log.warn("Document operation rejected: operation=patchDocument, reason=IllegalArgumentException");
            throw new IllegalArgumentException("Document contents cannot be null");
        }

        var patches = dmp.patchMake(originalDoc, updatedDoc);
        var patchResults = dmp.patchApply(patches, originalDoc);

        if (isPatchSuccess(patchResults)) {
            log.debug("Document patch applied successfully");
            return (String) patchResults[0];
        }

        log.warn("Document patch failed: not all patches applied successfully");
        throw new PatchFailedException("Not all patches applied successfully");
    }

    private boolean isPatchSuccess(Object[] patchResults) {
        boolean patchSuccesses = true;

        for (var applied : (boolean[]) patchResults[1]) {
            patchSuccesses = applied;
        }

        return patchSuccesses;
    }
}
