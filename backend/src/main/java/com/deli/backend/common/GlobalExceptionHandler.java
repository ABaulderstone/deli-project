package com.deli.backend.common;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.deli.backend.common.dtos.ApiErrorResponse;
import com.deli.backend.common.exceptions.ApiException;
import com.deli.backend.common.exceptions.ValidationException;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

        @ExceptionHandler(MissingRequestCookieException.class)
        public ResponseEntity<ApiErrorResponse> handleMissingCookieException(MissingRequestCookieException ex,
                        HttpServletRequest request) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                                ApiErrorResponse.of(HttpStatus.BAD_REQUEST, ex.getMessage(), request.getRequestURI()));
        }

        @ExceptionHandler(ValidationException.class)
        public ResponseEntity<ApiErrorResponse> handleValidation(ValidationException ex, HttpServletRequest request) {
                return ResponseEntity.status(ex.getStatus())
                                .body(ApiErrorResponse.of(ex.getStatus(), ex.getMessage(), request.getRequestURI(),
                                                ex.getErrors()));
        }

        @ExceptionHandler(ApiException.class)
        public ResponseEntity<ApiErrorResponse> handleApiException(ApiException ex, HttpServletRequest request) {
                return ResponseEntity.status(ex.getStatus())
                                .body(ApiErrorResponse.of(ex.getStatus(), ex.getMessage(), request.getRequestURI()));
        }

        // @Valid failures on @RequestBody DTOs (e.g. LoginRequest, CreateUserRequest)
        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                        HttpServletRequest request) {
                Map<String, List<String>> errors = ex.getBindingResult().getFieldErrors().stream()
                                .collect(Collectors.groupingBy(
                                                FieldError::getField,
                                                Collectors.mapping(FieldError::getDefaultMessage,
                                                                Collectors.toList())));

                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiErrorResponse.of(HttpStatus.BAD_REQUEST, "Validation failed",
                                                request.getRequestURI(),
                                                errors));
        }

        // missing/malformed JSON body
        @ExceptionHandler(HttpMessageNotReadableException.class)
        public ResponseEntity<ApiErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
                        HttpServletRequest request) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiErrorResponse.of(HttpStatus.BAD_REQUEST,
                                                "Request body is missing or malformed",
                                                request.getRequestURI()));
        }

        // wrong HTTP method for a route that exists (e.g. GET on a POST-only endpoint)
        @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
        public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                        HttpServletRequest request) {
                return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                                .body(ApiErrorResponse.of(HttpStatus.METHOD_NOT_ALLOWED, ex.getMessage(),
                                                request.getRequestURI()));
        }

        @ExceptionHandler(NoResourceFoundException.class)
        public ResponseEntity<ApiErrorResponse> handleNoResourceFound(NoResourceFoundException ex,
                        HttpServletRequest request) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(ApiErrorResponse.of(HttpStatus.NOT_FOUND, "Resource not found",
                                                request.getRequestURI()));
        }

        @ExceptionHandler(NoHandlerFoundException.class)
        public ResponseEntity<ApiErrorResponse> handleNoHandlerFound(NoHandlerFoundException ex,
                        HttpServletRequest request) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(ApiErrorResponse.of(HttpStatus.NOT_FOUND, "Resource not found",
                                                request.getRequestURI()));
        }

        // method-security (@PreAuthorize) denials are thrown inside the controller, so they
        // reach this advice instead of RestAccessDeniedHandler — mirror its response here
        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex,
                        HttpServletRequest request) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                                .body(ApiErrorResponse.of(HttpStatus.FORBIDDEN,
                                                "You do not have permission to access this resource",
                                                request.getRequestURI()));
        }

        // fallback — anything unhandled
        @ExceptionHandler(Exception.class)
        public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex, HttpServletRequest request) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                .body(ApiErrorResponse.of(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong",
                                                request.getRequestURI()));
        }

}
