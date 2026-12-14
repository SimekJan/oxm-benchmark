package cz.cuni.mff.simekjan.application.column;

/**
 * Exception thrown when a column configuration is invalid.
 */
public class ColumnConfigurationException extends IllegalArgumentException {
    public ColumnConfigurationException(String message) {
        super(message);
    }
}
