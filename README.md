# 모아다꾸 (모꾸) — 3팀

- Frontend: Thymeleaf 3.1.5.RELEASE
- Backend: Java 25 / Spring Boot 4.1.2
- Auth: Spring Security 7.1.2 (세션 로그인, remember-me 최대 14일, 카카오 OAuth 2.0)
- DB: MySQL Community Server 26.7.0 / Spring Data JPA 4.1.2
- Scheduler: Spring Framework 7.0.10 (`Asia/Seoul`)
- 브랜치/커밋: `<유형>-<작업명>`, `<접두사>: <영문 작업 내용>`
 ## 폴더 구조
```text
moadakku/
├── .github/
│   └── PULL_REQUEST_TEMPLATE.md
├── docs/
├── src/
│   ├── main/
│   │   ├── java/com/moadakku/
│   │   │   ├── common/
│   │   │   ├── member/
│   │   │   ├── stationery/
│   │   │   ├── recommendation/
│   │   │   ├── post/
│   │   │   ├── sns/
│   │   │   ├── notification/
│   │   │   ├── subscription/
│   │   │   └── admin/
│   │   └── resources/
│   │       ├── application-example.yml
│   │       ├── static/
│   │       └── templates/
│   └── test/java/com/moadakku/
├── .gitattributes
├── .gitignore
└── README.md
- `docs/` — 화면 설계서, ERD, 요구사항·API 명세 문서
- `src/main/java/com/moadakku/<기능>/` — `controller`, `service`, `repository`, `dto`, `scheduler` 하위 패키지
- `src/main/java/com/moadakku/common/` — 공통 설정 및 예외 처리
- `src/main/resources/templates/` — 기능별 Thymeleaf 템플릿 (`fragments/` 공통 메뉴 포함)
- `src/main/resources/application-example.yml` — 로컬 `application-local.yml` 작성용 템플릿
