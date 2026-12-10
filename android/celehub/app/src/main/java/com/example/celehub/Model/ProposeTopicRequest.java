package com.example.celehub.Model;

public class ProposeTopicRequest {
    private Long parentId;
    private String name;

    public ProposeTopicRequest(Long parentId, String name) {
        this.parentId = parentId;
        this.name = name;
    }

    public Long getParentId() { return parentId; }
    public String getName() { return name; }
}
