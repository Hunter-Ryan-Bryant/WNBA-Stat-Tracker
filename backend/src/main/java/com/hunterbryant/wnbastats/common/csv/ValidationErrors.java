package com.hunterbryant.wnbastats.common.csv;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** Collects every problem in a batch of files so they can be reported together. */
public final class ValidationErrors {

    private final List<ValidationError> errors = new ArrayList<>();

    public void add(String file, long line, String column, String message) {
        errors.add(new ValidationError(file, line, column, message));
    }

    public void addFileError(String file, String message) {
        add(file, 0, null, message);
    }

    public boolean isEmpty() {
        return errors.isEmpty();
    }

    public int size() {
        return errors.size();
    }

    public List<ValidationError> asList() {
        return Collections.unmodifiableList(errors);
    }

    /** One error per line, capped so a badly broken file doesn't flood the log. */
    public String summary(int maxErrors) {
        String listed = errors.stream().limit(maxErrors).map(ValidationError::toString)
                .collect(Collectors.joining(System.lineSeparator() + "  ", "  ", ""));
        int hidden = errors.size() - maxErrors;
        return hidden > 0 ? listed + System.lineSeparator() + "  ... and " + hidden + " more" : listed;
    }

    @Override
    public String toString() {
        return summary(Integer.MAX_VALUE);
    }
}
