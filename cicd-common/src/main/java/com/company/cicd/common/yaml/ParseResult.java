package com.company.cicd.common.yaml;

/**
 * Generic wrapper class to hold either a successfully parsed object or null if parsing failed.
 * This class provides a clean way to handle parsing results without exceptions.
 *
 * @param <T> the type of the parsed object
 */
public class ParseResult<T> {
    
    private final T result;
    private final boolean success;
    
    /**
     * Constructor for successful parsing.
     *
     * @param result the successfully parsed object
     */
    public ParseResult(T result) {
        this.result = result;
        this.success = true;
    }
    
    /**
     * Constructor for failed parsing.
     */
    public ParseResult() {
        this.result = null;
        this.success = false;
    }
    
    /**
     * Gets the parsed result.
     *
     * @return the parsed object, or null if parsing failed
     */
    public T getResult() {
        return result;
    }
    
    /**
     * Gets the parsed result or throws an exception if parsing failed.
     *
     * @return the parsed object
     * @throws IllegalStateException if parsing failed
     */
    public T getResultOrThrow() {
        if (!success) {
            throw new IllegalStateException("Parsing failed");
        }
        return result;
    }
    
    /**
     * Checks if parsing was successful.
     *
     * @return true if successful, false otherwise
     */
    public boolean isSuccess() {
        return success;
    }
    
    /**
     * Checks if parsing failed.
     *
     * @return true if failed, false otherwise
     */
    public boolean isFailure() {
        return !success;
    }
    
    @Override
    public String toString() {
        if (success) {
            return "ParseResult{success=true, result=" + result + "}";
        } else {
            return "ParseResult{success=false}";
        }
    }
}