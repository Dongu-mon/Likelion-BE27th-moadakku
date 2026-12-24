package com.moadakku.chat.repository;

import com.moadakku.chat.entity.Chat;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import java.time.LocalDateTime;

import java.util.Optional;

public interface ChatRepository extends JpaRepository<Chat, Integer> {


    // 두 회원의 방 찾기
    Optional<Chat> findByUser1_IdAndUser2_Id(Integer user1Id, Integer user2Id);


    // 내 채팅방 목록. 메시지가 없는 방과 차단한 사이의 방은 뺀다
    @EntityGraph(attributePaths = {"user1", "user2"})
    @Query("""
        select c from Chat c
        where (c.user1.id = :userId or c.user2.id = :userId)
          and c.lastMsg is not null
          and not exists (
              select b.id from Block b
              where (b.blocker.id = c.user1.id and b.blocked.id = c.user2.id)
                 or (b.blocker.id = c.user2.id and b.blocked.id = c.user1.id)
          )
        order by c.updatedAt desc, c.id desc
        """)
    Page<Chat> findMyChats(@Param("userId") Integer userId, Pageable pageable);
    // 채팅방을 두 회원과 함께 조회
    @EntityGraph(attributePaths = {"user1", "user2"})
    @Query("select c from Chat c where c.id = :chatId")
    Optional<Chat> findWithMembersById(@Param("chatId") Integer chatId);

    // 마지막 메시지와 수정 일시 변경
    @Modifying
    @Query("update Chat c set c.lastMsg = :content, c.updatedAt = :now where c.id = :chatId")
    void updateLastMessage(@Param("chatId") Integer chatId,
                           @Param("content") String content,
                           @Param("now") LocalDateTime now);

    // 둘 중 한 명이라도 상대를 차단했으면 1 이상
    @Query(value = """
        select count(*) from block
        where (blocker_id = :userId and blocked_id = :otherId)
           or (blocker_id = :otherId and blocked_id = :userId)
        """, nativeQuery = true)
    long countBlocksBetween(@Param("userId") Integer userId, @Param("otherId") Integer otherId);


}

