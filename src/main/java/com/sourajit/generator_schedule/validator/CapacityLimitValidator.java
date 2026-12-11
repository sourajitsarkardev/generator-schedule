package com.sourajit.generator_schedule.validator;

import org.springframework.stereotype.Component;

import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.model.Schedule;

@Component
public class CapacityLimitValidator implements ScheduleValidator {

    @Override
    public boolean isValid(Schedule schedule, Generator generator) {
        return schedule.getScheduledMw() <= generator.getCapacityMw();
    }
}