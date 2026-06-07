package com.example.configgen.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("projects")
public class Project {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String name;
    private String params; // JSON
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
