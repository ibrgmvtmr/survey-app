package com.surveyapp.exception;

public class DuplicateSubmissionException extends RuntimeException {

    public DuplicateSubmissionException() {
        super("You have already submitted this survey");
    }
}
