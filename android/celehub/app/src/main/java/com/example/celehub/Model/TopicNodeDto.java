package com.example.celehub.Model;

import java.util.Collections;
import java.util.List;

public class TopicNodeDto {
    private Long id;
    private Long parentId;
    private String level;
    private String code;
    private String name;
    private int orderIndex;
    private String status;
    private Long createdById;
    private List<TopicNodeDto> children;

    public Long getId() { return id; }
    public Long getParentId() { return parentId; }
    public String getLevel() { return level; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public int getOrderIndex() { return orderIndex; }
    public String getStatus() { return status; }
    public Long getCreatedById() { return createdById; }
    public List<TopicNodeDto> getChildren() {
        return children != null ? children : Collections.emptyList();
    }
}
