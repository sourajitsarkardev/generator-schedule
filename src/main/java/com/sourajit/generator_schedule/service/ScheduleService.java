package com.sourajit.generator_schedule.service;

import com.sourajit.generator_schedule.validator.ScheduleValidator;
import java.util.List;

import org.springframework.stereotype.Service;

import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.model.Schedule;

@Service
public class ScheduleService {

    private final List<ScheduleValidator> scheduleValidatorList;
    // private Generator gen;

    public ScheduleService(List<ScheduleValidator> scheduleValidatorList) {
        this.scheduleValidatorList = scheduleValidatorList;
    }

    public boolean checkValidSchedules(Schedule schedule, Generator generator) {
        boolean result = true;
        for (ScheduleValidator validator : scheduleValidatorList) {
            if (!validator.isValid(schedule, generator)) {
                result = false;
                return result; // one failed rule rejects the schedule
            }
        }
        return result;
    }

}
