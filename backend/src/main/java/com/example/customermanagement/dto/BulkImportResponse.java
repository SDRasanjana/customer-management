package com.example.customermanagement.dto;

public class BulkImportResponse {

    private final long processed;
    private final long created;
    private final long updated;
    private final long failed;

    public BulkImportResponse(long processed, long created, long updated, long failed) {
        this.processed = processed;
        this.created = created;
        this.updated = updated;
        this.failed = failed;
    }

    public long getProcessed() {
        return processed;
    }

    public long getCreated() {
        return created;
    }

    public long getUpdated() {
        return updated;
    }

    public long getFailed() {
        return failed;
    }
}
