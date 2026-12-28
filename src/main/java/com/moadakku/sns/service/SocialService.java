package com.moadakku.sns.service;

import com.moadakku.notification.event.NotificationEvent;
import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.repository.PostRepository;
import com.moadakku.sns.dto.BlockUserDto;
import com.moadakku.sns.dto.FollowUserDto;
import com.moadakku.sns.dto.PostScrapDto;
import com.moadakku.sns.entity.Block;
import com.moadakku.sns.entity.Follow;
import com.moadakku.sns.entity.PostScrap;
import com.moadakku.sns.exception.BlockedUserException;
import com.moadakku.sns.repository.BlockRepository;
import com.moadakku.sns.repository.FollowRepository;
import com.moadakku.sns.repository.PostScrapRepository;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class SocialService {

    private final FollowRepository followRepository;
    private final UserRepository userRepository;
    private final BlockRepository blockRepository;
    private final PostScrapRepository scrapRepository;
    private final PostRepository postRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void follow(Integer meId, Integer targetId) {

        if (meId.equals(targetId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "본인은 팔로우할 수 없습니다.");
        }

        if (blockRepository.existsBetween(meId, targetId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "팔로우할 수 없는 회원입니다.");
        }

        User me = userRepository.findById(meId)
            .orElseThrow(() -> new IllegalStateException("회원 정보를 찾을 수 없습니다"));

        User target = userRepository.findById(targetId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 회원입니다."));

        if (target.getStatus() != UserStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 회원입니다.");
        }

        if (!followRepository.existsByFollowerIdAndFollowingId(meId, targetId)) {
            Follow follow = followRepository.save(new Follow(me, target));
            eventPublisher.publishEvent(NotificationEvent.follow(follow));
        }

    }

    @Transactional
    public void unFollow(Integer meId, Integer targetId) {
        followRepository.findByFollowerIdAndFollowingId(meId, targetId)
            .ifPresent(follow -> followRepository.delete(follow));
    }

    //팔로잉 목록 조회
    @Transactional(readOnly = true)
    public List<FollowUserDto> getFollowings(Integer userId, Integer viewerId) { // 목록 주인의 id, 보는 사람의 id
        validateNotBlocked(userId, viewerId);
        Set<Integer> viewerFollowing = findViewerFollowingIds(viewerId);
        return followRepository.findAllByFollowerId(userId)
            .stream()
            .map(follow -> follow.getFollowing())
            .filter(user -> user.getStatus() == UserStatus.ACTIVE)
            .map(user -> toDto(user, viewerId, viewerFollowing ))
            .toList();
    }

    //팔로워 목록 조회
    @Transactional(readOnly = true)
    public List<FollowUserDto> getFollowers(Integer userId, Integer viewerId) { // 목록 주인의 id, 보는 사람의 id
        validateNotBlocked(userId, viewerId);
        Set<Integer> viewerFollowing = findViewerFollowingIds(viewerId);
        return followRepository.findAllByFollowingId(userId)
            .stream()
            .map(follow -> follow.getFollower())
            .filter(user -> user.getStatus() == UserStatus.ACTIVE)
            .map(user -> toDto(user, viewerId, viewerFollowing))
            .toList();
    }

    @Transactional
    public void block(Integer meId, Integer targetId) {

        if (meId.equals(targetId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "본인은 차단할 수 없습니다.");
        }

        User me = userRepository.findById(meId)
            .orElseThrow(() -> new IllegalStateException("회원 정보를 찾을 수 없습니다"));

        User target = userRepository.findById(targetId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 회원입니다."));

        if (target.getStatus() != UserStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 회원입니다.");
        }

        if (!blockRepository.existsByBlockerIdAndBlockedId(meId, targetId)) {
            blockRepository.save(new Block(me, target));
        }

        //회원을 차단하면 양쪽의 팔로우가 끊긴다.
        followRepository.findByFollowerIdAndFollowingId(meId, targetId)
                .ifPresent(followRepository::delete);
        followRepository.findByFollowerIdAndFollowingId(targetId, meId)
                .ifPresent(followRepository::delete);

    }

    @Transactional
    public void unblock(Integer meId, Integer targetId) {
        blockRepository.deleteByBlockerIdAndBlockedId(meId, targetId);
    }

    @Transactional(readOnly = true)
    public List<BlockUserDto> getBlocked(Integer userId) {
        return blockRepository.findAllByBlockerIdOrderByCreatedAtDesc(userId)
            .stream()
            .map(block -> block.getBlocked())
            .filter(user -> user.getStatus() == UserStatus.ACTIVE)
            .map(user -> new BlockUserDto(user.getId(), user.getNickname(), user.getProfileImageUrl()))
            .toList();
    }

    @Transactional
    public void addScrap(Integer postId, Integer userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"회원 정보를 찾을 수 없습니다"));

        Post post = postRepository.findByIdAndStatusAndUser_Status(postId, PostStatus.ACTIVE, UserStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 작품입니다."));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "존재하지 않는 회원입니다.");
        }

        validateNotBlocked(post.getUser().getId(), userId);

        if (!scrapRepository.existsByPostIdAndUserId(postId, userId)) {
            scrapRepository.save(new PostScrap(user, post));
        }
    }

    @Transactional
    public void removeScrap(Integer postId, Integer userId) {
        scrapRepository.deleteByPostIdAndUserId(postId, userId);
    }



    private void validateNotBlocked(Integer userId, Integer viewerId) {
        if (blockRepository.existsBetween(userId, viewerId)) {
            throw new BlockedUserException(userId);
        }
    }

    private Set<Integer> findViewerFollowingIds(Integer viewerId) {
        return viewerId == null ? Set.of() : new HashSet<>(followRepository.findFollowingIds(viewerId));
    }

    private FollowUserDto toDto(User u, Integer viewerId, Set<Integer> viewerFollowing) {
        return new FollowUserDto(u.getId(), u.getNickname(), u.getProfileImageUrl(),
            viewerFollowing.contains(u.getId()), u.getId().equals(viewerId));
    }

    // 마이페이지에서 내 팔로우 목록을 가져오기 위한 record
    public record FollowCounts(long followerCount, long followingCount) {}

    @Transactional(readOnly = true)
    public FollowCounts getFollowCounts(Integer userId) {
        return new FollowCounts(
            followRepository.countByFollowingId(userId),   // 팔로워 수
            followRepository.countByFollowerId(userId)     // 팔로잉 수
        );
    }
}
