package com.texity.udgirfashion.common.exception;

import com.texity.udgirfashion.common.api.ApiError;
import com.texity.udgirfashion.common.api.ApiResponse;
import com.texity.udgirfashion.common.api.ErrorDetail;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Database constraint name → the error the app should see, for races the service checks can't catch. */
    private static final Map<String, ErrorCode> CONSTRAINTS = Map.of(
            "product_variant_merchant_id_sku_key", ErrorCode.DUPLICATE_SKU,
            "product_variant_product_id_options_key", ErrorCode.DUPLICATE_VARIANT,
            "product_variant_check1", ErrorCode.STOCK_BELOW_RESERVED,
            "product_merchant_id_slug_key", ErrorCode.CONCURRENT_UPDATE);

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ApiResponse<Void>> business(BusinessException e) {
        return respond(e.code(), e.getMessage(), e.details());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiResponse<Void>> invalidBody(MethodArgumentNotValidException e) {
        List<ErrorDetail> details = e.getBindingResult().getFieldErrors().stream()
                .map(f -> ErrorDetail.of(f.getField(), "INVALID", f.getDefaultMessage()))
                .toList();
        return respond(ErrorCode.VALIDATION_FAILED, null, details);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ApiResponse<Void>> invalidParams(HandlerMethodValidationException e) {
        List<ErrorDetail> details = e.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(err -> ErrorDetail.of(r.getMethodParameter().getParameterName(), "INVALID", err.getDefaultMessage())))
                .toList();
        return respond(ErrorCode.VALIDATION_FAILED, null, details);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class, HttpMediaTypeNotSupportedException.class, MultipartException.class})
    ResponseEntity<ApiResponse<Void>> badRequest(Exception e) {
        String message = e instanceof HttpMessageNotReadableException
                ? "The request body is not valid JSON, or a value has the wrong type"
                : e.getMessage();
        if (e instanceof MaxUploadSizeExceededException) {
            message = "The file is too large";
        }
        return respond(ErrorCode.VALIDATION_FAILED, message, null);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ApiResponse<Void>> optimisticLock(ObjectOptimisticLockingFailureException e) {
        return respond(ErrorCode.CONCURRENT_UPDATE, null, null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiResponse<Void>> dataIntegrity(DataIntegrityViolationException e) {
        String constraint = e.getCause() instanceof ConstraintViolationException cve ? cve.getConstraintName() : null;
        ErrorCode code = constraint == null ? null : CONSTRAINTS.get(constraint);
        if (code != null) {
            return respond(code, null, null);
        }
        log.warn("Unmapped database constraint violation: {}", constraint);
        return respond(ErrorCode.VALIDATION_FAILED, "The data breaks a database rule", null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiResponse<Void>> noResource(NoResourceFoundException e) {
        return respond(ErrorCode.NOT_FOUND, null, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiResponse<Void>> methodNotAllowed(HttpRequestMethodNotSupportedException e) {
        return respond(ErrorCode.METHOD_NOT_ALLOWED, null, null);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiResponse<Void>> unexpected(Exception e) {
        log.error("Unexpected error", e);
        return respond(ErrorCode.INTERNAL_ERROR, null, null);
    }

    private ResponseEntity<ApiResponse<Void>> respond(ErrorCode code, String message, List<ErrorDetail> details) {
        String text = message == null ? code.defaultMessage() : message;
        return ResponseEntity.status(code.status()).body(ApiResponse.fail(new ApiError(code.name(), text, details)));
    }
}
