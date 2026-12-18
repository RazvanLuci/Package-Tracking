package ro.scd.packagetracking.exception;

/** The request is valid but not allowed in the current state of the data (HTTP 409). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
