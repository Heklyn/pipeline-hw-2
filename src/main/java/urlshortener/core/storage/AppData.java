package urlshortener.core.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import urlshortener.core.model.Notification;
import urlshortener.core.model.ShortLink;
import urlshortener.core.model.User;

public class AppData {

    private final Map<UUID, User> users = new HashMap<>();
    private final Map<String, ShortLink> links = new HashMap<>();
    private final Set<String> usedCodes = new HashSet<>();
    private final Map<UUID, List<Notification>> notifications = new HashMap<>();

    public void addUser(User user) {
        if (users.containsKey(user.getId())) {
            throw new IllegalArgumentException("User already exists");
        }

        users.put(user.getId(), user);
    }

    public User findUser(UUID id) {
        return users.get(id);
    }

    public boolean userExists(UUID id) {
        return users.containsKey(id);
    }

    public List<User> getAllUsers() {
        return new ArrayList<>(users.values());
    }

    public void addLink(ShortLink link) {
        if (isCodeUsed(link.getCode())) {
            throw new IllegalArgumentException("Link code has already been used");
        }

        restoreLink(link);
    }

    public void restoreLink(ShortLink link) {
        if (!userExists(link.getOwnerId())) {
            throw new IllegalArgumentException("Link owner does not exist");
        }

        if (links.containsKey(link.getCode())) {
            throw new IllegalArgumentException("Link already exists");
        }

        links.put(link.getCode(), link);
        usedCodes.add(link.getCode());
    }

    public ShortLink findLink(String code) {
        return links.get(code);
    }

    public ShortLink removeLink(String code) {
        return links.remove(code);
    }

    public List<ShortLink> getAllLinks() {
        return new ArrayList<>(links.values());
    }

    public List<ShortLink> findLinksByOwner(UUID ownerId) {
        List<ShortLink> result = new ArrayList<>();

        for (ShortLink link : links.values()) {
            if (link.getOwnerId().equals(ownerId)) {
                result.add(link);
            }
        }

        return result;
    }

    public boolean isCodeUsed(String code) {
        return usedCodes.contains(code);
    }

    public void restoreUsedCode(String code) {
        usedCodes.add(code);
    }

    public Set<String> getAllUsedCodes() {
        return new HashSet<>(usedCodes);
    }

    public void addNotification(Notification notification) {
        UUID userId = notification.getUserId();

        if (!userExists(userId)) {
            throw new IllegalArgumentException("Notification recipient does not exist");
        }

        if (!notifications.containsKey(userId)) {
            notifications.put(userId, new ArrayList<>());
        }

        notifications.get(userId).add(notification);
    }

    public List<Notification> getNotifications(UUID userId) {
        List<Notification> pending = notifications.get(userId);

        if (pending == null) {
            return new ArrayList<>();
        }

        return new ArrayList<>(pending);
    }

    public void clearNotifications(UUID userId) {
        notifications.remove(userId);
    }

    public List<Notification> getAllNotifications() {
        List<Notification> result = new ArrayList<>();

        for (List<Notification> pending : notifications.values()) {
            result.addAll(pending);
        }

        return result;
    }
}
