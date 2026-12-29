package com.sourajit.generator_schedule.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import com.sourajit.generator_schedule.dto.GeneratorRequest;
import com.sourajit.generator_schedule.dto.GeneratorResponse;
import com.sourajit.generator_schedule.model.FuelType;
import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.repository.GeneratorRepository;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.cache.type=simple")
public class GeneratorServiceCachingTest {
    @MockitoBean
    GeneratorRepository repo;

    @Autowired
    GeneratorService service;

    @Autowired
    CacheManager cacheManager;

    GeneratorRequest req;

    GeneratorResponse resp;

    @BeforeEach
    void clearCache() {
        cacheManager.getCacheNames()
                .forEach(name -> cacheManager.getCache(name).clear());
    }

    @Test
    void findById_hitsRepositoryOnce_whenCalledTwice() {
        Generator g = Generator.of("Unit-1", FuelType.COAL, 100);
        when(repo.findById(1L)).thenReturn(Optional.of(g));

        service.findById(1L);
        service.findById(1L);

        verify(repo, times(1)).findById(1L);
    }

    @Test
    void findById_neverHitsRepository_afterCreate() {
        Generator saved = Generator.of("Unit-21", FuelType.COAL, 800);
        ReflectionTestUtils.setField(saved, "id", 21L);
        when(repo.save(any(Generator.class))).thenReturn(saved);

        GeneratorRequest req = new GeneratorRequest("Unit-21", FuelType.COAL, 800);

        GeneratorResponse created = service.create(req); // @CachePut stores it
        System.out.println("created id = " + created.id());
        System.out.println("cache entry = " + cacheManager.getCache("generators").get(21L));

        GeneratorResponse found = service.findById(created.id()); // should come from cache

        assertThat(found.name()).isEqualTo("Unit-21");
        verify(repo, never()).findById(any());
    }
}
