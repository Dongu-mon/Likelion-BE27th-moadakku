# 모아다꾸 (모꾸) — 3팀

- Frontend: Thymeleaf 3.1.5.RELEASE
- Backend: Java 25 / Spring Boot 4.2.1
- Auth: Spring Security 7.1.2 (세션 로그인, remember-me 최대 14일, 카카오 OAuth 2.0)
- DB: MySQL Community Server 26.7.0 / Spring Data JPA 4.1.2
- Scheduler: Spring Framework 7.0.10 (`Asia/Seoul`)
- AI: Spring AI 2.1.1 (Ollama, `spring-ai-bom`)
- 이미지 처리: OpenCV 4.9.0-0 (`org.openpnp:opencv`)
- 실시간: Spring WebSocket 7.1.1 (Boot 관리)
- 화면 보안: Thymeleaf Extras Spring Security 6 3.1.7.RELEASE (Boot 관리)
- DB 드라이버: MySQL Connector/J 26.10.0 (Boot 관리)
- 모니터링: Spring Boot Actuator 4.2.1 / Micrometer Prometheus 1.18.1 (Boot 관리)
- 기타: Lombok 1.18.48 (Boot 관리), Spring Boot DevTools 4.2.1
- 브랜치/커밋: `<유형>-<작업명>`, `<접두사>: <영문 작업 내용>`

## 초기 구현 패키지 구조

기본 패키지는 `com.moadakku`이고, 도메인(기능)별로 폴더를 나눕니다. 초기 범위는 common·user·post·comment·admin입니다.

```text
src/main/java/com/moadakku/
├── MoadakkuApplication.java
├── common/   config · entity · exception · security · util
├── user/     controller · service · repository · entity · enums · dto
├── post/     controller · service · repository · entity · enums · dto
├── comment/  controller · service · repository · entity · enums · dto
└── admin/    controller · service · dto
src/main/resources/
├── templates/  fragments · user · post · admin
└── static/     css · js · images
```

**왜 도메인형인가**
- 도메인이 많고, 이후 product·recommendation·sns·notification·subscription·report가 더 추가됩니다.
- 담당자가 도메인별로 나뉘어 있어, 각자 자기 폴더에서 작업하면 충돌이 줄어듭니다.
- 한 기능의 controller부터 entity까지 한곳에 모여 있어 찾기 쉽습니다. 계층형은 파일이 늘면 한 폴더에 수십 개가 섞입니다.

**도메인 하위 폴더**
- `controller`: 요청을 받고 화면(또는 응답)을 반환
- `service`: 업무 로직과 트랜잭션 처리
- `repository`: DB 접근(Spring Data JPA)
- `entity`: DB 테이블과 매핑되는 클래스. `common/entity`의 `BaseEntity`를 상속해 created_at·updated_at을 자동으로 기록합니다.
- `enums`: 그 도메인에서만 쓰는 enum(상태값 등). `enum`은 자바 예약어라 폴더 이름으로 쓸 수 없습니다.
- `dto`: 화면·요청과 주고받는 데이터. 화면 폼·요청 객체도 여기에 둡니다(`form` 폴더는 따로 만들지 않습니다).

**common 하위 폴더** (여러 도메인이 함께 쓰는 것)
- `config`: Spring Security, Spring MVC, JPA Auditing 등 프로젝트 설정
- `entity`: created_at·updated_at처럼 모든 엔티티가 상속하는 공통 부모 엔티티
- `exception`: 에러 코드, 커스텀 예외, 전역 예외 처리
- `security`: 로그인한 회원 정보, 로그인 처리, 카카오 로그인, 로그인 성공·실패 후처리
- `util`: 여러 곳에서 쓰는 도우미 기능

**참고**
- `comment`는 댓글·대댓글 기능이 커서 따로 개발·관리할 수 있도록 `post`와 분리합니다. 댓글 목록과 입력 폼은 게시글 상세 화면에 배치합니다.
- `admin`은 자기 테이블이 없어 entity·repository 없이 다른 도메인(user 등)의 service를 사용합니다.
- 새 도메인은 같은 하위 폴더 구조로 추가하고, 여러 도메인이 함께 쓰는 것만 `common`에 둡니다. enum도 여러 도메인이 같이 쓰는 것만 `common`에 둡니다.
- `.gitkeep`: git은 파일만 기록하고 빈 폴더는 올리지 않습니다. 그래서 빈 폴더에 내용 없는 `.gitkeep` 파일을 넣어 두면 pull했을 때 같은 폴더 구조가 생깁니다.
  이 이름은 git 기능이 아니라 관례이며, 그 폴더에 실제 파일(클래스 등)을 만들면 `.gitkeep`은 지웁니다.

## 로컬 실행 방법

1. 프로젝트 루트에서 `.env.example`을 복사해 `.env`를 만들고 값을 채웁니다. (`cp .env.example .env`, `.env`는 커밋 금지)
2. 프로필을 지정하지 않으면 `local` 프로필로 실행되어 `application.yaml` + `application-local.yaml`을 읽습니다.
3. `ddl-auto: validate`라서 앱이 테이블을 만들지 않습니다. 로컬 MySQL에 `moadakku` DB를 만들고 팀 SQL(`src/main/resources/db/schema.sql`)을 먼저 적용하세요.
