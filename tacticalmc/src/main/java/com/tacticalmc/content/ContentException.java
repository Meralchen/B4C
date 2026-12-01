package com.tacticalmc.content;

/** A content sync failed: the network, the response or the body was unusable. */
public class ContentException extends Exception {
    public ContentException(String message) {
        super(message);
    }

    public ContentException(String message, Throwable cause) {
        super(message, cause);
    }
}
