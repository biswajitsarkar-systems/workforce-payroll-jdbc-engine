package io.github.biswajitsarkarsystems.workforce.model.report;

import java.util.List;

public record BatchIngestResult(
        int totalSubmitted,
        int succeeded,
        int failed,
        List<String> failureDetails
) {
}