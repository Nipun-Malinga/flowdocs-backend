package com.nipun.system.document.branch.exceptions;

public class CollaborativeDocumentException extends RuntimeException {
    public CollaborativeDocumentException() {
        super("This document is collaborative. Edits must go through the collaboration server.");
    }
}
