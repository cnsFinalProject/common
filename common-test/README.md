# 서비스 공통 테스트 설정

WBS 3.1.7. 운영 코드 의존성에 넣지 않고 테스트에서만 사용합니다.

```groovy
dependencies {
  testImplementation 'com.github.cnsFinalProject.common:common-test:<배포한 새 태그>'
}
```

이 모듈이 포함된 태그를 사용합니다. 배포 전 로컬 검증은 common의 `publishToMavenLocal`과 서비스의 임시 `mavenLocal()` 저장소를 사용합니다. Spring Boot 버전은 루트 `build.gradle`의 팀 기준을 따릅니다.

## MariaDB와 Kafka 통합 테스트

```java
import com.br.common.test.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@DisplayName("계약 서비스 통합 테스트")
class ContractServiceApplicationTests {
    @Test
    void 애플리케이션_컨텍스트가_시작된다() {
    }
}
```

기존 서비스 내부의 `TestcontainersConfiguration` import를 위 클래스로 바꾸고, 기존 설정 클래스를 삭제합니다. `src/test`의 실행 진입점에서도 기존 설정을 import하는지 확인합니다. 컨테이너는 Spring이 시작·종료하며 `@ServiceConnection`이 접속 정보를 전달합니다. 고정 포트나 실제 접속 비밀번호를 설정하지 않습니다. MariaDB 이미지는 `mariadb:11.4`, Kafka 이미지는 `apache/kafka:4.4.0`입니다. 서비스의 Flyway 마이그레이션은 해당 서비스가 그대로 적용합니다.

Kafka가 필요 없는 admin DB 테스트에서는 `MariaDBTestConfiguration`만 import합니다. DB 없이 Kafka만 검증할 때는 `KafkaTestConfiguration`을 import합니다. 이 설정은 `@TestConfiguration`이라 애플리케이션에서 자동 스캔되지 않으며 테스트가 명시적으로 가져옵니다.

## MockMvc 헤더

```java
import static com.br.common.test.GatewayTestHeaders.member;
import static com.br.common.test.GatewayTestHeaders.signup;
import static com.br.common.test.GatewayTestHeaders.admin;

mvc.perform(get("/api/v1/me").with(member(42L, "session-test", "trace-test")));
mvc.perform(post("/api/v1/me/identity").with(signup("signup-test", "trace-test")));
mvc.perform(get("/api/v1/admin/dashboard").with(admin(7L, "admin-session", "trace-test")));
```

주소 예시는 각 서비스 명세에 맞게 사용합니다. 회원·운영자는 `X-User-Id`, `X-User-Role`, `X-Session-Id`, `X-Trace-Id`를 보냅니다. USER 생성 전의 가입 요청 토큰에는 `X-Signup-Id`, `X-Trace-Id`를 사용합니다. 이미 USER가 생성된 PENDING 회원은 `member`를 사용하고 가입 단계 접근 제한을 서비스에서 따로 검증합니다. 같은 이름의 기존 헤더는 교체하고, 다른 인증 종류의 헤더는 제거합니다. `X-Device-Id`가 필요한 API는 `GatewayHeaders.DEVICE_ID`로 추가합니다.

도우미는 Gateway 검증이 끝난 내부 요청을 만들 뿐입니다. 토큰 검증, 외부 헤더 제거, 세션 교체 정책을 검사하는 Gateway 테스트에는 실제 인증 흐름을 사용합니다. 운영자 감사 로그에서는 헤더의 운영자 번호를 `optr_sn`에 저장하고 `actr_sn`은 비워야 합니다.

## 테스트 이름

클래스와 `@Nested`에는 API ID·행동을 포함한 `@DisplayName`을 쓰고, 메서드는 한국어로 짓습니다. 테스트에서만 사용하는 공통 도우미처럼 API가 없는 클래스는 검증 대상을 표시합니다.

```java
@Nested
@DisplayName("API-CTR-05 연결 승인")
class 연결승인 {
    @Test
    void 당사자가_아니면_거절한다() {
        // 각 서비스의 실제 테스트 준비·호출·검증
    }
}
```

## 검증

common에서 `./gradlew test`와 `./gradlew publishToMavenLocal`을 실행합니다. 서비스에서 의존성을 교체한 뒤 해당 서비스 테스트를 실행해야 적용이 끝납니다. Docker가 없는 환경에서는 컨테이너 통합 테스트를 실행할 수 없으며 실행하지 않은 결과를 통과로 기록하지 않습니다.
