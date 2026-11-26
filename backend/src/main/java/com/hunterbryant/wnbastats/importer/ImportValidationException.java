package com.hunterbryant.wnbastats.importer;

import com.hunterbryant.wnbastats.common.csv.ValidationErrors;

/** Input files failed validation; nothing was written. Carries every problem found. */
public class ImportValidationException extends RuntimeException {

    private static final int MAX_LISTED = 50;

    private final ValidationErrors errors;

    public ImportValidationException(String scope, ValidationErrors errors) {
        super(scope + " failed validation with " + errors.size() + " problem(s):"
                + System.lineSeparator() + errors.summary(MAX_LISTED));
        this.errors = errors;
    }

    public ValidationErrors getErrors() {
        return errors;
    }
}
