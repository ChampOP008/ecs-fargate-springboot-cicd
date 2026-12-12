package com.abhaynaik.taskapi;

import java.time.Instant;

public record Task(long id, String title, String description, TaskStatus status, Instant createdAt) {

    public enum TaskStatus { TODO, IN_PROGRESS, DONE }

    public Task withStatus(TaskStatus newStatus) {
        return new Task(id, title, description, newStatus, createdAt);
    }
}
