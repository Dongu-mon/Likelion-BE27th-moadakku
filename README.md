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
