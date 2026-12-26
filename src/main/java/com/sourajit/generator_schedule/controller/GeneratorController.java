package com.sourajit.generator_schedule.controller;

import com.sourajit.generator_schedule.validator.NonNegativeValidator;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.sourajit.generator_schedule.dto.GeneratorRequest;
import com.sourajit.generator_schedule.dto.GeneratorResponse;
import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.service.GeneratorService;

import jakarta.validation.Valid;

import java.net.URI;
import java.util.List;

import org.springframework.boot.web.server.servlet.context.ServletComponentScan;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@RestController
@RequestMapping("/api/generators")
public class GeneratorController {

    private GeneratorService gs;

    private GeneratorController(GeneratorService gs) {
        this.gs = gs;
    };

    @GetMapping("/get/all")
    public List<GeneratorResponse> getAll() {
        return gs.findAll();
    }

    @GetMapping("/get/{id}")
    public GeneratorResponse getById(@PathVariable Long id) {
        return gs.findById(id);
    }

    @PostMapping("/create")
    public ResponseEntity<GeneratorResponse> create(
            @Valid @RequestBody GeneratorRequest req) {

        GeneratorResponse resp = gs.create(req);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(resp.id())
                .toUri();

        return ResponseEntity
                .created(location)
                .body(resp);
    }

    @PutMapping("/update/{id}")
    public GeneratorResponse update(
            @PathVariable Long id,
            @Valid @RequestBody GeneratorRequest req) {

        return gs.updateById(id, req);
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {

        gs.deleteById(id);

        return ResponseEntity.noContent().build();
    }
}
