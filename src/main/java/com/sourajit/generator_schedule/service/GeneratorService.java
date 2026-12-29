package com.sourajit.generator_schedule.service;

import java.util.List;
import java.util.Optional;

import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sourajit.generator_schedule.dto.GeneratorRequest;
import com.sourajit.generator_schedule.dto.GeneratorResponse;
import com.sourajit.generator_schedule.exception.GeneratorNotFoundException;
import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.repository.GeneratorRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor

@Transactional(readOnly = true)
public class GeneratorService {
    private final GeneratorRepository generatorRepository;

    @CachePut(cacheNames = "generators", key = "#result.id()")
    @Transactional
    public GeneratorResponse create(GeneratorRequest req) {
        // Receive a GeneratorRequest.
        // and Convert the request into a Generator entity.
        Generator g = Generator.of(req.name(),
                req.fuelType(),
                req.capacityMw());

        // Save the entity using GeneratorRepository
        Generator savedGenerator = generatorRepository.save(g);

        // Convert the saved entity into GeneratorResponse.
        GeneratorResponse resp = toResponse(savedGenerator);

        // Return the response
        return resp;

    }

    // Method to convert Generator to GeneratorResponse
    private GeneratorResponse toResponse(Generator generator) {
        return new GeneratorResponse(
                generator.getId(),
                generator.getName(),
                generator.getFuelType(),
                generator.getCapacityMw());
    }

    public List<GeneratorResponse> findAll() {
        // Get Generator List
        List<Generator> genList = generatorRepository.findAll();

        // Convert each Generator to GeneratorResponse;
        List<GeneratorResponse> genListResp = genList.stream()
                .map(this::toResponse)
                .toList();
        // Return Generator List Response
        return genListResp;

    }

    @Cacheable(cacheNames = "generators", key = "#id")
    public GeneratorResponse findById(Long id) {
        // Create Optional value if method returns null
        Optional<Generator> genFound = generatorRepository.findById(id);

        // Get Generator or throw error if not found
        Generator gen = genFound
                .orElseThrow(() -> new GeneratorNotFoundException("Generator not found with id: " + id));

        // Return GeneratorResponse
        return toResponse(gen);
    }

    @Transactional
    public GeneratorResponse updateById(Long id, GeneratorRequest genReq) {
        Generator gen = generatorRepository.findById(id)
                .orElseThrow(() -> new GeneratorNotFoundException(
                        "Generator not found with id: " + id));
        gen.setName(genReq.name());
        gen.setFuelType(genReq.fuelType());
        gen.setCapacityMw(genReq.capacityMw());

        return toResponse(gen);
    }

    @Transactional
    public void deleteById(Long id) {

        Generator generator = generatorRepository.findById(id)
                .orElseThrow(() -> new GeneratorNotFoundException(
                        "Generator not found with id: " + id));

        generatorRepository.delete(generator);
    }
}
