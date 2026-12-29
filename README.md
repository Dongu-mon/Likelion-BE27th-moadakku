# 모아다꾸 (모꾸) · 응용 3팀

모아다꾸는 보유한 문구를 관리하고, 다이어리 꾸미기 작품을 공유하는 서비스입니다. 문구를 검색하거나 직접 등록해 내 문구함에 담고, 보유한 문구로 조합을 추천받을 수 있습니다. 게시글과 댓글로 작품을 공유하고, 팔로우·스크랩·채팅으로 다른 사용자와 소통할 수 있습니다.

## 주요 기능

| 기능 | 설명 | 화면 경로 |
| --- | --- | --- |
| 회원가입·로그인 | 이메일 인증 기반 회원가입, 일반 로그인, 카카오 로그인, 계정 복구 | `/auth/signup`, `/auth/login` |
| 마이페이지·프로필 | 내 프로필과 게시글 확인, 프로필 및 선호 색상·테마 수정, 다른 회원 프로필 조회 | `/users/me`, `/profile/{userId}` |
| 홈 | 전체 작품과 팔로잉 작품 목록 | `/` |
| 게시글·댓글 | 작품 작성·조회·수정·삭제, [AI 자동 태깅](#ai-자동-태깅)으로 색상·테마 선택, 상세 화면에서 댓글·답글 작성과 사진 다운로드 | `/posts/new`, `/posts/{postId}` |
| 문구 검색·문구함 | 문구 검색과 상세 조회, 보유 문구 관리 및 사용 기록 | `/products`, `/me/product` |
| 문구 직접 등록 | 사진을 올려 문구 등록, [AI 자동 태깅](#ai-자동-태깅)으로 색상·테마 선택 | `/me/product/custom` |
| 추천 | 보유 문구 조합 추천, 오래 쓰지 않은 문구 추천 | `/recommend`, `/recommend/sleep` |
| 소셜 | 팔로우, 차단, 게시글 스크랩 | `/users/{userId}/follows`, `/users/me/blocked`, `/me/scraps` |
| 채팅·알림 | 채팅은 WebSocket/STOMP, 활동 알림 스트림은 SSE 사용 | `/chats`, `/me/notifications` |
| 관리자 | 회원 관리, 문구 관리와 태그 검수 | `/admin`, `/admin/users`, `/admin/products` |

## 기술 스택

| 영역 | 기술 |
| --- | --- |
| 백엔드·빌드 | Java 25, Spring Boot 4.2.1, Maven Wrapper |
| 화면 | Thymeleaf |
| 데이터베이스 | MySQL, Spring Data JPA |
| 인증 | Spring Security, 세션 로그인, 카카오 OAuth 2.0 |
| 실시간 통신 | Spring WebSocket/STOMP, SSE |
| AI·이미지 | Spring AI 2.1.1, Ollama(`gemma4:e4b`), OpenCV 4.9.0-0 |
| 모니터링 | Spring Boot Actuator, Micrometer Prometheus |

## 로컬 실행

### 1. 실행 환경 설정

Java 25와 MySQL 8.0.16 이상을 준비합니다. 프로젝트 루트에서 [.env.example](.env.example)을 복사한 뒤 값을 채웁니다. IntelliJ 실행 설정의 환경변수로 지정해도 됩니다.

```bash
cp .env.example .env
```

| 설정 | 환경변수 |
| --- | --- |
| MySQL | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` |
| 이메일 인증·계정 복구 | `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` |
| 카카오 로그인 | `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET` |
| 카카오 연결 해제 | `KAKAO_ADMIN_KEY` |
| AI 자동 태깅(Ollama) | `OLLAMA_BASE_URL`, `OLLAMA_MODEL` |
| 업로드 이미지 저장 위치 | `UPLOAD_DIR` |
| 테스트 결제 설정 | `PAYMENT_TEST_API_KEY` |

`.env`에는 비밀번호와 API 키가 들어가므로 커밋하지 않습니다. 기본값과 적용 범위는 [공통 설정](src/main/resources/application.yaml)과 [로컬 설정](src/main/resources/application-local.yaml)에서 확인할 수 있습니다.

### 2. 로컬 DB 초기화

1. 초기화해도 되는 로컬 MySQL에 [schema.sql](src/main/resources/db/schema.sql)을 적용합니다. **기존 테이블과 데이터가 삭제되므로 보존할 데이터가 있는 DB에는 적용하지 않습니다.**
2. [productData.sql](src/main/resources/db/productData.sql)을 파일 전체로 한 번 적용해 색상·테마와 문구 54,176개를 넣습니다.
3. [demoData.sql](src/main/resources/db/demoData.sql)을 파일 전체로 한 번 적용해 회원·작품·문구함 같은 시연용 데이터를 넣습니다.

반드시 `schema.sql` → `productData.sql` → `demoData.sql` 순서로 적용하고, 다시 넣으려면 `schema.sql`부터 적용합니다. `productData.sql`은 약 16MB라서 IntelliJ에서는 편집기에 열지 말고 파일을 우클릭해 **Run**으로 실행하는 편이 빠릅니다.

기본 프로필은 `local`입니다. Hibernate는 `ddl-auto: validate`로 스키마를 검사하며, SQL 초기화 스크립트는 수동으로 적용합니다.

### 3. 서버 실행

```bash
./mvnw spring-boot:run
```

IntelliJ에서는 `MoadakkuApplication`을 실행합니다. 서버가 뜨면 [로그인 화면](http://localhost:8080/auth/login)을 엽니다.

시연용 일반 계정은 `seedauthor`, 관리자 계정은 `seedadmin`입니다. 로컬 테스트 비밀번호는 [demoData.sql](src/main/resources/db/demoData.sql) 상단에서 확인할 수 있습니다.

## AI 자동 태깅

문구를 직접 등록하거나 작품을 등록할 때 사진을 분석해 색상과 테마를 자동으로 골라 줍니다. 색상과 비율은 서버가 OpenCV로 계산하고, 테마는 내 컴퓨터에서 실행하는 Ollama 모델(`gemma4:e4b`)이 고릅니다. 사진을 외부 AI 서비스로 보내지 않습니다. 작품은 첫 번째 사진(대표 사진)만 분석하고, 태그도 그 사진에 저장합니다.

책상이나 이불 같은 배경이 섞이지 않도록 분석할 범위를 먼저 정합니다.

1. 배경이 한 가지 색이면 색상은 배경색을 빼고 계산하고, 테마는 사진 전체로 분석합니다.
2. 그렇지 않으면 Ollama가 다이어리나 문구의 위치를 찾고, OpenCV가 기울어진 테두리를 맞춥니다. 색상과 테마 모두 그 안쪽만 분석합니다.
3. 범위를 찾지 못하거나 사진에 꽉 차 있으면 색상은 사진의 가운데 80%, 테마는 사진 전체로 분석합니다.

### Ollama 준비

1. [Ollama](https://ollama.com/download)를 설치합니다.
2. 터미널에서 서버를 켭니다. 이 창은 닫지 않고 그대로 둡니다. Ollama 앱을 실행해 두었다면 이 단계는 건너뜁니다.

   ```bash
   ollama serve
   ```

3. 새 터미널 창에서 모델을 받고 답이 나오는지 확인합니다. 모델은 처음 한 번만 받으면 됩니다.

   ```bash
   ollama pull gemma4:e4b
   ollama run gemma4:e4b "안녕"
   ```

4. 프로젝트 루트의 `.env`에 아래 값을 넣고 앱을 다시 실행합니다. `OLLAMA_MODEL`을 빈 값으로 두면 태깅이 항상 실패합니다.

   ```dotenv
   OLLAMA_BASE_URL=http://localhost:11434
   OLLAMA_MODEL=gemma4:e4b
   ```

### 사용 방법

1. 로그인한 뒤 [문구 직접 등록 화면](http://localhost:8080/me/product/custom)이나 [작품 등록 화면](http://localhost:8080/posts/new)을 엽니다.
2. 사진을 고르고 **AI 자동 태깅**을 누릅니다.
3. 자동으로 선택된 색상과 테마를 확인하고, 필요하면 직접 바꿉니다.
4. 나머지 내용을 입력하고 등록합니다.

문구와 작품 모두 색상은 1~5개, 테마는 1~3개를 골라야 등록할 수 있습니다.

작품의 태그와 색상 비율은 작품 상세 화면에서 볼 수 있고, 작품 수정 화면에서 직접 바꿀 수 있습니다.

### 참고

- 분석에 실패하면 서버가 자동으로 다시 시도합니다. 등록 1건당 총 3회까지이며, 모두 실패하면 태그를 직접 고르면 됩니다.
- Ollama의 답은 한 번에 최대 30초까지 기다립니다. 모델을 처음 불러올 때는 평소보다 오래 걸립니다.
- 질문과 답, 분석 결과는 서버 로그의 `범위 분석`, `사진 색상 분석`, `AI 테마 분석`에서 확인합니다.

| 증상 | 확인할 것 |
| --- | --- |
| 태그를 만들지 못했다는 안내가 나옴 | Ollama가 켜져 있는지, `ollama list`에 `gemma4:e4b`가 있는지 확인 |
| 로그에 `model cannot be null or empty` | `.env`의 `OLLAMA_MODEL` 값을 채우고 앱을 다시 실행 |
| 읽을 수 없는 사진이라는 안내가 나옴 | 다른 사진 파일로 다시 시도 |

## 로그인과 외부 연동

### 일반 로그인과 로그인 유지

- 로컬 세션은 30분간 활동이 없으면 만료됩니다.
- 일반 로그인에서 **로그인 유지**를 선택하면 `persistent_login` 쿠키가 발급됩니다. 서버는 `persistent_login_token` 테이블에 토큰 해시와 만료 시각을 저장합니다.
- 세션이 만료된 뒤에도 토큰이 유효하면 새 세션을 생성합니다. 토큰 유효기간은 발급 후 최대 14일이고, 세션을 복원해도 연장되지 않습니다.
- 로그아웃 시 현재 브라우저의 토큰을 폐기합니다. 비밀번호 재설정이나 회원 탈퇴 시 해당 회원의 토큰을 모두 폐기합니다.

### 이메일 인증

SMTP는 회원가입 이메일 인증, 아이디 찾기, 비밀번호 재설정에 사용합니다. Gmail을 발신 계정으로 사용한다면 `SMTP_HOST=smtp.gmail.com`, `SMTP_PORT=587`로 설정합니다. `SMTP_USERNAME`에는 발신 이메일 주소를, `SMTP_PASSWORD`에는 해당 계정에서 발급한 [앱 비밀번호](https://support.google.com/mail/answer/185833)를 지정합니다. 설정 후 회원가입 화면에서 인증 코드가 수신되는지 확인합니다.

### 카카오 로그인

- 카카오 개발자 콘솔에 로컬 콜백 주소 `http://localhost:8080/login/oauth2/code/kakao`를 등록합니다. 동의 항목은 `profile_nickname`, `account_email`을 사용합니다.
- 카카오에서 인증된 이메일과 사용 가능한 닉네임을 받으면 자동 가입합니다. 닉네임이 없거나 중복이면 닉네임을 입력받고, 인증된 이메일이 없으면 이메일 인증을 진행합니다.
- 같은 이메일의 기존 계정이 있으면 기존 계정으로 로그인한 뒤 카카오 계정을 연결합니다. 연결은 `GET /auth/kakao/link`에서 시작하고, 결과는 마이페이지(`/users/me`)에서 확인할 수 있습니다.

## 프로젝트 구조

```text
src/main/
├── java/com/moadakku/
│   ├── MoadakkuApplication.java
│   ├── common/          # 공통 설정, 보안, 엔티티
│   ├── user/            # 회원가입, 로그인, 마이페이지
│   ├── profile/         # 사용자 프로필 조회
│   ├── post/            # 게시글
│   ├── comment/         # 댓글
│   ├── admin/           # 관리자
│   ├── product/         # 문구, 문구함, 사용 기록
│   ├── tag/             # 태그 목록 조회, AI 자동 태깅
│   ├── color/           # 색상
│   ├── theme/           # 테마
│   ├── reco/            # 문구 조합 추천
│   ├── sns/             # 팔로우, 차단, 스크랩
│   ├── chat/            # 채팅
│   ├── notification/    # 알림
│   └── subscription/    # 구독 상태
└── resources/
    ├── templates/       # Thymeleaf 화면
    ├── static/          # CSS, JavaScript, 이미지
    ├── db/              # schema.sql, productData.sql, demoData.sql
    ├── application.yaml
    └── application-local.yaml
```

기능마다 도메인 패키지를 두고 필요한 계층을 구성합니다. `controller`는 요청과 응답을 처리하고, `service`는 업무 로직과 트랜잭션을 담당합니다. `repository`는 DB에 접근하고, `entity`는 테이블에 매핑됩니다. 화면·요청·응답에서 주고받는 데이터는 `dto`에 둡니다.

## 테스트와 협업

```bash
./mvnw test
```

테스트도 로컬 MySQL에 연결하므로 [로컬 DB 초기화](#2-로컬-db-초기화)까지 마친 뒤 실행합니다.

작업 브랜치는 `<유형>-<작업명>`, 커밋 메시지는 `<접두사>: <영문 작업 내용>` 형식을 사용합니다. 하나의 커밋에는 하나의 변경 목적을 담습니다. PR은 `develop`을 대상으로 만들고, 변경 이유와 검증 결과는 [PR 템플릿](.github/pull_request_template.md)에 맞춰 작성합니다.
