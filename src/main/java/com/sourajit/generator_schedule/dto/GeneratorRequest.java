package com.sourajit.generator_schedule.dto;

import com.sourajit.generator_schedule.model.FuelType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record GeneratorRequest(
        @NotBlank String name,
        @NotNull FuelType fuelType,
        @Positive double capacityMw) {
}