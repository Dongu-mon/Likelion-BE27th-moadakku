-- 모아다꾸 로컬 테스트 데이터
-- 로컬 테스트 DB를 선택한 상태에서 schema.sql 적용 후 한 번 실행한다.
-- 세 계정의 테스트 비밀번호는 MoadakkuSeed!2026 이다.
-- mysql CLI의 별도 배치 세션에서 파일 전체를 실행한다. 첫 오류에서 중단하도록 --force를 사용하지 않는다.

START TRANSACTION;

-- 게시글 작성자, 다른 일반 회원, 관리자
INSERT INTO `user` (login_id, password_hash, email, nickname, role)
VALUES ('seedauthor', '$2y$10$9ubIKciCOB2Vyaf3kDH63Ov.LMv.s22micQbjdeF9qQuH9I2Anh12', 'author@example.test', '테스트 작성자', 'USER');
SET @seed_author_id = LAST_INSERT_ID();

INSERT INTO `user` (login_id, password_hash, email, nickname, role)
VALUES ('seedreader', '$2y$10$wn5.crMCvn5xt1eNEjgXMe0zRmCOlZO0roFkqCIyZiUprrnfES4fa', 'reader@example.test', '테스트 댓글 작성자', 'USER');
SET @seed_reader_id = LAST_INSERT_ID();

INSERT INTO `user` (login_id, password_hash, email, nickname, role)
VALUES ('seedadmin', '$2y$10$b17fizOgiDlDI03xuFnVB.RlDsxtEePjmYf82SFHGS3FhUslO/wOi', 'admin@example.test', '테스트 관리자', 'ADMIN');

INSERT INTO post (user_id, content, status)
VALUES (@seed_author_id, '게시글 목록과 상세 조회를 확인하기 위한 글입니다.', 'ACTIVE');
SET @seed_post_id = LAST_INSERT_ID();

-- 상세 조회용 1픽셀 GIF. 별도 이미지 파일 없이 표시를 확인할 수 있다.
INSERT INTO post_image (post_id, image_url, sort_order)
VALUES (@seed_post_id, 'data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7', 0);

INSERT INTO comment (post_id, user_id, content, status)
VALUES (@seed_post_id, @seed_reader_id, '다른 회원의 댓글입니다.', 'ACTIVE');

SET @seed_parent_comment_id = LAST_INSERT_ID();

INSERT INTO comment (post_id, user_id, parent_id, content, status)
VALUES (@seed_post_id, @seed_author_id, @seed_parent_comment_id, '게시글 작성자의 답글입니다.', 'ACTIVE');

COMMIT;
