package com.abhaynaik.taskapi;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

/**
 * In-memory store. Each Fargate task keeps its own copy, which is fine for a
 * demo of the delivery pipeline; swap in Spring Data JPA + RDS for shared state.
 */
@Service
public class TaskService {

    private final Map<Long, Task> tasks = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public List<Task> findAll() {
        return tasks.values().stream().sorted(Comparator.comparingLong(Task::id)).toList();
    }

    public Task findById(long id) {
        Task task = tasks.get(id);
        if (task == null) {
            throw new TaskNotFoundException(id);
        }
        return task;
    }

    public Task create(TaskRequest request) {
        long id = sequence.incrementAndGet();
        Task task = new Task(id, request.title().trim(), request.description(), Task.TaskStatus.TODO, Instant.now());
        tasks.put(id, task);
        return task;
    }

    public Task updateStatus(long id, Task.TaskStatus status) {
        Task updated = findById(id).withStatus(status);
        tasks.put(id, updated);
        return updated;
    }

    public void delete(long id) {
        if (tasks.remove(id) == null) {
            throw new TaskNotFoundException(id);
        }
    }
}
