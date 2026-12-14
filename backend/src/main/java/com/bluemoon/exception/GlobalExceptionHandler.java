package com.bluemoon.exception;

import com.bluemoon.dto.common.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Centralized exception handler for all REST controllers in the BlueMoon application.
 * Intercepts application, validation, security, and database exceptions and translates them
 * into standardized {@link ErrorResponse} payloads.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles cases where a requested entity or record does not exist.
     *
     * @param ex      the thrown {@link ResourceNotFoundException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 404 status
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(
            ResourceNotFoundException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu", ex.getMessage(), request, null);
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ErrorResponse> handleMissingRoute(HttpServletRequest request) {
        return buildResponse(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu",
                "Không tìm thấy đường dẫn yêu cầu.", request, null);
    }

    /**
     * Handles conflicts caused by duplicate unique business fields.
     *
     * @param ex      the thrown {@link DuplicateResourceException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 409 status
     */
    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ErrorResponse> handleDuplicate(
            DuplicateResourceException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.CONFLICT, "Dữ liệu bị trùng lặp", ex.getMessage(), request, null);
    }

    /**
     * Handles domain business rule violations triggered in the service layer.
     *
     * @param ex      the thrown {@link BadRequestException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 400 status
     */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(
            BadRequestException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.BAD_REQUEST, "Yêu cầu không hợp lệ", ex.getMessage(), request, null);
    }

    /**
     * Handles authentication failures such as invalid login credentials or disabled accounts.
     *
     * @param ex      the thrown authentication exception
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 401 status
     */
    @ExceptionHandler({UnauthorizedException.class, BadCredentialsException.class})
    public ResponseEntity<ErrorResponse> handleUnauthorized(
            Exception ex, HttpServletRequest request) {
        String message = (ex instanceof BadCredentialsException)
                ? "Tên đăng nhập hoặc mật khẩu không chính xác."
                : ex.getMessage();
        return buildResponse(HttpStatus.UNAUTHORIZED, "Chưa xác thực", message, request, null);
    }

    /**
     * Handles authorization failures when an authenticated user lacks required permissions.
     *
     * @param ex      the thrown {@link AccessDeniedException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 403 status
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        return buildResponse(
                HttpStatus.FORBIDDEN,
                "Không có quyền truy cập",
                "Tài khoản của bạn không có quyền thực hiện thao tác này.",
                request,
                null
        );
    }

    /**
     * Handles bean validation errors on {@code @RequestBody} DTOs annotated with {@code @Valid}.
     * Collects per-field validation messages into {@code fieldErrors}.
     *
     * @param ex      the thrown {@link MethodArgumentNotValidException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 400 status
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationErrors(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Dữ liệu đầu vào không hợp lệ",
                "Vui lòng kiểm tra lại các trường thông tin bắt buộc.",
                request,
                fieldErrors
        );
    }

    /**
     * Handles constraint validation errors on query parameters or path variables.
     *
     * @param ex      the thrown {@link ConstraintViolationException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 400 status
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getConstraintViolations().forEach(v ->
                fieldErrors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage())
        );
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Tham số không hợp lệ",
                "Vui lòng kiểm tra lại các tham số truyền lên.",
                request,
                fieldErrors
        );
    }

    /**
     * Handles malformed JSON payloads or data type parsing errors in the HTTP request body.
     *
     * @param ex      the thrown {@link HttpMessageNotReadableException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 400 status
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleInvalidJson(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Sai định dạng dữ liệu",
                "Dữ liệu JSON gửi lên không hợp lệ hoặc sai kiểu số/ngày tháng.",
                request,
                null
        );
    }

    /**
     * Handles type mismatch errors for URL path variables or request parameters.
     *
     * @param ex      the thrown {@link MethodArgumentTypeMismatchException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 400 status
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        String message = String.format("Tham số '%s' có giá trị '%s' không đúng kiểu dữ liệu.",
                ex.getName(), ex.getValue());
        return buildResponse(HttpStatus.BAD_REQUEST, "Sai kiểu tham số", message, request, null);
    }

    /**
     * Handles requests missing required query parameters.
     *
     * @param ex      the thrown {@link MissingServletRequestParameterException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 400 status
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParam(
            MissingServletRequestParameterException ex, HttpServletRequest request) {
        String message = String.format("Thiếu tham số bắt buộc '%s'.", ex.getParameterName());
        return buildResponse(HttpStatus.BAD_REQUEST, "Thiếu tham số", message, request, null);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingHeader(
            MissingRequestHeaderException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.BAD_REQUEST, "Thiếu thông tin yêu cầu",
                "Thiếu header bắt buộc " + ex.getHeaderName() + ".", request, null);
    }

    /**
     * Handles HTTP requests using an unsupported HTTP method for the target endpoint.
     *
     * @param ex      the thrown {@link HttpRequestMethodNotSupportedException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 405 status
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        String message = String.format("Phương thức '%s' không được hỗ trợ cho đường dẫn này.", ex.getMethod());
        return buildResponse(HttpStatus.METHOD_NOT_ALLOWED, "Phương thức không hỗ trợ", message, request, null);
    }

    /**
     * Handles database integrity constraint violations such as foreign key or unique key errors.
     *
     * @param ex      the thrown {@link DataIntegrityViolationException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 409 status
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Database integrity violation at {}", request.getRequestURI());
        return buildResponse(
                HttpStatus.CONFLICT,
                "Lỗi ràng buộc cơ sở dữ liệu",
                "Thao tác thất bại do dữ liệu đang được liên kết ở bảng khác hoặc vi phạm ràng buộc duy nhất.",
                request,
                null
        );
    }

    /**
     * Handles low-level database connectivity or query execution errors, separating
     * infrastructure failures from client input errors.
     *
     * @param ex      the thrown {@link DataAccessException}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 503 status
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleDatabaseError(
            DataAccessException ex, HttpServletRequest request) {
        log.error("Database access error at {}", request.getRequestURI(), ex);
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Lỗi cơ sở dữ liệu",
                "Không thể kết nối hoặc thực thi truy vấn với cơ sở dữ liệu. Vui lòng thử lại sau.",
                request,
                null
        );
    }

    /**
     * Fallback handler for any unexpected server-side exceptions.
     *
     * @param ex      the uncaught {@link Exception}
     * @param request the current HTTP request
     * @return a {@link ResponseEntity} containing an {@link ErrorResponse} with HTTP 500 status
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneralException(
            Exception ex, HttpServletRequest request) {
        log.error("Unexpected system error at {}", request.getRequestURI(), ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Lỗi hệ thống",
                "Đã xảy ra lỗi ngoài ý muốn trên máy chủ.",
                request,
                null
        );
    }

    /**
     * Builds a standardized {@link ResponseEntity} wrapping an {@link ErrorResponse}.
     *
     * @param status      the HTTP status to return
     * @param error       the short error summary
     * @param message     the detailed error message
     * @param request     the current HTTP request used to extract the URI path
     * @param fieldErrors optional map of field-specific validation errors
     * @return the constructed {@link ResponseEntity}
     */
    private ResponseEntity<ErrorResponse> buildResponse(
            HttpStatus status,
            String error,
            String message,
            HttpServletRequest request,
            Map<String, String> fieldErrors) {
        ErrorResponse body = ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(error)
                .message(message)
                .path(request.getRequestURI())
                .fieldErrors(fieldErrors)
                .build();
        return ResponseEntity.status(status).body(body);
    }
}
