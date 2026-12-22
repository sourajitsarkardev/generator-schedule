package com.sourajit.generator_schedule;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.sourajit.generator_schedule.model.FuelType;
import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.model.Schedule;
import com.sourajit.generator_schedule.validator.NonNegativeValidator;

public class NonNegativeValidatorTest {
    private final NonNegativeValidator validator = new NonNegativeValidator();
    private final Generator generator = Generator.of("Unit", FuelType.COAL, 100);

    @ParameterizedTest(name = "{0} MW -> valid={1}")
    @CsvSource({
            "50, true",
            "0, true",
            "-0.1, false",
            "-85, false"
    })
    void isScheduleNonNegative(double scheduleMw, boolean expected) {
        Schedule schedule = new Schedule();
        schedule.setScheduledMw(scheduleMw);
        boolean result = validator.isValid(schedule, generator);
        assertEquals(expected, result);
    }
}
