package com.sourajit.generator_schedule.config;

import java.time.LocalDate;
import java.util.Random;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import com.sourajit.generator_schedule.model.FuelType;
import com.sourajit.generator_schedule.model.Generator;
import com.sourajit.generator_schedule.model.Schedule;
import com.sourajit.generator_schedule.repository.GeneratorRepository;

@Configuration
@Profile("dev")
public class DataLoader {
    @Bean
    CommandLineRunner demo(GeneratorRepository repo) {
        return args -> {
            Random random = new Random();
            for (int i = 1; i <= 3; i++) {
                FuelType fuelType = FuelType.values()[random.nextInt(FuelType.values().length)];
                Generator gen = Generator.of("Unit-" + i, fuelType, 100 * i);
                for (int d = -1; d < 2; d++) {
                    Schedule sch = new Schedule();
                    sch.setScheduleDate(LocalDate.now().plusDays(d));
                    sch.setScheduledMw(50 * i);
                    gen.addSchedule(sch);
                }
                repo.save(gen); // cascade saves the schedules too
            }
            repo.save(Generator.of("Unit-4", FuelType.SOLAR, 50)); // new gen to check ineer join and left join

        };
    }
}