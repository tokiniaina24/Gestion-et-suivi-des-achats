package mg.udx.projet_gest.notification;

import mg.udx.projet_gest.common.web.PageResponse;
import mg.udx.projet_gest.identity.user.UserEntity;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.security.SecurityUtils;
import mg.udx.projet_gest.settings.SettingsService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Notifications in-app : émission dans la transaction métier, lecture par l'utilisateur courant. */
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final SettingsService settings;

    public NotificationService(NotificationRepository notifications, UserRepository users, SettingsService settings) {
        this.notifications = notifications;
        this.users = users;
        this.settings = settings;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void notifyUser(UUID userId, String type, String title, String message, String link) {
        if (!settings.notificationsEnabled()) {
            return;
        }
        users.findByIdAndDeletedAtIsNull(userId).ifPresent(user -> {
            NotificationEntity entity = new NotificationEntity();
            entity.setUser(user);
            entity.setType(type);
            entity.setTitle(title);
            entity.setMessage(message);
            entity.setLink(link);
            entity.setCreatedAt(Instant.now());
            notifications.save(entity);
        });
    }

    /** Notifie tous les porteurs d'un rôle, éventuellement restreints à une agence. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void notifyRole(String roleCode, UUID agencyId, String type, String title, String message, String link) {
        if (!settings.notificationsEnabled()) {
            return;
        }
        List<UserEntity> targets = users.findActiveByRole(roleCode, agencyId);
        for (UserEntity target : targets) {
            NotificationEntity entity = new NotificationEntity();
            entity.setUser(target);
            entity.setType(type);
            entity.setTitle(title);
            entity.setMessage(message);
            entity.setLink(link);
            entity.setCreatedAt(Instant.now());
            notifications.save(entity);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> list(boolean unreadOnly, int page, int size) {
        UUID userId = SecurityUtils.currentUser().id();
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        var result = unreadOnly
                ? notifications.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(userId, pageable)
                : notifications.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return PageResponse.of(result, NotificationDto::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notifications.countByUserIdAndReadAtIsNull(SecurityUtils.currentUser().id());
    }

    @Transactional
    public NotificationDto markRead(UUID id) {
        NotificationEntity entity = notifications.findByIdAndUserId(id, SecurityUtils.currentUser().id())
                .orElseThrow(() -> new mg.udx.projet_gest.common.error.ApiException(
                        mg.udx.projet_gest.common.error.ErrorCode.NOT_FOUND, "Notification introuvable."));
        if (entity.getReadAt() == null) {
            entity.setReadAt(Instant.now());
        }
        return NotificationDto.from(entity);
    }

    @Transactional
    public int markAllRead() {
        return notifications.markAllRead(SecurityUtils.currentUser().id(), Instant.now());
    }

    public record NotificationDto(
            UUID id,
            String type,
            String title,
            String message,
            String link,
            Instant readAt,
            Instant createdAt
    ) {
        public static NotificationDto from(NotificationEntity entity) {
            return new NotificationDto(entity.getId(), entity.getType(), entity.getTitle(), entity.getMessage(),
                    entity.getLink(), entity.getReadAt(), entity.getCreatedAt());
        }
    }
}
