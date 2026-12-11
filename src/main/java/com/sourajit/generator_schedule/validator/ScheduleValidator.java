package com.sourajit.generator_schedule.validator;

import com.sourajit.generator_schedule.model.Schedule;
import com.sourajit.generator_schedule.model.Generator;

public interface ScheduleValidator {
    boolean isValid(Schedule schedule, Generator generator);
}
