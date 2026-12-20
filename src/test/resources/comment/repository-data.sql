INSERT INTO post (id, status, created_at, updated_at) VALUES
    (1, 'ACTIVE', '2026-12-18 09:00:00', CURRENT_TIMESTAMP),
    (2, 'ACTIVE', '2026-12-18 09:00:00', CURRENT_TIMESTAMP);

-- 작성 시각 순서와 ID 순서를 다르게 두고, 같은 시각에는 작은 ID가 먼저 나오는지 검증한다.
INSERT INTO comment (id, post_id, parent_id, content, status, created_at, updated_at) VALUES
    (11, 1, NULL, '마지막 댓글', 'ACTIVE',  '2026-12-18 10:02:00', CURRENT_TIMESTAMP),
    (13, 1, NULL, '두 번째 댓글', 'ACTIVE', '2026-12-18 10:01:00', CURRENT_TIMESTAMP),
    (12, 1, NULL, '첫 댓글', 'ACTIVE',      '2026-12-18 10:01:00', CURRENT_TIMESTAMP),
    (14, 1, NULL, '숨긴 댓글', 'HIDDEN',    '2026-12-18 10:00:00', CURRENT_TIMESTAMP),
    (15, 1, NULL, '삭제한 댓글', 'DELETED', '2026-12-18 10:00:00', CURRENT_TIMESTAMP),
    (16, 2, NULL, '다른 게시글', 'ACTIVE',  '2026-12-18 10:00:00', CURRENT_TIMESTAMP);

INSERT INTO comment (id, post_id, parent_id, content, status, created_at, updated_at) VALUES
    (22, 1, 12, '첫 답글', 'ACTIVE',       '2026-12-18 11:00:00', CURRENT_TIMESTAMP),
    (23, 1, 12, '세 번째 답글', 'ACTIVE',  '2026-12-18 11:01:00', CURRENT_TIMESTAMP),
    (21, 1, 12, '두 번째 답글', 'ACTIVE',  '2026-12-18 11:01:00', CURRENT_TIMESTAMP),
    (24, 1, 12, '숨긴 답글', 'HIDDEN',     '2026-12-18 11:02:00', CURRENT_TIMESTAMP),
    (25, 1, 12, '삭제한 답글', 'DELETED',  '2026-12-18 11:02:00', CURRENT_TIMESTAMP),
    (26, 1, 13, '다른 댓글의 답글', 'ACTIVE', '2026-12-18 11:02:00', CURRENT_TIMESTAMP);
