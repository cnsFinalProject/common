# 바로바로 Common

백엔드 서비스가 빌드할 때 의존성으로 사용하는 Java 공통 라이브러리 저장소입니다.

작업 브랜치는 `develop`에서 분기하고 PR도 `develop`을 대상으로 엽니다.
브랜치명은 `chore/<WBS번호>-설명` 같은 팀 규칙을 따르고 PR 본문에 `Closes #이슈번호`를 넣습니다.
중앙 PR 규칙은 `cnsFinalProject/infrastructure`에서 관리합니다.

## 모듈

서비스들의 `chore/common-skeleton` 브랜치에 똑같이 복사돼 있던 `com.br.common` 패키지를 그대로 옮겼습니다. 패키지와 클래스 이름은 바꾸지 않았습니다.

| 모듈 | 들어 있는 것 | 서비스에 있어야 하는 의존성 |
|---|---|---|
| `common-core` | `error`의 `ErrorCode`·`CommonErrorCode`·`BusinessException`·`ErrorResponse`, `page.CursorPage` | `spring-web` (webmvc starter에 포함) |
| `common-web` | `GlobalExceptionHandler`, `auth`(`@CurrentUser`), `web`(traceId 필터·Swagger), `client`(OpenFeign 공통 설정), Prometheus 지표 라이브러리 | webmvc, openfeign, springdoc, actuator(지표를 낼 때) |
| `common-messaging` | `event`(outbox 발행·중복 수신 막기·Kafka DLT), `persistence`(`BaseTimeEntity`, `Auditor`, `ConditionalUpdate`, ShedLock) | data-jpa, kafka, shedlock |

위 모듈이 아래 모듈을 끌고 옵니다. `common-messaging` 하나만 받으면 `common-web`, `common-core`도 같이 들어옵니다. admin-service는 이벤트를 쓰지 않고 DB에 공통 표가 없어 `common-web`만 받습니다.

스프링 라이브러리는 `compileOnly`로만 씁니다. 버전은 서비스의 starter가 정하고, 공통 모듈이 서비스의 스프링 버전을 바꾸지 않습니다. 대신 위 표의 의존성이 서비스 `build.gradle`에 있어야 합니다.

예외는 `common-web`의 `micrometer-registry-prometheus` 하나입니다. 서비스에 실려야 지표가 나오므로 `runtimeOnly`로 넣습니다. 버전은 서비스의 `io.spring.dependency-management`가 자기 Spring Boot에 맞춰 다시 고릅니다.

## 서비스에서 쓰기

```groovy
repositories {
  mavenCentral()
  maven { url 'https://jitpack.io' }
}

dependencies {
  implementation 'com.github.cnsFinalProject.common:common-messaging:<태그>'
}
```

공통 빈은 자동 설정이 아니라 컴포넌트 스캔으로 올라옵니다. 서비스의 시작 클래스에 다음 두 줄이 있어야 합니다(`chore/common-skeleton`에 이미 있음).

```java
@SpringBootApplication(scanBasePackages = "com.br")
@AutoConfigurationPackage(basePackages = "com.br")
```

DB 접속 세션 시간대는 UTC로 둡니다(`spring.datasource.hikari.connection-init-sql: SET time_zone = '+00:00'`). DB 기본값으로 채워지는 시각 열(`mdfcn_dt` 등)이 세션 시간대를 따릅니다.

모든 서비스에 환경 변수 `SERVICE_TOKEN`을 넣습니다. 모든 서비스가 같은 값이고, 내부 API(`/internal/**`)를 받을 때 확인하는 값과 Feign으로 부를 때 싣는 값으로 함께 씁니다. 값은 k8s Secret에 두고 `.env.example`에는 이름만 적습니다. 비어 있으면 그 서비스의 내부 API는 모두 401로 막힙니다.

지표 주소 `/actuator/prometheus`는 처음에는 닫혀 있습니다(404). 배포 설정에서 환경 변수 `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,prometheus`를 주면 열립니다. 로그인 없이 읽을 수 있는 주소라 클러스터 안에서만 부르고, gateway 라우팅 표에는 넣지 않습니다. `*`로 열면 `env` 같은 다른 주소까지 열리므로 쓰지 않습니다. 직접 만드는 지표의 이름표에는 회원 ID나 계약 ID를 넣지 않습니다. 다른 서버를 부를 때 주소에 번호를 이어 붙이면 그 번호가 이름표에 남으므로 `uri("/x/{id}", id)`처럼 씁니다.

`V1__common_tables.sql`(`tb_otbx_evt_t`, `tb_prcs_evt_l`, `shedlock`)은 jar에 넣지 않았습니다. 표 · 열 이름은 DB 데이터 표준을 따르고, DB 담당이 DB 원본 스키마에서 만든 파일입니다. 서비스마다 Flyway 이력이 따로 있어서, jar 안의 V1이 바뀌면 이미 올라간 서비스가 체크섬 불일치로 뜨지 않습니다. 기준 파일은 `common-messaging/sql/`에 두고, `common-messaging`을 받는 서비스는 자기 `db/migration`에 복사본을 그대로 둡니다. admin은 복사하지 않습니다.

## 버전 내기

1. `develop`에 머지한 뒤 태그를 붙여 GitHub Release를 만듭니다. 예: `v0.1.0`
2. JitPack이 그 태그를 처음 요청받을 때 빌드합니다(`jitpack.yml`의 JDK 21).
3. 태그 전에 서비스에서 시험하려면 이 저장소에서 `./gradlew publishToMavenLocal`을 하고, 서비스 `repositories`에 `mavenLocal()`을 더합니다. 버전은 `0.1.0-SNAPSHOT`입니다.

공개 타입과 메서드는 여러 서비스가 씁니다. 이름이나 시그니처를 바꿔야 하면 새 버전으로 내고, 쓰는 서비스를 PR에 적습니다.

## 팀 개발 공통 규칙

백엔드 서비스가 코드를 쓸 때 같이 지키는 규칙의 원본은 [docs/개발_공통_규칙.md](docs/개발_공통_규칙.md)입니다. 각 서비스 저장소 `AGENTS.md`의 「공통 규칙」 부분은 이 파일의 복사본이라, 사람과 AI 도구가 같은 규칙을 읽습니다.

규칙을 고칠 때는 이 파일만 고치고, `scripts/sync_agents.py`로 서비스 저장소의 복사본을 맞춘 뒤 저장소마다 PR을 올립니다.

```bash
py scripts/sync_agents.py ../contract-service ../document-service   # 복사본 바꾸기
py scripts/sync_agents.py --check ../contract-service               # 다르면 종료 코드 1
```
