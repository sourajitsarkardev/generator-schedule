package com.sourajit.generator_schedule.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import com.sourajit.generator_schedule.dto.GeneratorRequest;
import com.sourajit.generator_schedule.dto.GeneratorResponse;
import com.sourajit.generator_schedule.exception.GeneratorNotFoundException;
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

    @BeforeEach
    void clearCache() {
        cacheManager.getCacheNames().forEach(name -> {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        });
    }

    // Test:1
    @Test
    void findById_hitsRepositoryOnce_whenCalledTwice() {
        Generator g = Generator.of("Unit-1", FuelType.COAL, 100);
        Long id = 1L;
        when(repo.findById(id)).thenReturn(Optional.of(g));

        service.findById(id);
        service.findById(id);

        verify(repo, times(1)).findById(id);
    }

    // Test:2
    @Test
    void findById_neverHitsRepository_afterCreate() {
        Generator saved = Generator.of("Unit-21", FuelType.COAL, 800);
        ReflectionTestUtils.setField(saved, "id", 21L);
        when(repo.save(any(Generator.class))).thenReturn(saved);

        GeneratorRequest req = new GeneratorRequest("Unit-21", FuelType.COAL, 800);

        // stored in the cache after commit
        GeneratorResponse created = service.create(req);

        // should come from cache
        GeneratorResponse found = service.findById(created.id());

        assertThat(found.name()).isEqualTo("Unit-21");
        verify(repo, never()).findById(any());
    }

    // Test:3
    @Test
    void update_refreshesCachedEntry() {

        // new Generator created
        Generator saved = Generator.of("Unit-11", FuelType.WIND, 8);
        ReflectionTestUtils.setField(saved, "id", 11L);
        when(repo.save(any(Generator.class))).thenReturn(saved);

        // stored in the cache after commit
        GeneratorResponse created = service.create(new GeneratorRequest("Unit-11", FuelType.WIND, 8));

        // from the service response
        Long id = created.id();

        when(repo.findById(id)).thenReturn(Optional.of(saved));
        assertThat(service.findById(id).capacityMw()).isEqualTo(8); // cache hit

        // Update newly created Generator
        service.updateById(id, new GeneratorRequest("Unit-11", FuelType.WIND, 18));
        assertThat(service.findById(id).capacityMw()).isEqualTo(18);

        // Check only one time findById method executed for the update's own lookup
        verify(repo, times(1)).findById(id);

    }

    // Test:4
    @Test
    void update_invalidRequest_keepsOldCachedValue() {
        Generator entity = Generator.of("Unit-11", FuelType.HYDRO, 200);
        ReflectionTestUtils.setField(entity, "id", 11L);
        when(repo.findById(11L)).thenReturn(Optional.of(entity));

        service.findById(11L); // fills the cache

        assertThatThrownBy(() -> service.updateById(11L,
                new GeneratorRequest("Unit-11", FuelType.HYDRO, 900)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot exceed");

        assertThat(service.findById(11L).capacityMw()).isEqualTo(200); // still the old value
        assertThat(entity.getCapacityMw()).isEqualTo(200); // entity not half-updated
    }

    // Test:5
    @Test
    void delete_evictsCachedEntry() {
        Generator g = Generator.of("Unit-11", FuelType.WIND, 8);
        Long id = 11L;
        ReflectionTestUtils.setField(g, "id", id);

        when(repo.findById(id)).thenReturn(Optional.of(g));

        // repo call 1: fills the cache
        service.findById(id);

        // repo call 2: the delete's own lookup, then evicts
        service.deleteById(id);

        // the database no longer has it
        when(repo.findById(id)).thenReturn(Optional.empty());

        // repo call 3: cache miss after eviction
        assertThatThrownBy(() -> service.findById(id))
                .isInstanceOf(GeneratorNotFoundException.class);

        verify(repo, times(3)).findById(id);

    }

    // Test:6
    @Test
    void delete_unknownId_keepsOtherCachedEntries() {
        Long otherId = 31L;
        Generator g = Generator.of("Unit-31", FuelType.WIND, 55);
        ReflectionTestUtils.setField(g, "id", otherId);
        // 1. cache an unrelated generator (id 31)
        // repo call
        when(repo.findById(otherId)).thenReturn(Optional.of(g));

        // saved in cache
        service.findById(otherId);

        // 2. delete an id that does not exist
        Long missingId = 11L;

        when(repo.findById(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.deleteById(missingId)).isInstanceOf(GeneratorNotFoundException.class);

        // 3. entry 31 is still served from the cache
        service.findById(otherId);

        // still only the first call
        verify(repo, times(1)).findById(otherId);
    }

    // Test:7
    @Test
    void findAll_hitsRepositoryOnce_whenCalledTwice() {
        Generator g1 = Generator.of("Unit-1", FuelType.COAL, 980);
        Generator g2 = Generator.of("Unit-2", FuelType.SOLAR, 200);
        Generator g3 = Generator.of("Unit-3", FuelType.WIND, 100);

        List<Generator> genList = new ArrayList<>();

        genList.add(g1);
        genList.add(g2);
        genList.add(g3);
        when(repo.findAll()).thenReturn(genList);

        service.findAll();
        service.findAll();

        verify(repo, times(1)).findAll();

    }

    // Test:8
    @Test
    void findAll_hitsRepositoryAgain_afterCreate() {
        Generator g1 = Generator.of("Unit-1", FuelType.COAL, 980);
        Generator g2 = Generator.of("Unit-2", FuelType.SOLAR, 200);
        Generator g3 = Generator.of("Unit-3", FuelType.WIND, 100);

        ReflectionTestUtils.setField(g1, "id", 1L);
        ReflectionTestUtils.setField(g2, "id", 2L);
        ReflectionTestUtils.setField(g3, "id", 3L);

        when(repo.findAll()).thenReturn(List.of(g1, g2, g3));

        Generator saved = Generator.of("Unit-31", FuelType.WIND, 118);
        ReflectionTestUtils.setField(saved, "id", 31L);
        when(repo.save(any(Generator.class))).thenReturn(saved);

        // call 1, fills the list cache
        service.findAll();

        // evict the list
        service.create(new GeneratorRequest("Unit-31", FuelType.WIND, 118));

        // call 2, cache miss after eviction
        service.findAll();

        verify(repo, times(2)).findAll();

    }

    // Test:9
    @Test
    void findAll_hitsRepositoryAgain_afterUpdate() {
        Generator g1 = Generator.of("Unit-1", FuelType.COAL, 980);
        Generator g2 = Generator.of("Unit-2", FuelType.SOLAR, 200);
        Generator g3 = Generator.of("Unit-3", FuelType.WIND, 100);

        ReflectionTestUtils.setField(g1, "id", 1L);
        ReflectionTestUtils.setField(g2, "id", 2L);
        ReflectionTestUtils.setField(g3, "id", 3L);

        when(repo.findAll()).thenReturn(List.of(g1, g2, g3));
        when(repo.findById(3L)).thenReturn(Optional.of(g3));
        when(repo.save(any(Generator.class))).thenAnswer(inv -> inv.getArgument(0));

        // call 1, fills the list cache
        service.findAll();

        // evict the list
        service.updateById(3L, new GeneratorRequest("Unit-3", FuelType.WIND, 118));

        // call 2, cache miss after eviction
        service.findAll();

        verify(repo, times(2)).findAll();

    }

    // Test:10
    @Test
    void findAll_hitsRepositoryAgain_afterDelete() {
        Generator g1 = Generator.of("Unit-1", FuelType.COAL, 980);
        Generator g2 = Generator.of("Unit-2", FuelType.SOLAR, 200);
        Generator g3 = Generator.of("Unit-3", FuelType.WIND, 100);

        ReflectionTestUtils.setField(g1, "id", 1L);
        ReflectionTestUtils.setField(g2, "id", 2L);
        ReflectionTestUtils.setField(g3, "id", 3L);

        when(repo.findAll()).thenReturn(List.of(g1, g2, g3));
        when(repo.findById(3L)).thenReturn(Optional.of(g3));
        doNothing().when(repo).delete(g3);

        // call 1, fills the list cache
        service.findAll();

        // evict the list
        service.deleteById(3L);

        // call 2, cache miss after eviction
        service.findAll();

        verify(repo, times(2)).findAll();
        verify(repo).delete(g3);

    }

    // Test:11
    @Test
    void update_whenSaveFails_keepsOldCachedValue() {
        Generator gen = Generator.of("Unit-11", FuelType.WIND, 8);
        ReflectionTestUtils.setField(gen, "id", 11L);
        when(repo.findById(11L)).thenReturn(Optional.of(gen));

        service.findById(11L); // caches capacity 8

        assertThat(cacheManager.getCache("generators").get(11L)).isNotNull();

        when(repo.save(any(Generator.class))).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> service.updateById(
                11L, new GeneratorRequest("Unit-11", FuelType.WIND, 18)))
                .isInstanceOf(RuntimeException.class);

        // cache unchanged
        assertThat(service.findById(11L).capacityMw()).isEqualTo(8); 
    }

}
