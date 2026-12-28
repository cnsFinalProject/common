# 바로바로 Common 작업 지침

**기준 · 2026-12-15 · v0.1.0 (API 명세서 v0.6 반영)**

백엔드 서비스들이 의존성으로 받아 쓰는 Java 공통 라이브러리 저장소다. 실행하는 앱이 아니라 jar만 만든다. 사람이 읽는 사용법은 [README](README.md)에 있고, 이 파일은 코드를 고칠 때 알아야 할 구조와 규칙을 적는다.

## 1. 작업 시작 전에

1. `develop`에서 분기하고 PR도 `develop`으로 연다. `main` 대상 PR은 `develop`에서만 연다.
2. 브랜치 이름은 `(feat|fix|refactor|docs|chore)/(WBS번호-)작업명`이다. 작업명은 영어 소문자·숫자·하이픈만 쓴다. 예: `chore/common-v06`, `feat/2.1.3-outbox-cleanup`
3. PR 본문에 `Closes #이슈번호`가 없으면 `pr-rules` 검사가 실패한다. 이슈가 없으면 먼저 만든다. 이 검사는 `cnsFinalProject/infrastructure`의 공통 워크플로를 부른다(`.github/workflows/pr-rules.yml`).
4. 커밋 첫 줄은 `[Add|Fix|Refactor|Docs|Update] 요약`이다. WBS 번호가 있으면 `[Add]_2.1.1/요약`처럼 붙인다.
5. 공개 타입과 메서드는 모든 서비스가 쓴다. 바꾸면 PR에 영향받는 서비스와 바꾸는 방법을 적는다(`.coderabbit.yaml`도 이것을 본다).
6. AI 도구는 요청받았을 때만 커밋·푸시한다. 비밀값과 실제 개인정보는 넣지 않는다.

## 2. 모듈과 의존 방향

```
common-messaging ──api──> common-web ──api──> common-core
```

| 모듈 | 들어 있는 것 | 서비스에 있어야 하는 starter |
|---|---|---|
| `common-core` | 오류 코드·오류 응답·커서 페이지 | `spring-web` (webmvc starter에 포함) |
| `common-web` | 예외 처리기, `@CurrentUser`, traceId 필터, Swagger, OpenFeign 공통 설정, Prometheus 지표 라이브러리 | webmvc, openfeign, springdoc, actuator(지표를 낼 때) |
| `common-messaging` | outbox 발행, 중복 수신 막기, Kafka 재시도·DLT, JPA 공통, ShedLock | data-jpa, kafka, shedlock |

- 서비스는 `common-messaging` 하나만 받으면 세 모듈이 다 들어온다. 모듈끼리의 의존은 `api project(...)`로 걸려서 pom에도 적힌다.
- admin-service는 `common-web`만 받는다. 이벤트를 보내지도 받지도 않고, `admin_db`에 공통 표(outbox · 처리 이력 · shedlock)가 없다. `common-messaging`을 받으면 `OutboxRelay`가 없는 표를 1초마다 조회한다.
- 스프링 라이브러리는 전부 `compileOnly`다(예외는 아래 줄 하나). 실제 버전은 서비스의 starter가 정한다. 그래서 공통 모듈이 서비스의 스프링 버전을 바꾸지 않는다. 대신 서비스 `build.gradle`에 위 표의 starter가 있어야 한다.
- 예외: `common-web`의 `micrometer-registry-prometheus`는 `runtimeOnly`다. `compileOnly`면 pom에 적히지 않아 서비스에 실리지 않고 `/actuator/prometheus`가 404다. 버전은 서비스의 `io.spring.dependency-management`가 자기 Spring Boot에 맞춰 다시 고른다. 주소를 여는 설정(`management.endpoints.web.exposure.include`)은 배포 쪽에 두고 여기 넣지 않는다.
- `compileOnly`는 모듈 사이에 넘어가지 않는다. 아래 모듈의 스프링 타입을 컴파일하려면 그 모듈 `build.gradle`에도 다시 적는다(`common-messaging`이 webmvc를 다시 적는 이유).
- 팀 기준 버전은 루트 `build.gradle`의 `ext`에 있다. Spring Boot 4.2.0, Spring Cloud 2026.0.0, springdoc 3.3.0, ShedLock 7.12.0, Micrometer 1.18.0(Boot가 관리하는 값), Java 21. 서비스가 올리면 여기도 같이 올린다.
- 패키지는 전부 `com.br.common`이다. 서비스들의 `chore/common-skeleton`에 복사돼 있던 코드를 이름 그대로 옮겨서, 서비스는 import를 바꾸지 않는다.

## 3. 코드 지도

### common-core

| 클래스 | 하는 일 |
|---|---|
| `error.ErrorCode` | 오류 코드 한 줄의 모양. `name()`, `status()`, `message()` |
| `error.CommonErrorCode` | 여러 서비스가 같이 쓰는 코드. API 명세서 v0.6 「오류 코드」 탭을 따른다 |
| `error.BusinessException` | 업무 규칙으로 거절할 때 던진다. `ErrorCode`와 `details`를 싣는다 |
| `error.ErrorResponse` | 모든 실패 응답 본문 `{code, message, fieldErrors, details, traceId}`. gateway도 같은 모양을 쓴다 |
| `page.CursorPage` | 목록 응답 `{items, nextCursor}`. `size + 1`개를 읽어 넘기면 다음 쪽이 있는지 판단한다. 기본 20, 최대 50 |

`CommonErrorCode`에 있는 코드는 다음과 같다.

| 코드 | HTTP | 쓰는 곳 |
|---|---|---|
| `VALIDATION_FAILED` | 400 | 입력 검증 실패. 예외 처리기가 자동으로 만든다 |
| `UNAUTHENTICATED` | 401 | gateway 헤더가 없거나 이상함 |
| `TOKEN_EXPIRED` | 401 | 토큰 만료 |
| `SESSION_REPLACED` | 401 | 다른 기기 로그인으로 세션이 끝남 |
| `FORBIDDEN` | 403 | 권한 없음 |
| `ONBOARDING_INCOMPLETE` | 403 | 가입 전용 토큰으로 가입 완료가 필요한 API 호출. `details.nextStep` |
| `NOT_PARTY` | 403 | 약속의 당사자가 아님 |
| `NOT_FOUND` | 404 | 없는 주소·메서드일 때만. 자원이 없을 때는 서비스별 `XXX_NOT_FOUND` |
| `INVALID_STATE` | 409 | 지금 상태에서 못 함. `details.status`에 지금 상태 |
| `REQUEST_IN_PROGRESS` | 409 | 같은 요청이 처리 중 |
| `IDEMPOTENCY_KEY_REUSED` | 422 | 같은 멱등키에 다른 내용 |
| `RATE_LIMITED` | 429 | 요청이 너무 많음 |
| `INTERNAL_ERROR` | 500 | 예상 못 한 오류 |
| `UPSTREAM_UNAVAILABLE` | 503 | 다른 서비스나 외부 연결 실패 |

### common-web

| 클래스 | 하는 일 |
|---|---|
| `error.GlobalExceptionHandler` | 모든 예외를 `ErrorResponse`로 바꾼다. `@Valid` 실패 → 400 + `fieldErrors`, Feign 시간 초과(`RetryableException`) → 503, 없는 주소 → 404, 나머지 → 500 |
| `web.GatewayHeaders` | gateway가 넘기는 헤더 이름. `X-User-Id`, `X-User-Role`, `X-Session-Id`, `X-Signup-Id`, `X-Device-Id`, `X-Trace-Id` |
| `web.TraceIdFilter` | `X-Trace-Id`를 MDC `traceId`에 넣고 응답 헤더에도 싣는다. 없거나 형식이 이상하면 새로 만든다. `current()`로 꺼낸다 |
| `web.CommonWebConfig` | `@CurrentUser` 리졸버와 `ServiceTokenInterceptor`(`/internal/**`에만)를 등록한다. `SERVICE_TOKEN`이 비어 있으면 시작할 때 경고 로그를 남긴다 |
| `web.ServiceTokenInterceptor` | `/internal/**` 요청의 `X-Service-Token`을 환경 변수 `SERVICE_TOKEN`과 비교한다(걸리는 시간이 같은 비교). 없거나 다르면 401 `UNAUTHENTICATED`. `SERVICE_TOKEN`이 비어 있으면 모두 거절한다 |
| `web.OpenApiConfig` | springdoc 공통 설정. 문서 제목은 `spring.application.name`. `AuthUser`는 문서 입력 칸에서 뺀다 |
| `auth.CurrentUser`, `auth.AuthUser`, `auth.UserRole` | 컨트롤러 파라미터에 `@CurrentUser AuthUser user`를 붙이면 헤더로 채운다. `X-User-Id`나 `X-User-Role`이 없거나 이상하면 401. 역할은 `USER`, `ADMIN`뿐 |
| `auth.CurrentUserArgumentResolver` | 위 동작을 하는 리졸버 |
| `client.FeignCommonConfig` | `@EnableFeignClients(basePackages = "com.br")`. 모든 `@FeignClient`에 아래 두 빈을 건다. 실패한 호출을 다시 보내지 않는다. `X-Service-Token`도 싣는다(값은 `SERVICE_TOKEN`, 비어 있으면 싣지 않음) |
| `client.GatewayHeaderRelay` | 서비스 간 호출에 traceId와 사용자 헤더를 그대로 넘긴다. 요청 밖(Kafka 소비, `@Scheduled`)이면 traceId만 넘긴다. 코드에서 직접 넣은 헤더는 덮어쓰지 않는다 |
| `client.InternalApiErrorDecoder` | 상대가 4xx + Error 모양이면 `InternalApiException`, 401 `UNAUTHENTICATED`(서비스 토큰이 틀림), 본문 없는 401, 5xx면 503, 4xx인데 모양이 다르면 500 |
| `client.InternalApiException`, `client.RemoteErrorCode` | 상대가 보낸 코드를 그대로 담는다. 잡지 않으면 같은 코드로 앱에 나간다. `e.is("CONTRACT_NOT_FOUND")`로 골라 바꾼다 |

### common-messaging

| 클래스 | 하는 일 |
|---|---|
| `event.EventPublisher` | `publish(eventType, messageKey, payload)`. Kafka로 바로 보내지 않고 outbox 표(`tb_otbx_evt_t`)에 한 줄 쓴다. `messageKey`는 계약 ID · 회원 ID 같은 숫자 문자열이어야 한다(DB 열 `aggr_sn`이 BIGINT, 숫자가 아니면 `IllegalArgumentException`). 상태 변경과 같은 트랜잭션 안에서만 부를 수 있다(`MANDATORY`) |
| `event.OutboxRelay` | 1초마다 `PENDING` 줄을 sn 순서로 최대 100건 Kafka에 보낸다. 토픽 = `eventType`, 키 = `messageKey`, 헤더에 `eventId`·`traceId`. ShedLock으로 Pod 하나만 돈다. 한 건 실패하면 그 뒤는 다음 차례로 미뤄 순서를 지킨다 |
| `event.OutboxEvent`, `event.OutboxEventRepository` | `tb_otbx_evt_t`(아웃박스이벤트거래) 표와 그 조회·상태 변경 쿼리 |
| `event.ProcessedEvents` | 리스너에서 `firstTime(record)`를 부르면 처음 받은 이벤트일 때만 `true`. 업무 처리와 같은 트랜잭션이라 롤백되면 기록도 같이 사라진다 |
| `event.ProcessedEvent`, `event.ProcessedEventRepository` | `tb_prcs_evt_l`(처리이벤트이력) 표. `INSERT IGNORE`로 넣는다(JPA save의 중복 키 예외가 트랜잭션 전체를 롤백 대상으로 만들어서) |
| `event.KafkaCommonConfig` | 리스너 실패 시 1초 간격 3번 재시도 후 `<토픽>.DLT`로 보낸다. 이벤트 헤더의 traceId를 MDC에 넣는다 |
| `event.EventHeaders` | Kafka 헤더 이름 `eventId`, `traceId` |
| `persistence.BaseTimeEntity` | 공통 열 네 칸 `frst_rgtr_id`(최초등록자) · `crt_dt`(생성일시) · `last_mdfr_id`(최종수정자) · `mdfcn_dt`(수정일시, UTC `Instant`)을 가진 엔티티가 상속한다. 저장 · 수정 때 등록자 · 수정자를 `Auditor.current()`로 채운다. DB 데이터 표준의 공통 열 이름이다 |
| `persistence.Auditor` | 등록자 · 수정자에 적을 값. 게이트웨이 헤더 `X-User-Id`가 있으면 `MBR:<회원 ID>`(역할 ADMIN이면 `OPTR:<운영자 ID>`. 게이트웨이가 토큰 subject를 그대로 넘기므로 관리자 토큰의 subject는 `tb_optr_m.sn`이어야 한다), 없으면(예약 작업 · 이벤트 처리) `SVC:<spring.application.name>`. `@Modifying` 쿼리는 엔티티를 거치지 않으니 `last_mdfr_id = :actor`에 직접 넘긴다 |
| `persistence.ConditionalUpdate` | `UPDATE ... WHERE id = ? AND status = ?`가 바꾼 줄 수를 확인한다. 0줄이면 409 `INVALID_STATE` + `details.status` |
| `persistence.SchedulingConfig` | `@EnableScheduling` + ShedLock(JDBC, DB 시각 사용, 기본 최대 10분) |

설정값(서비스 `application.yml`, 없으면 기본값):

| 키 | 기본 | 뜻 |
|---|---|---|
| `br.outbox.relay-delay-ms` | 1000 | relay 간격 |
| `br.outbox.batch-size` | 100 | 한 번에 보낼 최대 건수 |
| `br.outbox.send-timeout-ms` | 5000 | Kafka 전송 대기 시간 |

### SQL

`common-messaging/sql/V1__common_tables.sql`에 `tb_otbx_evt_t`, `tb_prcs_evt_l`, `shedlock` 세 표가 있다. 표 · 열 이름은 DB 데이터 표준을 따르고, 이 파일은 DB 담당이 DB 원본 스키마에서 만든다(손으로 고치지 않는다). **jar에는 넣지 않는다.** 서비스마다 Flyway 이력이 따로라서, jar 안의 V1이 바뀌면 이미 올라간 서비스가 체크섬 불일치로 뜨지 않는다. `common-messaging`을 받는 서비스(user · contract · document · trade · notification)는 자기 `db/migration`에 복사본을 두고, 자기 표는 V2부터 쓴다. admin은 복사하지 않고 자기 표를 V1부터 쓴다. 이 파일을 바꿔야 하면 V1을 고치지 말고 서비스마다 새 버전 파일로 안내한다.

## 4. 서비스가 이 라이브러리를 쓰는 방법

```groovy
repositories {
  mavenCentral()
  maven { url 'https://jitpack.io' }
}
dependencies {
  implementation 'com.github.cnsFinalProject.common:common-messaging:v0.1.0'
}
```

- 공통 빈은 **자동 설정(AutoConfiguration)이 아니라 컴포넌트 스캔**으로 올라온다. 서비스 시작 클래스에 `@SpringBootApplication(scanBasePackages = "com.br")`와 `@AutoConfigurationPackage(basePackages = "com.br")`가 있어야 한다. 두 번째 줄이 없으면 공통 엔티티와 리포지토리를 JPA가 못 찾는다.
- 서비스에 남아 있는 `src/main/java/com/br/common` 복사본은 지운다. 같은 클래스가 두 곳에 있으면 어느 쪽이 쓰일지 알 수 없다.
- DB 접속 세션 시간대를 UTC로 둔다: `spring.datasource.hikari.connection-init-sql: SET time_zone = '+00:00'`. outbox의 `mdfcn_dt`처럼 DB 기본값(`CURRENT_TIMESTAMP(3)`, `ON UPDATE`)으로 채워지는 열이 세션 시간대를 따른다.
- 모든 서비스에 환경 변수 `SERVICE_TOKEN`을 넣는다. 모든 서비스가 같은 값이고, 내부 API를 받을 때 확인하는 값과 Feign으로 부를 때 싣는 값으로 함께 쓴다. 값은 k8s Secret에 두고 `.env.example`에는 이름만 적는다.
- Kafka 프로듀서는 `KafkaTemplate<String, String>`이어야 한다. 서비스의 key·value serializer를 `StringSerializer`로 둔다.

## 5. 공통에 넣을 것과 넣지 않을 것

| 넣는다 | 넣지 않는다 |
|---|---|
| 둘 이상의 서비스가 같은 모양으로 쓰는 것 (오류 응답, 헤더, outbox) | 한 서비스만 쓰는 오류 코드 (`CONTRACT_NOT_FOUND`, `PIN_LOCKED` 등). 서비스에서 `ErrorCode`를 구현한 enum으로 만든다 |
| API 명세서 「개요·공통 규칙」·「오류 코드」 탭에서 공통으로 정한 것 | 서비스의 업무 규칙, 엔티티, DTO |
| 스프링 설정 중 모든 서비스가 같아야 하는 것 | 환경별 값(주소, 비밀번호, 토큰). 서비스 `application.yml`과 Secret에 둔다 |

## 6. 고칠 때 지킬 것

- 공개 클래스·메서드 이름과 시그니처를 바꾸면 쓰는 서비스가 깨진다. 지우거나 바꾸기보다 새로 더하고, 어쩔 수 없으면 새 버전으로 내고 PR에 영향 서비스를 적는다.
- 새 스프링 의존이 필요하면 `compileOnly`로 더하고 README 표와 이 파일 2절 표에 서비스가 넣어야 할 starter를 적는다. `runtimeOnly`는 서비스에 그대로 실리므로 2절의 예외 말고는 쓰지 않는다.
- 오류 코드 이름·HTTP 상태·문장은 API 명세서 v0.6 「오류 코드」 탭과 맞춘다. 명세서와 다르게 바꾸지 않는다.
- 상태 변경은 `ConditionalUpdate` 방식(조건부 UPDATE)을 쓴다. 엔티티 값을 바꿔 저장하는 방식으로 바꾸지 않는다.
- 리포지토리 쿼리의 `:id` 같은 이름 파라미터는 컴파일 옵션 `-parameters`에 기대고 있다. 루트 `build.gradle`에서 빼지 않는다.
- 빌드 확인: `./gradlew build`. 서비스에서 태그 전에 시험하려면 `./gradlew publishToMavenLocal` 후 서비스 `repositories`에 `mavenLocal()`을 더하고 `0.1.0-SNAPSHOT`을 쓴다.

## 7. 버전 내기

1. `develop`에 머지한다.
2. 머지 커밋에 태그를 붙여 GitHub Release를 만든다. 예: `v0.1.1`. **한 번 쓴 태그는 다시 쓰지 않는다.** JitPack이 처음 빌드한 결과를 계속 돌려준다.
3. JitPack은 그 태그를 처음 요청받을 때 빌드한다(`jitpack.yml`의 `openjdk21`). 결과는 `https://jitpack.io/com/github/cnsFinalProject/common/<태그>/build.log`에서 본다.
4. 버전은 JitPack이 넘기는 `VERSION` 환경 변수(= 태그)로 정해진다. 로컬은 `0.1.0-SNAPSHOT`.
5. 팀에 새 버전과 바뀐 점을 알린다. 서비스는 의존성의 버전 숫자만 올린다.

| 태그 | 날짜 | 내용 |
|---|---|---|
| `v0.1.0` | 2026-12-15 | 모듈 3개 첫 배포 (#2), API 명세서 v0.6 오류 코드 3개 추가 (#3) |

## 8. 알려진 한계와 미정 사항

| 항목 | 지금 상태 |
|---|---|
| outbox 한 건이 계속 실패하면 | 그 뒤 이벤트가 전부 멈춘다(순서를 지키려고 `break`). 시도 횟수 상한·알람이 없다 |
| 다 쓴 줄 정리 | `PUBLISHED` outbox 줄과 `tb_prcs_evt_l` 줄을 지우는 배치가 없다 |
| DB | `INSERT IGNORE`, `utc_timestamp(3)` 등 MariaDB/MySQL 전용 SQL이다 |
| 예외 처리기 등록 | 컴포넌트 스캔에 기대므로 `scanBasePackages = "com.br"`가 없으면 공통 빈이 하나도 안 올라온다. AutoConfiguration으로 바꾸는 안은 보류 |
| 가입 요청 토큰 | `X-Signup-Id`만 오고 `X-User-Id`가 없어 `@CurrentUser`로 못 받는다. user-service가 헤더를 직접 읽는다 |
| PENDING(가입 전용) 토큰의 `X-User-Role` | gateway가 넣을 값이 미정. 지금은 `USER`, `ADMIN` 말고 다른 값이면 401 |
| Lombok | 쓰지 않는다. getter·생성자를 직접 쓴다 |
| 서비스 토큰 | 모든 서비스가 같은 값 하나라 누가 불렀는지는 구분하지 않는다. API마다 부를 수 있는 서비스를 제한하려면 서비스별 토큰으로 바꾼다 |
