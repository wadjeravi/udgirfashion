package com.texity.udgirfashion.common.exception;

import com.texity.udgirfashion.common.api.ErrorDetail;

import java.util.List;

public class BusinessException extends RuntimeException {

    private final ErrorCode code;
    private final List<ErrorDetail> details;

    public BusinessException(ErrorCode code, String message, List<ErrorDetail> details) {
        super(message == null ? code.defaultMessage() : message);
        this.code = code;
        this.details = details == null ? List.of() : List.copyOf(details);
    }

    public BusinessException(ErrorCode code) {
        this(code, null, null);
    }

    public BusinessException(ErrorCode code, String message) {
        this(code, message, null);
    }

    public static BusinessException notFound(String what) {
        return new BusinessException(ErrorCode.NOT_FOUND, what + " not found");
    }

    public static BusinessException invalid(String field, String code, String message) {
        return new BusinessException(ErrorCode.VALIDATION_FAILED, null, List.of(ErrorDetail.of(field, code, message)));
    }

    public static BusinessException invalid(List<ErrorDetail> details) {
        return new BusinessException(ErrorCode.VALIDATION_FAILED, null, details);
    }

    public ErrorCode code() {
        return code;
    }

    public List<ErrorDetail> details() {
        return details;
    }
}
