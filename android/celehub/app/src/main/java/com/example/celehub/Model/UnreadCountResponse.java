package com.example.celehub.Model;

import com.google.gson.annotations.SerializedName;

/** GET /api/notifications/unread-count: { general, class, total, count }. */
public class UnreadCountResponse {
    private long total;
    private long general;

    @SerializedName("class")
    private long classCount;

    private long count;

    public long getTotal() { return total; }
    public long getGeneral() { return general; }
    public long getClassCount() { return classCount; }
    public long getCount() { return count; }
}
