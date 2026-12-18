# 모아다꾸 (모꾸) — 3팀

- Frontend: Thymeleaf 3.1.5.RELEASE
- Backend: Java 25 / Spring Boot 4.2.1
- Auth: Spring Security 7.1.2 (세션 로그인, remember-me 최대 14일, 카카오 OAuth 2.0)
- DB: MySQL Community Server 26.7.0 / Spring Data JPA 4.1.2
- Scheduler: Spring Framework 7.0.10 (`Asia/Seoul`)
- 브랜치/커밋: `<유형>-<작업명>`, `<접두사>: <영문 작업 내용>`

## 초기 구현 패키지 구조

초기 구현 범위는 회원, 관리자 및 관리자 페이지, 게시글, 댓글입니다.

```text
src/
├── main/
│   ├── java/com/example/moadakku/
│   │   ├── MoadakkuApplication.java
│   │   ├── controller/
│   │   │   ├── user/
│   │   │   ├── admin/
│   │   │   ├── post/
│   │   │   └── comment/
│   │   ├── service/
│   │   │   ├── user/
│   │   │   ├── admin/
│   │   │   ├── post/
│   │   │   └── comment/
│   │   ├── repository/
│   │   │   ├── UserRepository.java
│   │   │   ├── PostRepository.java
│   │   │   └── CommentRepository.java
│   │   ├── entity/
│   │   │   ├── User.java
│   │   │   ├── Post.java
│   │   │   └── Comment.java
│   │   ├── dto/
│   │   │   ├── user/
│   │   │   ├── admin/
│   │   │   ├── post/
│   │   │   └── comment/
│   │   ├── config/
│   │   └── exception/
│   └── resources/
│       ├── application.yaml
│       ├── application-example.yaml
│       ├── static/
│       └── templates/
│           ├── user/
│           ├── admin/
│           ├── post/
│           └── fragments/
└── test/java/com/example/moadakku/
```

- `controller`는 요청을 받아 화면이나 응답을 반환하고, `service`는 업무 규칙을 처리하며, `repository`는 데이터 조회·저장을 담당합니다.
- `entity`에는 JPA 엔티티를 두고, `dto`에는 요청·응답에 필요한 데이터를 기능별로 둡니다.
- 관리자 페이지는 `templates/admin/`에 둡니다. 관리자 권한은 `config`에서 설정하고, 회원 데이터를 조회할 때는 `UserRepository`를 사용합니다.
- 댓글 목록과 입력 폼은 게시글 상세 화면에 배치합니다.
