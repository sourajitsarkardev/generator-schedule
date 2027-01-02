package com.sourajit.generator_schedule.service;

import java.util.List;
import java.util.Optional;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sourajit.generator_schedule.config.CacheAfterCommit;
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
    private final CacheAfterCommit cacheAfterCommit;

    // @Caching(put = @CachePut(cacheNames = "generators", key = "#result.id()"),
    // evict = @CacheEvict(cacheNames = "generatorList", allEntries = true))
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

        // cache changes
        cacheAfterCommit.put("generators", resp.id(), resp);
        cacheAfterCommit.evictAll("generatorList");

        // Return the response
        return resp;

    }

    // findAll() safely with allEntries = true
    @Cacheable(cacheNames = "generatorList")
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

    // @Caching(put = @CachePut(cacheNames = "generators", key = "#id"), evict =
    // @CacheEvict(cacheNames = "generatorList", allEntries = true))
    @Transactional
    public GeneratorResponse updateById(Long id, GeneratorRequest genReq) {
        Generator gen = generatorRepository.findById(id)
                .orElseThrow(() -> new GeneratorNotFoundException(
                        "Generator not found with id: " + id));
        gen.update(genReq.name(), genReq.fuelType(), genReq.capacityMw());

        // Save the updated entity using GeneratorRepository
        Generator updGenerator = generatorRepository.save(gen);

        GeneratorResponse resp = toResponse(updGenerator);

        // cache changes
        cacheAfterCommit.put("generators", id, resp);
        cacheAfterCommit.evictAll("generatorList");

        // Return the response
        return resp;
    }

    // @Caching(evict = {
    // @CacheEvict(cacheNames = "generators", key = "#id"),
    // @CacheEvict(cacheNames = "generatorList", allEntries = true)
    // })
    @Transactional
    public void deleteById(Long id) {

        Generator generator = generatorRepository.findById(id)
                .orElseThrow(() -> new GeneratorNotFoundException(
                        "Generator not found with id: " + id));

        generatorRepository.delete(generator);

        // cache changes
        cacheAfterCommit.evict("generators", id);
        cacheAfterCommit.evictAll("generatorList");
    }

    // Method to convert Generator to GeneratorResponse
    private GeneratorResponse toResponse(Generator generator) {
        return new GeneratorResponse(
                generator.getId(),
                generator.getName(),
                generator.getFuelType(),
                generator.getCapacityMw());
    }
}
