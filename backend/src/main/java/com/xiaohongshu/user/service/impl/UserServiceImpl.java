package com.xiaohongshu.user.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.xiaohongshu.common.exception.BusinessException;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.file.service.FileService;
import com.xiaohongshu.interact.mapper.UserActionMapper;
import com.xiaohongshu.social.entity.UserFollow;
import com.xiaohongshu.social.mapper.UserFollowMapper;
import com.xiaohongshu.user.dto.UserLoginDTO;
import com.xiaohongshu.user.dto.UserRegisterDTO;
import com.xiaohongshu.user.dto.UserUpdateDTO;
import com.xiaohongshu.user.entity.User;
import com.xiaohongshu.user.mapper.UserMapper;
import com.xiaohongshu.security.JwtUtil;
import com.xiaohongshu.user.service.UserService;
import com.xiaohongshu.user.vo.LoginVO;
import com.xiaohongshu.user.vo.UserBriefVO;
import com.xiaohongshu.user.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private static final int ACTION_LIKE = 1;
    private static final int ACTION_COLLECT = 2;

    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final UserActionMapper userActionMapper;
    private final UserFollowMapper userFollowMapper;
    private final FileService fileService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO register(UserRegisterDTO registerDTO) {
        String username = registerDTO.getUsername().trim();
        // 检查用户名是否已存在
        if (username.length() < 3) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "用户名长度为3-20个字符");
        }
        User existingUser = getByUsername(username);
        if (existingUser != null) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS);
        }

        // 创建用户
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(registerDTO.getPassword()));
        String nickname = registerDTO.getNickname();
        user.setNickname(nickname == null || nickname.isEmpty() ? username : nickname);
        user.setPhone(registerDTO.getPhone());
        user.setRole("USER");
        user.setAvatar("");
        user.setGender(0);
        user.setStatus(1);
        user.setDeleted(0);

        // 保存到数据库
        try {
            save(user);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS);
        }

        log.info("用户注册成功：{}", user.getUsername());

        // 返回用户信息
        return convertToUserVO(user);
    }

    @Override
    public LoginVO login(UserLoginDTO loginDTO) {
        if (loginDTO == null || !StringUtils.hasText(loginDTO.getUsername())
                || !StringUtils.hasLength(loginDTO.getPassword())) {
            throw new BusinessException(ResultCode.PARAM_MISS);
        }
        // 根据用户名查询用户
        User user = getByUsername(loginDTO.getUsername().trim());
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 验证密码
        if (!passwordEncoder.matches(loginDTO.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.USER_PASSWORD_ERROR);
        }

        // 检查用户状态
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }

        // 生成Token
        String token = jwtUtil.generateToken(user.getId(), user.getUsername());

        // 构建登录响应
        LoginVO loginVO = LoginVO.builder()
                .token(token)
                .expiresIn(jwtUtil.getExpiration() / 1000)
                .user(convertToUserVO(user))
                .build();

        log.info("用户登录成功：{}", user.getUsername());

        return loginVO;
    }

    @Override
    public UserVO getCurrentUser(Long userId) {
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        return convertToUserVO(user);
    }

    @Override
    public UserVO getUserById(Long userId) {
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        UserVO profile = convertToUserVO(user);
        profile.setPhone("");
        profile.setEmail("");
        return profile;
    }

    @Override
    public IPage<UserBriefVO> searchUsers(String keyword, Long viewerId, PageRequest pagination) {
        if (keyword == null || keyword.isBlank()) {
            throw new BusinessException(ResultCode.PARAM_MISS);
        }
        String search = keyword.trim().toLowerCase(Locale.ROOT);
        Page<User> users = page(new Page<>(pagination.getPageNumSafe(), pagination.getPageSizeSafe()),
                new LambdaQueryWrapper<User>().eq(User::getStatus, 1)
                        .and(query -> query
                                .apply("LOCATE({0}, LOWER(nickname)) > 0", search)
                                .or().apply("LOCATE({0}, LOWER(username)) > 0", search)
                                .or().apply("LOCATE({0}, CAST(id AS CHAR)) > 0", search))
                        .orderByAsc(User::getId));
        List<Long> userIds = users.getRecords().stream().map(User::getId).toList();
        Set<Long> followedIds = viewerId == null || userIds.isEmpty() ? Set.of()
                : userFollowMapper.selectList(new LambdaQueryWrapper<UserFollow>()
                                .select(UserFollow::getFollowUserId)
                                .eq(UserFollow::getUserId, viewerId)
                                .in(UserFollow::getFollowUserId, userIds))
                        .stream().map(UserFollow::getFollowUserId).collect(Collectors.toSet());
        return users.convert(user -> UserBriefVO.from(user, followedIds.contains(user.getId()),
                fileService.publicUrl(user.getAvatar())));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateUser(Long userId, UserUpdateDTO updateDTO) {
        String birthday = updateDTO.getBirthday();
        LambdaUpdateWrapper<User> changes = new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(updateDTO.getNickname() != null, User::getNickname, updateDTO.getNickname())
                .set(updateDTO.getAvatar() != null, User::getAvatar, fileService.storagePath(updateDTO.getAvatar()))
                .set(updateDTO.getGender() != null, User::getGender, updateDTO.getGender())
                .set(updateDTO.getEmail() != null, User::getEmail, updateDTO.getEmail())
                .set(updateDTO.getBio() != null, User::getBio, updateDTO.getBio())
                .set(updateDTO.getBackgroundImage() != null, User::getBackgroundImage, fileService.storagePath(updateDTO.getBackgroundImage()))
                .set(birthday != null, User::getBirthday, parseBirthday(birthday))
                .set(updateDTO.getRegion() != null, User::getRegion, updateDTO.getRegion())
                .set(updateDTO.getOccupation() != null, User::getOccupation, updateDTO.getOccupation())
                .set(updateDTO.getSchool() != null, User::getSchool, updateDTO.getSchool());
        if (changes.getSqlSet() != null) {
            update(changes);
        }
        return getCurrentUser(userId);
    }

    @Override
    public User getByUsername(String username) {
        return getOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
    }

    private LocalDate parseBirthday(String birthday) {
        if (birthday == null || birthday.isEmpty()) {
            return null;
        }
        try {
            LocalDate value = LocalDate.parse(birthday);
            if (value.getYear() >= 1000 && value.getYear() <= 9999) {
                return value;
            }
        } catch (DateTimeParseException ignored) {
            // §1.5 将无效日期作为参数错误返回。
        }
        throw new BusinessException(ResultCode.PARAM_ERROR, "生日格式应为 yyyy-MM-dd");
    }

    /**
     * 将User实体转换为UserVO，并填充社交统计字段
     */
    private UserVO convertToUserVO(User user) {
        UserVO userVO = new UserVO();
        BeanUtil.copyProperties(user, userVO, "birthday");

        userVO.setUsername(Objects.toString(user.getUsername(), ""));
        userVO.setNickname(Objects.toString(user.getNickname(), ""));
        userVO.setAvatar(fileService.publicUrl(user.getAvatar()));
        userVO.setGender(Objects.requireNonNullElse(user.getGender(), 0));
        userVO.setPhone(Objects.toString(user.getPhone(), ""));
        userVO.setEmail(Objects.toString(user.getEmail(), ""));
        userVO.setBio(Objects.toString(user.getBio(), ""));
        userVO.setBackgroundImage(fileService.publicUrl(user.getBackgroundImage()));
        userVO.setBirthday(Objects.toString(user.getBirthday(), ""));
        userVO.setRegion(Objects.toString(user.getRegion(), ""));
        userVO.setOccupation(Objects.toString(user.getOccupation(), ""));
        userVO.setSchool(Objects.toString(user.getSchool(), ""));
        userVO.setRedId(user.getId().toString());

        // 将实体中的社交统计字段映射到VO（字段名不同，需显式赋值）
        long followingCount = user.getFollowingCount() != null ? user.getFollowingCount() : 0;
        long fansCount = user.getFansCount() != null ? user.getFansCount() : 0;
        long likeCount = user.getLikedCount() != null ? user.getLikedCount() : 0;
        long collectCount = user.getCollectedCount() != null ? user.getCollectedCount() : 0;

        userVO.setFollowingCount(followingCount);
        userVO.setFollowersCount(fansCount);
        userVO.setLikeCount(likeCount);
        userVO.setCollectCount(collectCount);
        userVO.setLikeAndCollectCount(likeCount + collectCount);
        userVO.setCollectedPostCount(userActionMapper.countActivePostActions(user.getId(), ACTION_COLLECT));
        userVO.setLikedPostCount(userActionMapper.countActivePostActions(user.getId(), ACTION_LIKE));

        return userVO;
    }
}
