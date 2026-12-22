package com.sourajit.generator_schedule.repository;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import com.sourajit.generator_schedule.model.FuelType;
import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.model.Schedule;

@DataJpaTest
class GeneratorRepositoryTest {
    @Autowired
    GeneratorRepository repo;
    @Autowired
    TestEntityManager em;

    @Test
    void findByFuelType_returnsOnlyMatchingGenerators() {
        // Arrange
        repo.save(Generator.of("Hydro-1", FuelType.HYDRO, 200));
        repo.save(Generator.of("Coal-1", FuelType.COAL, 800));
        em.flush(); // send the inserts to the database
        em.clear(); // empty the cache, so the next query really hits the database

        // Act
        List<Generator> result = repo.findByFuelType(FuelType.COAL);

        saveGeneratorsWithAndWithoutSchedules();

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Coal-1");
    }

    @Test
    void findAllWithSchedules_returnsOnlyScheduled() {
        saveGeneratorsWithAndWithoutSchedules();

        // Act
        List<Generator> result = repo.findAllWithSchedules();
        // Assert
        assertThat(result).extracting(Generator::getName)
                .containsExactly("Unit-A");

    }

    @Test
    void findAllWithGraph_keepsGeneratorsWithoutSchedules() {
        saveGeneratorsWithAndWithoutSchedules();

        List<Generator> result = repo.findAllWithGraph();

        assertThat(result).extracting(Generator::getName)
                .containsExactlyInAnyOrder("Unit-A", "Unit-B");
    }

    // helper: saves data only, no assertions
    private void saveGeneratorsWithAndWithoutSchedules() {
        Generator withSchedules = Generator.of("Unit-A", FuelType.COAL, 200);

        Schedule s1 = new Schedule();
        s1.setScheduleDate(LocalDate.of(2026, 11, 17));
        s1.setScheduledMw(50);
        withSchedules.addSchedule(s1);

        Schedule s2 = new Schedule();
        s2.setScheduleDate(LocalDate.of(2026, 11, 18));
        s2.setScheduledMw(60);
        withSchedules.addSchedule(s2);

        Generator withoutSchedules = Generator.of("Unit-B", FuelType.COAL, 200);

        repo.save(withSchedules);
        repo.save(withoutSchedules);
        em.flush();
        em.clear();

    }

    // lazy loading
    @Test
    void findById_doesNotLoadSchedulesEagerly() {
        saveGeneratorsWithAndWithoutSchedules();
        Long id = repo.findByFuelType(FuelType.COAL).get(0).getId();
        em.clear();

        Generator g = repo.findById(id).get();

        assertThat(Hibernate.isInitialized(g.getSchedules())).isFalse();
    }

}