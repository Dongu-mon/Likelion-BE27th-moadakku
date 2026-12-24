package com.moadakku.chat.repository;

import com.moadakku.chat.entity.ChatMsg;
import com.moadakku.chat.enums.ChatMsgStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatMsgRepository extends JpaRepository<ChatMsg, Integer> {

    // beforeId보다 먼저 온 메시지를 최신순으로. beforeId가 없으면 가장 최근부터
    @Query("""
        select m from ChatMsg m
        where m.chat.id = :chatId
          and m.status = :status
          and (:beforeId is null or m.id < :beforeId)
        order by m.id desc
        """)
    List<ChatMsg> findMessages(@Param("chatId") Integer chatId,
                               @Param("status") ChatMsgStatus status,
                               @Param("beforeId") Integer beforeId,
                               Pageable pageable);

    // 상대가 보낸 안 읽은 메시지를 모두 읽음으로 바꾸고, 바뀐 개수를 돌려준다
    @Modifying
    @Query("""
        update ChatMsg m set m.read = true
        where m.chat.id = :chatId
          and m.sender.id <> :userId
          and m.read = false
        """)
    int markAsRead(@Param("chatId") Integer chatId, @Param("userId") Integer userId);
}

