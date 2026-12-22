package com.changban.schedule.controller;

import com.changban.schedule.dto.CreateImportantDateRequest;
import com.changban.schedule.dto.ImportantDateView;
import com.changban.schedule.dto.UpdateImportantDateRequest;
import com.changban.schedule.service.ImportantDateService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/important-dates")
public class ImportantDateController {

    private final ImportantDateService importantDateService;

    public ImportantDateController(ImportantDateService importantDateService) {
        this.importantDateService = importantDateService;
    }

    @GetMapping("/{userId}")
    public List<ImportantDateView> list(@PathVariable Long userId) {
        return importantDateService.list(userId);
    }

    @PostMapping
    public ImportantDateView create(@Valid @RequestBody CreateImportantDateRequest req) {
        return importantDateService.create(req);
    }

    @PutMapping("/{id}")
    public ImportantDateView update(@PathVariable Long id, @Valid @RequestBody UpdateImportantDateRequest req) {
        return importantDateService.update(id, req);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        return importantDateService.delete(id);
    }
}
