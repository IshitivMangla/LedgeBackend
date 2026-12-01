package com.ledge.security.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "permissions")
public class Permission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String code;

    @Column(name = "module_name", nullable = false, length = 64)
    private String moduleName;

    @Column(name = "action_name", nullable = false, length = 64)
    private String actionName;

    @Column(length = 255)
    private String description;

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getModuleName() { return moduleName; }
    public String getActionName() { return actionName; }
    public String getDescription() { return description; }
}
