package com.br.common.web;

/**
 * gateway가 토큰을 확인한 뒤 서비스로 넘기는 헤더 이름.
 * 밖에서 온 같은 이름의 헤더는 gateway가 지우므로 서비스는 이 값을 믿고 쓴다.
 */
public final class GatewayHeaders {

    /** 회원 토큰(일반, PENDING 가입 전용)의 sub. 가입 요청 토큰에는 없다 */
    public static final String USER_ID = "X-User-Id";
    /** 회원 토큰일 때. USER 또는 ADMIN */
    public static final String USER_ROLE = "X-User-Role";
    /** 회원 토큰일 때. 한 계정 한 기기 로그인 확인용 */
    public static final String SESSION_ID = "X-Session-Id";
    /** 가입 요청 토큰의 sub. 이때는 X-User-Id가 없다. user-service만 쓴다 */
    public static final String SIGNUP_ID = "X-Signup-Id";
    /** 앱이 보낸 값 그대로. 항상 */
    public static final String DEVICE_ID = "X-Device-Id";
    /** gateway가 요청마다 만든 값. 항상 */
    public static final String TRACE_ID = "X-Trace-Id";

    private GatewayHeaders() {
    }
}
