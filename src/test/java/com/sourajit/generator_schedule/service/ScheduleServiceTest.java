package com.sourajit.generator_schedule.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sourajit.generator_schedule.model.FuelType;
import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.model.Schedule;
import com.sourajit.generator_schedule.validator.ScheduleValidator;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock
    private ScheduleValidator first;

    @Mock
    private ScheduleValidator second;

    private ScheduleService service;
    private final Generator generator = Generator.of("Unit", FuelType.COAL, 100);
    private final Schedule schedule = new Schedule();

    @BeforeEach
    void setUp() {
        service = new ScheduleService(List.of(first, second));
    }

    @Test
    void isValid_returnsTrue_whenAllValidatorsPass() {
        when(first.isValid(any(), any())).thenReturn(true);
        when(second.isValid(any(), any())).thenReturn(true);

        assertThat(service.checkValidSchedules(schedule, generator)).isTrue();
    }

    // test 2: first true, second false -> false
    @Test
    void isValid_returnsFalse_whenFirstPassSecondFail() {
        when(first.isValid(any(), any())).thenReturn(true);
        when(second.isValid(any(), any())).thenReturn(false);

        assertThat(service.checkValidSchedules(schedule, generator)).isFalse();
    }

    // test 3: first false -> false, and verify(second, never()).isValid(any(),
    // any())
    @Test
    void isValid_returnsFalse_whenFirstFail() {
        when(first.isValid(any(), any())).thenReturn(false);
        assertThat(service.checkValidSchedules(schedule, generator)).isFalse();
        verify(second, never()).isValid(any(), any());
    }

    // test 4: new ScheduleService(List.of()) -> true
    @Test
    void isValid_returnsTrue_whenBlank() {
        ScheduleService empty = new ScheduleService(List.of());
        assertThat(empty.checkValidSchedules(schedule, generator)).isTrue();
    }
}
