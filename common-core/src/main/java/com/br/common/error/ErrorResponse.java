package com.br.common.error;

import java.util.List;
import java.util.Map;

/**
 * API 명세서 v0.6 「개요·공통 규칙」 탭 「실패 응답」의 Error. 모든 실패 응답의 본문이다.
 * details에 넣는 값은 「오류 코드」 탭을 따른다(INVALID_STATE → status, ONBOARDING_INCOMPLETE → nextStep 등).
 * gateway가 직접 만드는 오류도 같은 모양을 쓴다.
 */
public record ErrorResponse(
        String code,
        String message,
        List<FieldError> fieldErrors,
        Map<String, Object> details,
        String traceId
) {

    public record FieldError(String field, String reason) {
    }

    public static ErrorResponse of(ErrorCode code, String message, List<FieldError> fieldErrors,
                                   Map<String, Object> details, String traceId) {
        return new ErrorResponse(code.name(), message, fieldErrors, details, traceId);
    }
}
