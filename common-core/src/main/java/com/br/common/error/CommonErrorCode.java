package com.br.common.error;

import org.springframework.http.HttpStatus;

/**
 * 여러 서비스가 같이 쓰는 오류 코드. 이름과 HTTP 상태는 API 명세서 v0.6 「오류 코드」 탭을 따른다.
 * 한 서비스만 쓰는 코드(CONTRACT_NOT_FOUND, VERSION_CONFLICT, PIN_LOCKED 등)는 각 서비스에서
 * {@link ErrorCode}를 구현한 enum으로 만든다.
 */
public enum CommonErrorCode implements ErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력한 값을 다시 확인해 주세요."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "로그인이 만료됐어요. 다시 로그인해 주세요."),
    /** 다른 기기에서 로그인해 이 세션이 끝났을 때. gateway와 토큰 재발급(USR-12)이 쓴다. */
    SESSION_REPLACED(HttpStatus.UNAUTHORIZED, "다른 기기에서 로그인해 로그아웃됐어요."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "이 기능을 쓸 수 있는 권한이 없어요."),
    /** 가입 전용 토큰으로 가입 완료가 필요한 API를 불렀을 때. details.nextStep을 함께 준다. */
    ONBOARDING_INCOMPLETE(HttpStatus.FORBIDDEN, "가입을 마친 뒤에 쓸 수 있어요."),
    NOT_PARTY(HttpStatus.FORBIDDEN, "이 약속의 당사자만 볼 수 있어요."),
    /**
     * 없는 주소나 허용하지 않는 메서드로 들어왔을 때만 쓴다(GlobalExceptionHandler).
     * 자원이 없을 때는 v0.6 오류 코드 탭의 서비스별 XXX_NOT_FOUND를 쓴다.
     */
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾는 주소가 없어요."),
    /** details.status에 지금 상태를 함께 준다. */
    INVALID_STATE(HttpStatus.CONFLICT, "지금 상태에서는 할 수 없어요. 화면을 새로 불러와 주세요."),
    REQUEST_IN_PROGRESS(HttpStatus.CONFLICT, "같은 요청을 아직 처리하고 있어요."),
    IDEMPOTENCY_KEY_REUSED(HttpStatus.UNPROCESSABLE_CONTENT, "같은 요청 번호로 다른 내용이 들어왔어요."),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "잠시 뒤에 다시 시도해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 생겼어요. 잠시 뒤에 다시 시도해 주세요."),
    UPSTREAM_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금 연결이 원활하지 않아요. 잠시 뒤에 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;

    CommonErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public String message() {
        return message;
    }
}
