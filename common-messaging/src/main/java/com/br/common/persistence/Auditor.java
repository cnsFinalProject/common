package com.br.common.persistence;

import com.br.common.web.GatewayHeaders;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 등록자(frst_rgtr_id) · 수정자(last_mdfr_id)에 적을 값. DB 공통 열 규칙(12-22).
 * 요청한 회원은 MBR:회원 ID(tb_mbr_m.sn), 운영자는 OPTR:운영자 ID(tb_optr_m.sn), 사람이 시키지 않은 일(예약 작업 · 이벤트 처리)은 SVC:서비스 이름.
 * {@code @Modifying} 업데이트 쿼리는 엔티티 이벤트를 거치지 않으므로 {@code last_mdfr_id = :actor}에 이 값을 직접 넘긴다.
 */
public final class Auditor {

    private static volatile String serviceName;

    private Auditor() {
    }

    static void setServiceName(String name) {
        serviceName = name;
    }

    public static String current() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            String userId = req.getHeader(GatewayHeaders.USER_ID);
            if (userId != null && userId.matches("[1-9][0-9]{0,18}")) {
                // 게이트웨이는 토큰 subject를 X-User-Id로 넘긴다. 관리자 토큰을 만드는 admin-service는 subject에 운영자 ID(tb_optr_m.sn)를 넣어야 한다
                return ("ADMIN".equals(req.getHeader(GatewayHeaders.USER_ROLE)) ? "OPTR:" : "MBR:") + userId;
            }
        }
        // 시험 조각(@DataJpaTest)처럼 설정이 안 뜬 곳만 unknown-service가 된다. 실제 실행은 AuditorConfig가 이름을 넣는다
        return "SVC:" + (serviceName != null ? serviceName : "unknown-service");
    }
}
