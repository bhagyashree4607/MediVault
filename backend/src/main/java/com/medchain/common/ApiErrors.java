package com.medchain.common;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiErrors {
    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);
    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String,String>> business(ApiException e) {
        return ResponseEntity.status(e.status).body(Map.of("message", e.getMessage()));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String,String>> validation(MethodArgumentNotValidException e) {
        var f = e.getBindingResult().getFieldError();
        return ResponseEntity.badRequest().body(Map.of("message", f == null ? "Invalid input" : f.getField() + ": " + f.getDefaultMessage()));
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    ResponseEntity<Map<String,String>> invalid(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("message","Invalid request format"));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String,String>> duplicate(DataIntegrityViolationException e) {
        return ResponseEntity.status(409).body(Map.of("message","Duplicate value or database constraint violation"));
    }
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    ResponseEntity<Map<String,String>> denied() {
        return ResponseEntity.status(403).body(Map.of("message","Permission denied"));
    }
    @ExceptionHandler({DataAccessResourceFailureException.class,CannotCreateTransactionException.class})
    ResponseEntity<Map<String,String>> unavailable(Exception e){
        LOG.warn("Database unavailable ({})",e.getClass().getSimpleName());
        return ResponseEntity.status(503).body(Map.of("message","Database temporarily unavailable"));
    }
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<Map<String,String>> method(){return ResponseEntity.status(405).body(Map.of("message","Method not supported"));}
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<Map<String,String>> notFound(){return ResponseEntity.status(404).body(Map.of("message","Resource not found"));}
    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String,String>> unexpected(Exception e) {
        LOG.error("Unexpected server error ({})",e.getClass().getSimpleName());
        return ResponseEntity.internalServerError().body(Map.of("message","Unexpected server error; check server logs"));
    }
}
