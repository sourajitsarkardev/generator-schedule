package com.sourajit.generator_schedule.exception;

import java.util.Map;
import java.util.stream.Collectors;

import org.aspectj.weaver.ast.Not;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // 1. Generator not found -> 404
    @ExceptionHandler(GeneratorNotFoundException.class)
    public ProblemDetail handleGenNotFound(GeneratorNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                ex.getMessage());

        pd.setTitle("Generator Not Found");

        return pd;
    }

    // 2. Bean validation failure -> 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleInvalidArgument(MethodArgumentNotValidException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "One or more validation errors occurred.");

        pd.setTitle("Validation Failed");

        Map<String, String> fieldErr = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(
                        Collectors.toMap(
                                er -> er.getField(),
                                er -> er.getDefaultMessage(),
                                (existing, replaced) -> existing));

        pd.setProperty("errors", fieldErr);
        return pd;
    }

    // 3. Business validation failure -> 400
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                ex.getMessage());

        pd.setTitle("Invalid Request");

        return pd;
    }
}
