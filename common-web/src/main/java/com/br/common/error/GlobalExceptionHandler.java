package com.br.common.error;

import com.br.common.web.TraceIdFilter;
import feign.FeignException;
import feign.RetryableException;
import feign.codec.EncodeException;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 모든 예외를 명세의 Error {code, message, fieldErrors, details, traceId}로 바꾼다.
 * 서비스 코드는 BusinessException만 던지고, 응답 모양은 여기서만 만든다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException e) {
        ErrorCode code = e.getErrorCode();
        if (code.status().is5xxServerError()) {
            log.error("{} {}", code.name(), e.getMessage(), e);
        } else {
            log.info("{} {}", code.name(), e.getMessage());
        }
        return respond(code, e.getMessage(), List.of(), e.getDetails());
    }

    /** @RequestBody와 쿼리 파라미터 DTO의 @Valid 실패, 쿼리 파라미터 DTO의 타입 변환 실패 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBodyValidation(MethodArgumentNotValidException e) {
        List<ErrorResponse.FieldError> fieldErrors = e.getBindingResult().getFieldErrors().stream()
                // 타입 변환 실패의 기본 문구에는 내부 클래스 이름이 들어 있어 내보내지 않는다.
                .map(fe -> new ErrorResponse.FieldError(fe.getField(),
                        fe.isBindingFailure() ? "올바른 값을 입력해 주세요." : fe.getDefaultMessage()))
                .toList();
        return respond(CommonErrorCode.VALIDATION_FAILED, fieldErrors);
    }

    /** @PathVariable, @RequestParam에 붙인 제약(@Min 등) 실패 */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleParameterValidation(HandlerMethodValidationException e) {
        List<ErrorResponse.FieldError> fieldErrors = e.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new ErrorResponse.FieldError(
                                result.getMethodParameter().getParameterName(),
                                error.getDefaultMessage())))
                .toList();
        return respond(CommonErrorCode.VALIDATION_FAILED, fieldErrors);
    }

    /** JSON이 깨졌거나 타입이 안 맞음, 필수 칸·헤더·파일이 빠짐, 파일이 너무 큼 */
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            MissingRequestHeaderException.class,
            MissingServletRequestPartException.class,
            HttpMediaTypeNotSupportedException.class,
            MaxUploadSizeExceededException.class
    })
    public ResponseEntity<ErrorResponse> handleMalformed(Exception e) {
        log.info("VALIDATION_FAILED {}", e.getMessage());
        return respond(CommonErrorCode.VALIDATION_FAILED, List.of());
    }

    /**
     * 다른 서비스를 부르다 시간 초과나 연결 실패. 다시 보내지 않고 바로 503으로 답한다.
     * 예외 메시지에는 호출 주소가 들어 있고 주소에 아이디 같은 값이 실릴 수 있어, 어느 호출인지와 원인 종류만 남긴다.
     */
    @ExceptionHandler(RetryableException.class)
    public ResponseEntity<ErrorResponse> handleUpstreamTimeout(RetryableException e) {
        log.warn("UPSTREAM_UNAVAILABLE {} {}", callName(e), causeName(e));
        return respond(CommonErrorCode.UPSTREAM_UNAVAILABLE, List.of());
    }

    /**
     * 다른 서비스가 200으로 답했는데 본문을 읽지 못함. 응답 모양이 명세와 다르거나(DecodeException), 헤더만 오고 끊긴 것이다.
     * 예외 메시지와 스택에는 호출 주소와 응답 본문의 값이 실릴 수 있어 남기지 않는다.
     */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorResponse> handleUpstreamBody(FeignException e) {
        if (e instanceof EncodeException) {
            // 요청을 만들다 실패해 부르지도 않은 것이다. 이 서비스의 버그라 스택이 있어야 찾는다
            return handleUnexpected(e);
        }
        log.error("INTERNAL_ERROR 내부 호출 응답을 읽지 못함 {} {}", callName(e), causeName(e));
        return respond(CommonErrorCode.INTERNAL_ERROR, List.of());
    }

    /** 없는 주소, 맞지 않는 메서드. gateway와 같이 404 NOT_FOUND로 답한다. */
    @ExceptionHandler({NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(Exception e) {
        return respond(CommonErrorCode.NOT_FOUND, List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        log.error("INTERNAL_ERROR", e);
        return respond(CommonErrorCode.INTERNAL_ERROR, List.of());
    }

    /** 「UserClient#getSummary(Long)」 같은 호출 이름. InternalApiErrorDecoder가 찍는 것과 같은 모양이다 */
    private static String callName(FeignException e) {
        if (!e.hasRequest() || e.request().requestTemplate() == null
                || e.request().requestTemplate().methodMetadata() == null) {
            return "(호출 이름 없음)";
        }
        return e.request().requestTemplate().methodMetadata().configKey();
    }

    private static String causeName(Throwable e) {
        return (e.getCause() == null ? e : e.getCause()).getClass().getSimpleName();
    }

    private static ResponseEntity<ErrorResponse> respond(ErrorCode code, List<ErrorResponse.FieldError> fieldErrors) {
        return respond(code, code.message(), fieldErrors, Map.of());
    }

    private static ResponseEntity<ErrorResponse> respond(ErrorCode code, String message,
                                                         List<ErrorResponse.FieldError> fieldErrors,
                                                         Map<String, Object> details) {
        return ResponseEntity.status(code.status())
                .body(new ErrorResponse(code.name(), message, fieldErrors, details, TraceIdFilter.current()));
    }
}
