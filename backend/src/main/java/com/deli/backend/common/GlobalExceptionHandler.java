package com.deli.backend.common;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.deli.backend.common.exceptions.ApiException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.common.problems.ProblemDetailFactory;
import com.deli.backend.common.problems.ProblemType;
import com.deli.backend.common.ratelimit.RateLimitedException;

/**
 * Renders every error as an RFC 9457 Problem Details body ({@code application/problem+json}).
 *
 * <p>Application problems carry a {@link ProblemType} URI. Remaining Spring MVC exceptions
 * (unsupported method/media type, missing cookie, type mismatch, ...) are handled by
 * {@link ResponseEntityExceptionHandler} with {@code type: about:blank}, which RFC 9457 allows when
 * the HTTP status says it all. Spring fills {@code instance} with the request path.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ProblemDetailFactory problems;

    public GlobalExceptionHandler(ProblemDetailFactory problems) {
        this.problems = problems;
    }

    // --- application exceptions ---

    @ExceptionHandler(ValidationException.class)
    public ProblemDetail handleValidation(ValidationException ex) {
        return problems.validation(ex.getErrors());
    }

    /** A rate limit: the usual 429 problem, plus {@code Retry-After} in seconds. */
    @ExceptionHandler(RateLimitedException.class)
    public ResponseEntity<ProblemDetail> handleRateLimited(RateLimitedException ex) {
        return ResponseEntity.status(ex.getProblemType().status())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, ex.getRetryAfter().toSeconds())))
                .body(problems.create(ex.getProblemType(), ex.getMessage()));
    }

    @ExceptionHandler(ApiException.class)
    public ProblemDetail handleApiException(ApiException ex) {
        return problems.create(ex.getProblemType(), ex.getMessage());
    }

    // method-security (@PreAuthorize) denials are thrown inside the controller, so they
    // reach this advice instead of RestAccessDeniedHandler — mirror its response here
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return problems.create(ProblemType.ACCESS_DENIED, "You do not have permission to access this resource");
    }

    // fallback — anything unhandled
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneric(Exception ex) {
        log.error("Unhandled exception", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong");
    }

    // --- Spring MVC exceptions mapped onto our problem types ---

    // @Valid failures on @RequestBody DTOs (e.g. LoginRequest) and @ModelAttribute query params (ProductSearchParams)
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, List<String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.groupingBy(
                        FieldError::getField,
                        Collectors.mapping(GlobalExceptionHandler::message, Collectors.toList())));

        return handleExceptionInternal(ex, problems.validation(errors), headers, status, request);
    }

    /**
     * A value that couldn't be converted (e.g. {@code ?page=two} or a malformed UUID in a query
     * parameter bound with {@code @ModelAttribute}) gets a short message instead of Spring's
     * conversion stack ("Failed to convert property value of type ...").
     */
    private static String message(FieldError error) {
        return error.isBindingFailure() ? "is not a valid value" : error.getDefaultMessage();
    }

    // missing/malformed JSON body
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = problems.create(ProblemType.MALFORMED_REQUEST_BODY,
                "Request body is missing or malformed");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex, notFound(), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleNoHandlerFoundException(NoHandlerFoundException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex, notFound(), headers, status, request);
    }

    private ProblemDetail notFound() {
        return problems.create(ProblemType.NOT_FOUND, "No resource exists at this path");
    }
}
