package com.abhaynaik.taskapi;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TaskController {

    private final TaskService service;
    private final String version;

    public TaskController(TaskService service, @Value("${app.version:local}") String version) {
        this.service = service;
        this.version = version;
    }

    /** Lets you see which image (git SHA) is serving traffic after a deploy. */
    @GetMapping("/info")
    public Map<String, String> info() {
        return Map.of("service", "task-api", "version", version);
    }

    @GetMapping("/tasks")
    public List<Task> list() {
        return service.findAll();
    }

    @GetMapping("/tasks/{id}")
    public Task get(@PathVariable long id) {
        return service.findById(id);
    }

    @PostMapping("/tasks")
    public ResponseEntity<Task> create(@Valid @RequestBody TaskRequest request) {
        Task task = service.create(request);
        return ResponseEntity.created(URI.create("/api/tasks/" + task.id())).body(task);
    }

    @PatchMapping("/tasks/{id}")
    public Task updateStatus(@PathVariable long id, @RequestParam Task.TaskStatus status) {
        return service.updateStatus(id, status);
    }

    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
