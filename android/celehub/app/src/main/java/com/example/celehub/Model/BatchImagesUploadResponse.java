package com.example.celehub.Model;

import java.util.List;

public class BatchImagesUploadResponse {
    private int matched;
    private List<String> unmatchedUploaded;
    private List<String> stillMissing;

    public int getMatched() { return matched; }
    public List<String> getUnmatchedUploaded() { return unmatchedUploaded; }
    public List<String> getStillMissing() { return stillMissing; }
}
