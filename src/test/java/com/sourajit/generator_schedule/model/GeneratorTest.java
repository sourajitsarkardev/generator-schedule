package com.sourajit.generator_schedule.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

class GeneratorTest {

    // Valid input ("Unit-1", COAL, 100)
    @Test
    void of_createsGenerator_whenInputIsValid() {
        Generator g = Generator.of("Unit-1", FuelType.COAL, 100);

        assertThat(g.getName()).isEqualTo("Unit-1");
        assertThat(g.getFuelType()).isEqualTo(FuelType.COAL);
        assertThat(g.getCapacityMw()).isEqualTo(100);
    }

    // Blank name (" ")
    @Test
    void of_throws_whenNameIsBlank() {
        assertThatThrownBy(() -> Generator.of(" ", FuelType.COAL, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("name");
    }

    // Null fuel type
    @Test
    void of_throws_whenFuelIsNull() {
        assertThatThrownBy(() -> Generator.of("Unit-2 ", null, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Fuel type");
    }

    // Capacity < 0
    @Test
    void of_throws_whenCapacityIsNegative() {
        assertThatThrownBy(() -> Generator.of("Unit-2 ", FuelType.BIOGAS, -10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive");
    }

    // HYDRO at 300
    @Test
    void of_createsGenerator_whenHydroAtLimit() {
        Generator g = Generator.of("Unit-1", FuelType.HYDRO, 300);

        assertThat(g.getName()).isEqualTo("Unit-1");
        assertThat(g.getFuelType()).isEqualTo(FuelType.HYDRO);
        assertThat(g.getCapacityMw()).isEqualTo(300);
    }

    // HYDRO at 300.01 throws
    @Test
    void of_throws_whenHydroBeyondLimit() {
        assertThatThrownBy(() -> Generator.of("Unit-2", FuelType.HYDRO, 300.01))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("HYDRO");
    }

    // SOLAR at your limit passes
    @Test
    void of_createsGenerator_whenSolarAtLimit() {
        Generator g = Generator.of("Unit-3", FuelType.SOLAR, 1000);

        assertThat(g.getName()).isEqualTo("Unit-3");
        assertThat(g.getFuelType()).isEqualTo(FuelType.SOLAR);
        assertThat(g.getCapacityMw()).isEqualTo(1000);
    }

    // SOLAR at your limit + 0.1 throws
    @Test
    void of_throws_whenSolarBeyondLimit() {
        assertThatThrownBy(() -> Generator.of("Unit-2 ", FuelType.SOLAR, 1000.01))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SOLAR");
    }
}
