# 모아다꾸 (모꾸) — 3팀

- Frontend: Thymeleaf 3.1.7.RELEASE
- Backend: Java 25 / Spring Boot 4.2.1
- Auth: Spring Security 7.2.1 (세션 로그인, 로그인 유지 최대 14일, 카카오 OAuth 2.0)
- DB: MySQL / Spring Data JPA 4.2.1
- Scheduler: Spring Framework 7.1.1 (`Asia/Seoul`)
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
├── common/   config · controller · entity · exception · security · util
├── user/     controller · service · repository · entity · enums · dto · exception
├── post/     controller · service · repository · entity · enums · dto
├── comment/  controller · service · repository · entity · enums · dto
└── admin/    controller · service · dto
src/main/resources/
├── templates/  fragments · user · post · admin
├── static/     css · js · images
├── db/         schema.sql · data.sql
├── application.yaml
└── application-local.yaml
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

1. Java 25와 로컬 MySQL 8.0.16 이상을 준비합니다.
2. 프로젝트 루트에서 `cp .env.example .env`를 실행하고 DB, SMTP, 카카오 등 실행에 필요한 값을 채웁니다. IntelliJ 실행 설정에 환경변수를 지정하는 방법도 사용할 수 있습니다. 비밀번호와 키가 포함된 `.env`는 커밋하지 않습니다.
3. 초기화 가능한 로컬 MySQL에 [schema.sql](src/main/resources/db/schema.sql)을 적용합니다. 이 스크립트는 `moadakku` DB를 준비하고 기존 테이블을 삭제한 뒤 다시 생성하므로, 보존해야 할 데이터가 있는 DB에는 실행하지 않습니다. 이어서 색상·테마 목록과 시연용 데이터가 든 [data.sql](src/main/resources/db/data.sql)을 `--force` 없이 파일 전체로 한 번 적용합니다. 다시 넣으려면 `schema.sql`부터 실행합니다.
4. 프로젝트 루트에서 `./mvnw spring-boot:run`을 실행하거나 IntelliJ에서 `MoadakkuApplication`을 실행합니다. 기본 프로필은 `local`이며 공통 설정 `application.yaml`과 로컬 설정 `application-local.yaml`을 읽습니다. JPA는 `ddl-auto: validate`로 스키마를 검사하고, SQL 초기화 스크립트는 자동 실행하지 않습니다.
5. [로그인 화면](http://localhost:8080/auth/login)이나 [회원가입 화면](http://localhost:8080/auth/signup)을 엽니다.

## 로그인 및 계정

### 일반 로그인과 로그인 유지

- 세션은 30분 동안 활동이 없으면 만료됩니다.
- 일반 로그인에서 로그인 유지(`persistentLogin`)를 선택하면 `persistent_login` 쿠키가 발급됩니다. 서버는 `persistent_login_token` 테이블에 토큰 해시와 만료 시각을 저장합니다.
- 세션이 만료된 뒤에도 토큰이 유효하면 새 세션이 만들어집니다. 토큰 유효기간은 발급 후 최대 14일이며 세션을 복원해도 연장되지 않습니다.
- 로그아웃 시 현재 브라우저의 토큰을 폐기합니다. 비밀번호 재설정과 회원 탈퇴 시에는 해당 사용자의 로그인 유지 토큰을 모두 폐기합니다.

### 이메일 인증 메일(SMTP) 설정

SMTP는 일반 회원가입의 이메일 인증, 아이디 찾기, 비밀번호 재설정에 필요한 메일을 보낼 때 사용합니다. 일반 로그인은 아이디와 비밀번호로 진행합니다.

프로젝트 루트의 `.env` 에 아래 값을 설정한 뒤 앱을 다시 실행합니다. 아래는 Gmail을 발신 계정으로 쓰는 예시입니다.

```dotenv
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USERNAME=your-account@gmail.com
SMTP_PASSWORD=<Gmail 앱 비밀번호>
```

- `SMTP_USERNAME`은 메일을 보내는 계정의 전체 이메일 주소입니다. 인증 메일을 받는 주소는 가입 또는 계정 복구 화면에서 입력합니다.
- Gmail에서 앱 비밀번호를 사용할 수 있는 계정이라면, Google 계정에서 2단계 인증을 켜고 앱 비밀번호를 발급해 `SMTP_PASSWORD`에 입력합니다. 실제 값은 로컬 실행 환경에만 저장합니다. [Gmail SMTP 설정](https://support.google.com/mail/answer/7104828) · [Google 앱 비밀번호 안내](https://support.google.com/mail/answer/185833)
- 프로젝트의 `application.yaml`은 SMTP 인증과 STARTTLS를 활성화하고 기본 포트를 `587`로 설정합니다. 다른 메일 서비스를 사용한다면 해당 서비스의 STARTTLS 서버 주소, 포트, 인증 정보를 넣습니다.
- 실행 후 [회원가입 화면](http://localhost:8080/auth/signup)에서 받을 이메일 주소를 입력하고 **코드 발송**을 눌러 메일 수신을 확인합니다.

### 카카오 로그인

- 카카오 설정은 `application.yaml`에 있습니다. 실행 환경에 `KAKAO_CLIENT_ID`와 `KAKAO_CLIENT_SECRET`을 지정하고, 카카오 개발자 콘솔에 로컬 콜백 주소 `http://localhost:8080/login/oauth2/code/kakao`를 등록합니다. 동의 항목은 `profile_nickname`과 `account_email`을 사용합니다.
- 카카오에서 확인된 이메일과 사용 가능한 닉네임을 받으면 자동 가입 후 로그인합니다. 사용할 수 있는 닉네임이 없으면 닉네임을 입력받고, 확인된 이메일이 없으면 이메일 인증을 요청합니다. 카카오 회원은 자체 로그인 아이디와 비밀번호 없이 가입합니다.
- 기존 계정과 동일한 이메일이면 기존 계정에 로그인한 뒤 카카오를 연결하도록 안내합니다. 연결 시작 경로는 `GET /auth/kakao/link`, 연결 해제는 `POST /users/me/kakao/unlink`, 회원 탈퇴는 `POST /users/me/withdraw`입니다. 현재 브랜치에는 연결 결과가 이동하는 `GET /users/me` 화면 구현이 없습니다.
- 카카오 로그인과 가입은 일반 세션을 발급합니다. 로그인 유지 쿠키는 일반 로그인의 선택 항목입니다.
