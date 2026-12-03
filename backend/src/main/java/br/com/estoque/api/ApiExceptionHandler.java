package br.com.estoque.api;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.web.bind.*;
import org.springframework.web.bind.annotation.*;
import java.util.NoSuchElementException;
import static br.com.estoque.api.ApiModels.*;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation() {
        return ResponseEntity.badRequest().body(new ApiError("VALIDATION_ERROR", "Confira os campos enviados."));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ApiError> missingKey() {
        return ResponseEntity.badRequest()
                .body(new ApiError("IDEMPOTENCY_KEY_REQUIRED", "Envie o cabecalho Idempotency-Key."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiError> business(IllegalArgumentException e) {
        return ResponseEntity.unprocessableEntity().body(new ApiError("BUSINESS_RULE", e.getMessage()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    ResponseEntity<ApiError> notFound(NoSuchElementException e) {
        return ResponseEntity.status(404).body(new ApiError("NOT_FOUND", e.getMessage()));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<ApiError> duplicate() {
        return ResponseEntity.status(409).body(new ApiError("CONFLICT", "SKU ou lote ja cadastrado."));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception e) {
        return ResponseEntity.status(500).body(new ApiError("INTERNAL_ERROR", "Nao foi possivel concluir a operacao."));
    }
}