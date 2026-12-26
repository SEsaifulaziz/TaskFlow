package com.devsaif.task.management.entity;


public enum ProjectRole {
    OWNER,
    ADMIN,
    MEMBER;

    public boolean isOwner() {
        return this == OWNER;
    }

    // Owner and admin can rename the project and manage its members.
    public boolean canManageProject() {
        return this == OWNER || this == ADMIN;
    }
}
