package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.AccountPrincipal;
import com.heathbuddy.model.UserAccount;
import com.heathbuddy.model.UserProfile;
import com.heathbuddy.repository.PetRepository;
import com.heathbuddy.repository.UserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class UserService implements UserDetailsService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final PetRepository pets;
    private final AvatarService avatars;

    public UserService(UserRepository users, PasswordEncoder passwords, PetRepository pets, AvatarService avatars) {
        this.users = users;
        this.passwords = passwords;
        this.pets = pets;
        this.avatars = avatars;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        return new AccountPrincipal(users.findByUsername(normalizeUsername(username))
                .orElseThrow(() -> new UsernameNotFoundException("账号或密码不正确")));
    }

    public UserProfile register(String username, String password, String nickname) {
        var account = normalizeUsername(username);
        if (!isEmail(account) && !account.matches("1[3-9][0-9]{9}")) {
            throw new IllegalArgumentException("请使用有效的邮箱或中国大陆手机号注册");
        }
        validatePassword(password);
        var name = validateNickname(nickname);
        try {
            return users.insert(account, passwords.encode(password), name).profile(null);
        } catch (DuplicateKeyException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "这个账号已经注册，请直接登录或换一个账号");
        }
    }

    public String requireUserId(Authentication authentication) {
        return currentAccount(authentication).id();
    }

    public UserProfile currentProfile(Authentication authentication) {
        var account = currentAccount(authentication);
        return account.profile(pets.current(account.id()).orElse(null));
    }

    @Transactional
    public UserProfile updateProfile(Authentication authentication, String nickname, String avatarUrl, String petName) {
        var account = currentAccount(authentication, true);
        avatars.validateOwnedUrl(account.id(), avatarUrl);
        users.updateProfile(account.id(), validateNickname(nickname), avatarUrl);
        if (petName != null) pets.rename(account.id(), validatePetName(petName));
        return currentProfile(authentication);
    }

    @Transactional
    public UserProfile adoptPet(Authentication authentication, String species, String petName) {
        // 首个数据库读取即锁用户行，确保等待另一标签页完成后再建立一致性快照。
        var account = currentAccount(authentication, true);
        var name = validatePetName(petName);
        if (!java.util.Set.of("GOOSE", "CAT", "RABBIT").contains(species == null ? "" : species)) {
            throw new IllegalArgumentException("请选择一位可领养的伙伴");
        }
        if (pets.current(account.id()).isEmpty() && !pets.adopt(account.id(), species, name)) {
            throw new IllegalArgumentException("这位伙伴暂时无法领养，请重新选择");
        }
        // 重复提交直接返回已经领养的宠物，避免刷新或网络重试产生两只当前宠物。
        return account.profile(pets.current(account.id()).orElseThrow());
    }

    private UserAccount currentAccount(Authentication authentication) {
        return currentAccount(authentication, false);
    }

    private UserAccount currentAccount(Authentication authentication, boolean lock) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AccountPrincipal principal)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        var account = (lock ? users.findByIdForUpdate(principal.id()) : users.findById(principal.id()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "登录已失效，请重新登录"));
        if (!"ACTIVE".equals(account.status())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "账号已停用，请联系管理员");
        }
        return account;
    }

    public static String normalizeUsername(String username) {
        var value = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (value.matches("\\+861[3-9][0-9]{9}")) value = value.substring(3);
        if (!isEmail(value) && !value.matches("[a-z0-9_]{3,32}")) {
            throw new IllegalArgumentException("请输入有效的邮箱或手机号");
        }
        return value;
    }

    private static boolean isEmail(String value) {
        int at = value.indexOf('@');
        return value.length() <= 254 && at > 0 && at <= 64
                && value.matches("[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+")
                && !value.startsWith(".") && !value.substring(0, at).endsWith(".") && !value.contains("..");
    }

    private static String validatePetName(String value) {
        var name = value == null ? "" : value.trim();
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 40) {
            throw new IllegalArgumentException("宠物名字需为 1–40 个字");
        }
        return name;
    }

    public static void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 64
                || password.getBytes(StandardCharsets.UTF_8).length > 72 || password.isBlank()) {
            throw new IllegalArgumentException("密码需为 8–64 个字符，且 UTF-8 长度不超过 72 字节");
        }
    }

    private static String validateNickname(String nickname) {
        var value = nickname == null ? "" : nickname.trim();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > 40) {
            throw new IllegalArgumentException("昵称需为 1–40 个字");
        }
        return value;
    }
}
