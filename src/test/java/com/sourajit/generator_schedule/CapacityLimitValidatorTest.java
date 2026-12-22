package com.sourajit.generator_schedule;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import com.sourajit.generator_schedule.model.FuelType;
import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.model.Schedule;
import com.sourajit.generator_schedule.validator.CapacityLimitValidator;

public class CapacityLimitValidatorTest {
    private final CapacityLimitValidator validator = new CapacityLimitValidator();
    private final Generator generator = Generator.of("Unit", FuelType.COAL, 100);

    @ParameterizedTest(name = "{0} MW -> valid={1}")
    @CsvSource({
            "50, true",
            "100, true",
            "100.1, false"
    })
    void isScheduledValidWhenComparedWithCapacity(double scheduleMw, boolean expected) {
        Schedule schedule = new Schedule();
        schedule.setScheduledMw(scheduleMw);

        boolean result = validator.isValid(schedule, generator);

        assertEquals(expected, result);
    }

    // // test 2: exactly 100 MW -> true (the boundary)

    // @Test
    // void isValid_returnsTrue_whenScheduledEqualsCapacity() {
    // Schedule schedule = new Schedule();
    // schedule.setScheduledMw(100);

    // boolean result = validator.isValid(schedule, generator);

    // assertThat(result).isTrue();
    // }

    // // test 3: 100.1 MW -> false
    // @Test
    // void isValid_returnsFalse_whenScheduledExceedsCapacity() {
    // Schedule schedule = new Schedule();
    // schedule.setScheduledMw(100.1);

    // boolean result = validator.isValid(schedule, generator);

    // assertThat(result).isFalse();
    // }
}
