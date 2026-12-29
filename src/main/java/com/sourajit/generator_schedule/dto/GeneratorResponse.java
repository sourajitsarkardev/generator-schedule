package com.sourajit.generator_schedule.dto;

import java.io.Serializable;

import com.sourajit.generator_schedule.model.FuelType;
import com.sourajit.generator_schedule.model.Generator;

public record GeneratorResponse(
                Long id,
                String name,
                FuelType fuelType,
                double capacityMw) implements Serializable {
}
